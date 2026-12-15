package org.lucee.apm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.extension.TestWatcher;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.MountableFile;

/**
 * The OpenTelemetry Java agent and the extension, in the official Lucee images. The agent exports the spans as OTLP/JSON
 * to its log, which is what the tests read.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@org.junit.jupiter.api.TestMethodOrder(org.junit.jupiter.api.MethodOrderer.MethodName.class)
abstract class AbstractOtelIT {

    private static final int HTTP_PORT = 8888;

    final String imageTag;
    private final HttpClient http =
            HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    @RegisterExtension
    final TestWatcher showLogsOnFailure = new TestWatcher() {
        @Override
        public void testFailed(ExtensionContext context, Throwable cause) {
            System.err.println(
                    "---- " + context.getDisplayName() + " failed on lucee/lucee:" + imageTag + ", what Lucee logged:");
            lucee.getLogs()
                    .lines()
                    .filter(l -> !l.contains("OtlpJsonLoggingSpanExporter"))
                    .limit(200)
                    .forEach(System.err::println);
        }
    };

    private EchoServer echo;
    private GenericContainer<?> mailtrap;
    private GenericContainer<?> lucee;

    AbstractOtelIT(String imageTag) {
        this.imageTag = imageTag;
    }

    @BeforeAll
    void startContainers() {
        // the page of cfhttp calls apm-server:8080
        echo = new EchoServer().withNetwork(Network.SHARED).withNetworkAliases("apm-server");
        echo.start();

        mailtrap = new GenericContainer<>("axllent/mailpit:v1.21")
                .withNetwork(Network.SHARED)
                .withNetworkAliases("mailtrap")
                .withExposedPorts(8025)
                .waitingFor(Wait.forHttp("/api/v1/messages").forPort(8025));
        mailtrap.start();

        lucee = new GenericContainer<>("lucee/lucee:" + imageTag)
                .withNetwork(Network.SHARED)
                .withExposedPorts(HTTP_PORT)
                .withCopyFileToContainer(
                        MountableFile.forHostPath(System.getProperty("agent.jar")),
                        "/agent/opentelemetry-javaagent.jar")
                .withCopyFileToContainer(
                        MountableFile.forHostPath(System.getProperty("extension.jar")),
                        "/agent/extensions/lucee-extension.jar")
                .withCopyFileToContainer(MountableFile.forClasspathResource("webroot"), "/var/www")
                .withEnv(extraEnv())
                .withEnv(
                        "LUCEE_JAVA_OPTS",
                        "-Xms64m -Xmx768m -javaagent:/agent/opentelemetry-javaagent.jar"
                                + " -Dotel.javaagent.extensions=/agent/extensions/lucee-extension.jar"
                                + " " + extraJavaOpts()
                                + " -Dotel.service.name=lucee-it -Dotel.traces.exporter=logging-otlp"
                                + " -Dotel.metrics.exporter=none -Dotel.logs.exporter=none"
                                // spans are exported as soon as they are complete
                                + " -Dotel.bsp.schedule.delay=100")
                .withStartupTimeout(Duration.ofMinutes(5))
                .waitingFor(ready());
        lucee.start();
    }

    private org.testcontainers.containers.wait.strategy.HttpWaitStrategy ready() {
        org.testcontainers.containers.wait.strategy.HttpWaitStrategy ready =
                Wait.forHttp("/ok.cfm").forPort(HTTP_PORT).forStatusCode(200);
        if (spreadsheetClass()) {
            // the first request waits for the installation of the extension, and the connection is dropped until it is
            // done.
            // The timeout of the container is lost when the strategy is replaced: it is set on the strategy
            ready.withReadTimeout(Duration.ofMinutes(4)).withStartupTimeout(Duration.ofMinutes(5));
        }
        return ready;
    }

    @AfterAll
    void stopContainers() {
        for (GenericContainer<?> container : new GenericContainer<?>[] {lucee, mailtrap, echo}) {
            if (container != null) {
                container.stop();
            }
        }
    }

    @BeforeEach
    void clear() throws Exception {
        echo.reset();
        http.send(
                HttpRequest.newBuilder(URI.create("http://" + mailtrap.getHost() + ":" + mailtrap.getMappedPort(8025)
                                + "/api/v1/messages"))
                        .DELETE()
                        .build(),
                HttpResponse.BodyHandlers.discarding());
    }

    // ------------------------------------------------------------------------------------------------ the checks

    /** More options of the JVM of Lucee: the subclasses that switch on the experimental instrumentations. */
    String extraJavaOpts() {
        return "";
    }

    /**
     * The spreadsheet extension of Lucee (cfspreadsheet), pinned: the image installs it when it starts, from the extension
     * provider of Lucee. The images do not have it, and only the classes that need it (the *SpreadsheetOtelIT) ask for it.
     */
    static final String SPREADSHEET_EXTENSION = "037A27FF-0B80-4CBA-B954BEBD790B460E;version=3.0.5";

    /** Environment of the container: the subclasses that need an extension of Lucee. */
    java.util.Map<String, String> extraEnv() {
        return java.util.Collections.emptyMap();
    }

    /** The classes of the spreadsheets run the tests of the spreadsheets (and the check of the logs), the others do not. */
    private boolean spreadsheetClass() {
        return extraEnv().containsKey("LUCEE_EXTENSIONS");
    }

    @BeforeEach
    void testsOfTheConfiguration(TestInfo info) {
        boolean needsTheExtension = info.getTags().contains("spreadsheet");
        if (spreadsheetClass()) {
            org.junit.jupiter.api.Assumptions.assumeTrue(
                    needsTheExtension || info.getTestMethod().get().getName().startsWith("zz"),
                    "this class has the spreadsheet extension, and only runs what is about it");
        } else {
            org.junit.jupiter.api.Assumptions.assumeFalse(
                    needsTheExtension, "needs the spreadsheet extension: see the *SpreadsheetOtelIT classes");
        }
    }

    /** Off by default: the same page reports none of it. */
    @Test
    void measuringInstrumentationsAreOffByDefault() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(extraJavaOpts().isEmpty());
        Run run = run("/stats.cfm");
        assertThat(run.server().attribute("lucee.unscoped.lookups")).isNull();
        assertThat(run.server().attribute("lucee.page_load.count")).isNull();
    }

    /** The number that the server span of the request carries: a missing attribute is a failure that says which. */
    private static long numberAttribute(Run run, String name) {
        assertThat(run.server()).as("the server span of " + run).isNotNull();
        String value = run.server().attribute(name);
        assertThat(value)
                .as("attribute " + name + " of the server span in " + run)
                .isNotNull();
        return Long.parseLong(value);
    }

    /** With the measuring instrumentations on: what the request added up is on its server span. */
    @Test
    void requestReportsWhatTheMeasuringInstrumentationsAddedUp() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(extraJavaOpts().contains("lucee-unscoped.enabled=true"));
        Run run = run("/stats.cfm");
        assertThat(numberAttribute(run, "lucee.unscoped.lookups")).isGreaterThan(500);
        assertThat(numberAttribute(run, "lucee.unscoped.total_us")).isGreaterThan(0);
        assertThat(numberAttribute(run, "lucee.page_load.count")).isGreaterThanOrEqualTo(1);
        assertThat(run.server().attribute("lucee.page_load.slowest")).endsWith(".cfm");
    }

    /**
     * The internal request releases its own page context, inside the request: what the request has added up so far is not
     * its. The lookups before and after it are on the server span of the request, and none on the internal request.
     */
    @Test
    void internalRequestDoesNotTakeWhatTheRequestAddedUp() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(extraJavaOpts().contains("lucee-unscoped.enabled=true"));
        Run run = run("/stats-internal.cfm");
        assertThat(run.body).as(run.toString()).contains("200");
        assertThat(run.withAction("internalRequest")).as(run.toString()).isNotEmpty();
        // 450 iterations, each looks up two variables at least: before the fix the request only had the 50 of the end
        assertThat(numberAttribute(run, "lucee.unscoped.lookups"))
                .as("lookups of the request in " + run)
                .isGreaterThan(600);
        for (OtelSpans.Span span : run.spans.all) {
            if (span != run.server()) {
                assertThat(span.attribute("lucee.unscoped.lookups"))
                        .as("the span " + span.name() + " carries the totals of the request")
                        .isNull();
            }
        }
    }

    @Test
    void lockSpanIsAnInternalSpanOfTheRequest() throws Exception {
        Run run = run("/lock.cfm");
        List<OtelSpans.Span> named = run.spans.named("CFLock named:live-lock");
        assertThat(named).as(run.toString()).hasSize(1);
        assertThat(named.get(0).kind()).isEqualTo(OtelSpans.INTERNAL);
        assertThat(named.get(0).attribute("lucee.span.type")).isEqualTo("app");
        assertThat(named.get(0).attribute("lucee.span.action")).isEqualTo("lock-exclusive");
        OtelSpans.Span request = run.spans.byId(named.get(0).parentId());
        assertThat(request).as("parent of the lock in " + run).isNotNull();
        assertThat(request.kind()).isEqualTo(OtelSpans.SERVER);
        assertThat(run.spans.named("CFLock scoped:application")).hasSize(1);
    }

    @Test
    void cfhttpIsAClientSpanAndTheTraceContinuesInTheServer() throws Exception {
        Run run = run("/http.cfm");
        List<OtelSpans.Span> http = run.spans.ofType("external", "http");
        assertThat(http).as(run.toString()).isNotEmpty();
        OtelSpans.Span span = http.get(0);
        assertThat(span.kind()).isEqualTo(OtelSpans.CLIENT);
        assertThat(span.attribute("url.full")).isEqualTo("http://apm-server:8080/echo");
        assertThat(span.attribute("server.address")).isEqualTo("apm-server");
        assertThat(span.attribute("server.port")).isEqualTo("8080");
        assertThat(span.attribute("http.response.status_code")).isEqualTo("200");

        List<LoggedRequest> echoed = echo.requestsTo("/echo");
        assertThat(echoed).hasSize(1);
        // one trace context in the request, and it is of this trace
        assertThat(echoed.get(0).getHeaders().getHeader("traceparent").values()).hasSize(1);
        assertThat(echoed.get(0).getHeader("traceparent"))
                .as(
                        "%s\nall GET spans:\n%s",
                        run,
                        OtelSpans.parse(lucee.getLogs()).all.stream()
                                        .filter(x -> x.name().startsWith("GET"))
                                        .map(Object::toString)
                                        .collect(java.util.stream.Collectors.joining("\n"))
                                + "\ntrace " + run.traceId)
                .contains(run.traceId);
    }

    @Test
    void lockSpanCoversTheWaitForTheLockNotTheBody() throws Exception {
        Run run = run("/lock-body.cfm");
        List<OtelSpans.Span> locks = run.spans.named("CFLock named:held");
        assertThat(locks).as(run.toString()).hasSize(1);
        // the body of the lock sleeps for a second, the span is only the time to get the lock
        assertThat(locks.get(0).millis()).as(run.toString()).isLessThan(500);
        assertThat(run.server().millis()).isGreaterThan(900);
    }

    @Test
    void abortAndLocationAreNotErrors() throws Exception {
        assertThat(run("/abort.cfm").exceptions()).isEmpty();
        assertThat(run("/location.cfm").exceptions()).isEmpty();
    }

    @Test
    void uncaughtErrorIsReportedOnce() throws Exception {
        // handled by onError of the application, and ending in the error page of Lucee
        for (String page : new String[] {"/error.cfm", "/plain/error.cfm"}) {
            Run run = run(page);
            assertThat(run.exceptions()).as(page + "\n" + run).hasSize(1).allMatch(m -> m.contains("live-boom"));
        }
    }

    @Test
    void caughtErrorsAndMissingFileAreNotReported() throws Exception {
        Run run = run("/caught.cfm");
        assertThat(run.exceptions()).as(run.toString()).isEmpty();
    }

    @Test
    void cfexecuteSpanDoesNotReportArguments() throws Exception {
        Run run = run("/execute.cfm");
        assertThat(run.spans.named("Execute echo")).as(run.toString()).isNotEmpty();
        assertThat(run.spans.named("Execute echo").get(0).attribute("lucee.span.type"))
                .isEqualTo("process");
        assertThat(run.spans.toString()).doesNotContain("live-secret-argument");
    }

    /** An operation on a file is one span: what it calls (copyTo: exists, listResources: list) is not a span of its own. */
    @Test
    void operationsOnResourcesAreNotNested() throws Exception {
        Run run = run("/resource.cfm");
        assertThat(run.body).as(run.toString()).contains("hello 2");
        List<OtelSpans.Span> resources = run.spans.all.stream()
                .filter(x -> "resource".equals(x.attribute("lucee.span.subtype")))
                .collect(java.util.stream.Collectors.toList());
        assertThat(resources).as(run.toString()).isNotEmpty();
        java.util.Set<String> ids = new java.util.HashSet<>();
        resources.forEach(x -> ids.add(x.spanId()));
        for (OtelSpans.Span span : resources) {
            assertThat(ids)
                    .as(span.attribute("lucee.span.action") + " is inside another resource span")
                    .doesNotContain(span.parentId());
        }
    }

    /** A spreadsheet that is written is one span, whatever the format (the xlsx writes nest). */
    @Test
    @Tag("spreadsheet")
    void spreadsheetWritesAreOneSpanEach() throws Exception {
        Run run = run("/spreadsheet.cfm");
        assertThat(run.body).as(run.toString()).contains("xls ok").contains("xlsx ok");
        List<OtelSpans.Span> writes = run.withAction("spreadsheet-write");
        assertThat(writes).as(run.toString()).hasSize(2);
        assertThat(writes.stream().map(OtelSpans.Span::name).collect(java.util.stream.Collectors.toList()))
                .as(run.toString())
                .anyMatch(n -> n.equals("Write HSSFWorkbook"))
                .anyMatch(n -> n.startsWith("Write ") && n.contains("XSSF"));
    }

    @Test
    void transactionIsBegunCommittedAndEndedWithoutADatasource() throws Exception {
        Run run = run("/transaction.cfm");
        assertThat(run.body).as(run.toString()).contains("transaction done");
        assertThat(run.withAction("begin")).as(run.toString()).hasSize(1);
        assertThat(run.withAction("commit")).as(run.toString()).isNotEmpty();
        assertThat(run.withAction("end")).as(run.toString()).hasSize(1);
    }

    @Test
    void cfimageIsASpanOfItsAction() throws Exception {
        Run run = run("/image.cfm");
        assertThat(run.body).as(run.toString()).contains("image done");
        List<OtelSpans.Span> images = run.withAction("image:convert");
        assertThat(images).as(run.toString()).hasSize(1);
        assertThat(images.get(0).name()).startsWith("cfImage convert on ");
    }

    @Test
    void compilingATemplateIsASpan() throws Exception {
        Run run = run("/compile.cfm");
        List<OtelSpans.Span> compiles = run.withAction("compile").stream()
                .filter(x -> x.name().startsWith("Compilation of /compiled-"))
                .collect(java.util.stream.Collectors.toList());
        assertThat(compiles).as(run.toString()).hasSize(1);
    }

    @Test
    void duplicateAndJavaCallsAreSpans() throws Exception {
        Run run = run("/java.cfm");
        assertThat(run.withAction("duplicate")).as(run.toString()).isNotEmpty();
        assertThat(run.withAction("createObject").size()
                        + run.withAction("javaCall").size())
                .as(run.toString())
                .isGreaterThan(0);
    }

    @Test
    void internalRequestIsASpanAndItsOwnUnitOfWork() throws Exception {
        // the public internalRequest() exists since Lucee 6.0.0.161, before there is only _internalRequest()
        Run run = run(imageTag.matches("5\\..*") ? "/internal5.cfm" : "/internal.cfm");
        List<OtelSpans.Span> requests = run.withAction("internalRequest");
        assertThat(requests).as(run + " " + run.body).isNotEmpty();
        // the call is a span, and what it runs is another one, which continues the trace of the call
        List<OtelSpans.Span> inner = run.spans.all.stream()
                .filter(x -> "internalRequest".equals(x.attribute("lucee.span.type"))
                        && "Lucee".equals(x.attribute("lucee.framework")))
                .collect(java.util.stream.Collectors.toList());
        assertThat(inner).as(run.toString()).isNotEmpty();
        assertThat(inner.get(0).parentId())
                .isIn(requests.stream().map(OtelSpans.Span::spanId).toArray());
    }

    @Test
    void internalRequestInsideAnotherSpanIsAChildOfIt() throws Exception {
        // the hook of the application is a span, and it is active while the internal request runs
        Run run = run(imageTag.matches("5\\..*") ? "/nested5/index.cfm" : "/nested/index.cfm");
        // the internal request runs the hook of the application too, the one that matters is the one of the request
        List<OtelSpans.Span> hooks = run.withAction("onRequestStart").stream()
                .filter(x -> x.parentId().equals(run.server().spanId()))
                .collect(java.util.stream.Collectors.toList());
        List<OtelSpans.Span> internal = run.withAction("internalRequest");
        assertThat(hooks).as(run.toString()).hasSize(1);
        assertThat(internal).as(run.toString()).hasSize(1);
        assertThat(internal.get(0).parentId()).isEqualTo(hooks.get(0).spanId());
    }

    @Test
    void mailIsSubmittedInTheRequestAndDeliveredByTheSpoolerInTheSameTrace() throws Exception {
        Run run = run("/mail.cfm");
        List<OtelSpans.Span> submit = run.withAction("submit");
        assertThat(submit).as(run.toString()).hasSize(1);
        assertThat(submit.get(0).name()).isEqualTo("cfmail");

        OtelSpans.Span delivery = spoolerSpan(run);
        assertThat(delivery)
                .as("the delivery of the mail by the spooler: " + run)
                .isNotNull();
        assertThat(delivery.parentId())
                .as("the delivery continues the submission")
                .isEqualTo(submit.get(0).spanId());
        assertThat(delivery.status()).isNotEqualTo(2);

        List<OtelSpans.Span> sends = await().atMost(30, TimeUnit.SECONDS)
                .until(
                        () -> afterWait(run).withAction("send").stream()
                                .filter(x -> "mailer".equals(x.attribute("lucee.span.subtype")))
                                .collect(java.util.stream.Collectors.toList()),
                        l -> !l.isEmpty());
        assertThat(sends.get(0).attribute("server.address")).isEqualTo("mailtrap");
        assertThat(sends.get(0).kind()).isEqualTo(OtelSpans.CLIENT);
        assertThat(afterWait(run).all.stream()
                        .flatMap(x -> x.events("exception").stream())
                        .collect(java.util.stream.Collectors.toList()))
                .isEmpty();

        await().atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(mailtrapRequest("GET")).contains("live-mail-subject"));
        // what the mail is about is the application's business, not the monitoring's
        assertThat(afterWait(run).toString())
                .doesNotContain("to-live@example.test", "live-mail-subject", "live-mail-body");
    }

    @Test
    void failedDeliveryIsAFailedSpanWithTheError() throws Exception {
        Run run = run("/mail-refused.cfm");
        // the request itself is fine, the failure happens in the spooler, which is in the same trace
        assertThat(run.status).isEqualTo(200);
        assertThat(run.server().events("exception")).isEmpty();
        assertThat(run.server().status()).isNotEqualTo(2);

        OtelSpans.Span delivery = spoolerSpan(run);
        await().atMost(30, TimeUnit.SECONDS).untilAsserted(() -> {
            OtelSpans.Span d = spoolerSpan(run);
            assertThat(d.status()).isEqualTo(2);
            assertThat(d.events("exception")).isNotEmpty();
        });
        assertThat(mailtrapRequest("GET")).doesNotContain("live-mail-subject");
    }

    @Test
    void synchronousMailIsASpanOfTheRequest() throws Exception {
        Run run = run("/mail-sync.cfm");
        assertThat(run.withAction("submit")).as(run.toString()).isNotEmpty();
        assertThat(run.withAction("send").stream()
                        .filter(x -> "mailer".equals(x.attribute("lucee.span.subtype")))
                        .count())
                .as(run.toString())
                .isGreaterThan(0);
        assertThat(run.exceptions()).isEmpty();
        await().atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(mailtrapRequest("GET")).contains("live-mail-subject"));
    }

    /** Runs last by name: whatever the pages did, the agent did not log a failure of an advice, a helper or a class. */
    @Test
    void zzNothingFailedInTheInstrumentation() {
        List<String> failures = lucee.getLogs()
                .lines()
                .filter(l -> !l.contains("OtlpJsonLoggingSpanExporter"))
                .filter(l -> l.contains("IllegalAccessError")
                        || l.contains("VerifyError")
                        || l.contains("NoClassDefFoundError")
                        || l.contains("NoSuchMethodError")
                        || l.contains("Failed to apply")
                        || l.contains("org.lucee.apm") && l.matches(".*(WARN|ERROR|SEVERE).*"))
                .collect(java.util.stream.Collectors.toList());
        assertThat(failures).isEmpty();
    }

    // ------------------------------------------------------------------------------------------------ support

    private Run run(String path) throws Exception {
        String traceId = UUID.randomUUID().toString().replace("-", "");
        HttpResponse<String> response = http.send(
                HttpRequest.newBuilder(
                                URI.create("http://" + lucee.getHost() + ":" + lucee.getMappedPort(HTTP_PORT) + path))
                        .header("traceparent", "00-" + traceId + "-0123456789abcdef-01")
                        .timeout(Duration.ofSeconds(60))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        // the span of the request is the last one to end
        OtelSpans spans = await().atMost(30, TimeUnit.SECONDS)
                .pollInterval(500, TimeUnit.MILLISECONDS)
                .until(
                        () -> OtelSpans.parse(lucee.getLogs()).ofTrace(traceId),
                        s -> s.all.stream().anyMatch(x -> x.kind() == OtelSpans.SERVER));
        return new Run(traceId, response.statusCode(), response.body(), spans);
    }

    /** The spans of the trace now, the delivery of a mail is made after the request. */
    private OtelSpans afterWait(Run run) {
        return OtelSpans.parse(lucee.getLogs()).ofTrace(run.traceId);
    }

    /** The span of the spooler that delivers the mail of the request, it runs in its own thread shortly after the submission. */
    private OtelSpans.Span spoolerSpan(Run run) {
        return await().atMost(60, TimeUnit.SECONDS)
                .pollInterval(500, TimeUnit.MILLISECONDS)
                .until(
                        () -> afterWait(run).named("Lucee mail spooler").stream()
                                .findFirst()
                                .orElse(null),
                        x -> x != null);
    }

    private String mailtrapRequest(String method) throws Exception {
        return http.send(
                        HttpRequest.newBuilder(URI.create("http://" + mailtrap.getHost() + ":"
                                        + mailtrap.getMappedPort(8025) + "/api/v1/messages"))
                                .method(method, HttpRequest.BodyPublishers.noBody())
                                .build(),
                        HttpResponse.BodyHandlers.ofString())
                .body();
    }

    static class Run {
        final String traceId;
        final int status;
        final String body;
        final OtelSpans spans;

        Run(String traceId, int status, String body, OtelSpans spans) {
            this.traceId = traceId;
            this.status = status;
            this.body = body;
            this.spans = spans;
        }

        OtelSpans.Span server() {
            return spans.all.stream()
                    .filter(x -> x.kind() == OtelSpans.SERVER)
                    .findFirst()
                    .orElse(null);
        }

        List<OtelSpans.Span> withAction(String action) {
            return spans.withAction(action);
        }

        /** The messages of the exceptions that the spans of the trace recorded. */
        List<String> exceptions() {
            List<String> messages = new java.util.ArrayList<>();
            for (OtelSpans.Span span : spans.all) {
                for (com.fasterxml.jackson.databind.JsonNode event : span.events("exception")) {
                    String message = "";
                    for (com.fasterxml.jackson.databind.JsonNode a : event.path("attributes")) {
                        if (a.path("key").asText().equals("exception.message")) {
                            message = a.path("value").path("stringValue").asText();
                        }
                    }
                    messages.add(message);
                }
            }
            return messages;
        }

        @Override
        public String toString() {
            return "status " + status + ", spans of the trace:\n" + spans;
        }
    }
}
