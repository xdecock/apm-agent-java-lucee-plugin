/*
 * Licensed to Elasticsearch B.V. under one or more contributor
 * license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright
 * ownership. Elasticsearch B.V. licenses this file to you under
 * the Apache License, Version 2.0 (the "License"); you may
 * not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.lucee.apm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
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
 * Runs the agent in an official Lucee docker image, and checks what it reports for the pages of src/test/resources/webroot.
 * One subclass per supported Lucee line, which only gives the image tag.
 * <p>
 * The tests of the pages are independent: each of them clears what the mock APM server received, requests its page
 * and waits for the events of it.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@org.junit.jupiter.api.TestMethodOrder(org.junit.jupiter.api.MethodOrderer.MethodName.class)
abstract class AbstractLuceeIT {

    private static final String AGENT_IN_CONTAINER = "/agent/elastic-apm-agent.jar";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** The port Tomcat listens on in the Lucee images, whatever port they declare as exposed. */
    private static final int HTTP_PORT = 8888;

    private final String imageTag;
    private final HttpClient http =
            HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    /** A failure on its own says little: shows what the agent and Lucee logged, which is also kept in the container logs. */
    @RegisterExtension
    final TestWatcher showLogsOnFailure = new TestWatcher() {
        @Override
        public void testFailed(ExtensionContext context, Throwable cause) {
            System.err.println("---- " + context.getDisplayName() + " failed on lucee/lucee:" + imageTag
                    + ", what the agent and Lucee logged:");
            System.err.println(relevant(lucee.getLogs()));
            try {
                // a mail that could not be delivered is recorded there by Lucee itself
                System.err.println("---- mail.log of Lucee:");
                System.err.println(
                        lucee.execInContainer("sh", "-c", "find /opt/lucee -name mail.log -exec tail -n 40 {} +")
                                .getStdout());
            } catch (Exception e) {
                System.err.println("mail.log not available: " + e);
            }
        }
    };

    private MockApmServer apm;
    private GenericContainer<?> mailtrap;
    private GenericContainer<?> lucee;

    /**
     * @param imageTag  tag of the lucee/lucee image
     */
    AbstractLuceeIT(String imageTag) {
        this.imageTag = imageTag;
    }

    /** More options of the JVM of Lucee: the subclasses that switch on the experimental instrumentations. */
    String extraJavaOpts() {
        return "";
    }

    /**
     * The spreadsheet extension of Lucee (cfspreadsheet), pinned: the image installs it when it starts, from the extension
     * provider of Lucee. The images do not have it, and only the classes that need it (the *SpreadsheetIT) ask for it.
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
                    needsTheExtension, "needs the spreadsheet extension: see the *SpreadsheetIT classes");
        }
    }

    @BeforeAll
    void startContainers() {
        apm = new MockApmServer().withNetwork(Network.SHARED).withNetworkAliases("apm-server");
        apm.start();

        // receives the mails of the pages and shows them in its API
        mailtrap = new GenericContainer<>("axllent/mailpit:v1.21")
                .withNetwork(Network.SHARED)
                .withNetworkAliases("mailtrap")
                .withExposedPorts(8025)
                .waitingFor(Wait.forHttp("/api/v1/messages").forPort(8025));
        mailtrap.start();

        lucee = new GenericContainer<>("lucee/lucee:" + imageTag)
                .withNetwork(Network.SHARED)
                .withExposedPorts(HTTP_PORT)
                .withCopyFileToContainer(MountableFile.forHostPath(System.getProperty("agent.jar")), AGENT_IN_CONTAINER)
                .withCopyFileToContainer(
                        MountableFile.forHostPath(System.getProperty("plugin.jar")), "/agent/plugins/lucee-plugin.jar")
                .withEnv("ELASTIC_APM_PLUGINS_DIR", "/agent/plugins")
                .withCopyFileToContainer(MountableFile.forClasspathResource("webroot"), "/var/www")
                .withEnv(extraEnv())
                .withEnv("LUCEE_JAVA_OPTS", "-Xms64m -Xmx768m -javaagent:" + AGENT_IN_CONTAINER + " " + extraJavaOpts())
                .withEnv("ELASTIC_APM_SERVER_URL", "http://apm-server:8080")
                .withEnv("ELASTIC_APM_SERVICE_NAME", "lucee-it")
                // events are sent as soon as they are complete: when the transaction is there, so are its spans and
                // errors
                .withEnv("ELASTIC_APM_REPORT_SYNC", "true")
                .withEnv("ELASTIC_APM_METRICS_INTERVAL", "0s")
                .withEnv("ELASTIC_APM_CENTRAL_CONFIG", "false")
                .withEnv("ELASTIC_APM_SPAN_COMPRESSION_ENABLED", "false")
                .withEnv("ELASTIC_APM_LOG_LEVEL", "DEBUG")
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
        for (GenericContainer<?> container : new GenericContainer<?>[] {lucee, mailtrap, apm}) {
            if (container != null) {
                container.stop();
            }
        }
    }

    /** What the agent reported is checked against the intake schemas, whatever the test looked at. */
    @AfterEach
    void reportedEventsMatchTheIntakeSchemas() {
        for (JsonNode event : apm.events()) {
            if (event.has("transaction")) {
                validate("transaction", event.get("transaction"));
            } else if (event.has("span")) {
                validate("span", event.get("span"));
            } else if (event.has("error")) {
                validate("error", event.get("error"));
            }
        }
    }

    private static void validate(String kind, JsonNode event) {
        Schema schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_4)
                .getSchema(AbstractLuceeIT.class.getResourceAsStream("/apm-server-schema/" + kind + ".json"));
        // the validator reads Jackson 3 trees since 3.0, the rest of the tests Jackson 2: converted here and only here
        tools.jackson.databind.JsonNode tree =
                tools.jackson.databind.json.JsonMapper.builder().build().readTree(event.toString());
        assertThat(schema.validate(tree))
                .as("%s does not match the intake schema:%n%s", kind, event.toPrettyString())
                .isEmpty();
    }

    @BeforeEach
    void clear() throws Exception {
        apm.reset();
        mailtrapRequest("DELETE");
    }

    // ------------------------------------------------------------------------------------------------ the checks

    /** With the measuring instrumentations on: what the request added up is on its transaction. */
    @Test
    void requestReportsWhatTheMeasuringInstrumentationsAddedUp() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(extraJavaOpts().contains("lucee.apm.unscoped.enabled=true"));
        Scenario scenario = run("/stats.cfm");
        JsonNode labels = scenario.transaction.path("context").path("tags");
        assertThat(labels.path("lucee_unscoped_lookups").asLong()).isGreaterThan(500);
        assertThat(labels.path("lucee_unscoped_total_us").asLong()).isGreaterThan(0);
        assertThat(labels.path("lucee_page_load_count").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(labels.path("lucee_page_load_slowest").asText()).endsWith(".cfm");
        // no span for each lookup
        assertThat(scenario.spans.size()).isLessThan(20);
    }

    /**
     * The internal request releases its own page context, inside the request: what the request has added up so far is not
     * its. The lookups before and after it are on the transaction, and none on the internal request.
     */
    @Test
    void internalRequestDoesNotTakeWhatTheRequestAddedUp() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(extraJavaOpts().contains("lucee.apm.unscoped.enabled=true"));
        Scenario scenario = run("/stats-internal.cfm");
        assertThat(scenario.body).as(scenario.toString()).contains("200");
        assertThat(scenario.spansWithAction("internalRequest"))
                .as(scenario.toString())
                .isNotEmpty();
        long lookups = scenario.transaction
                .path("context")
                .path("tags")
                .path("lucee_unscoped_lookups")
                .asLong();
        // 450 iterations, each looks up two variables at least: before the fix the transaction only had the 50 of the
        // end
        assertThat(lookups).as("lookups of the transaction in " + scenario).isGreaterThan(600);
        for (JsonNode span : scenario.spans) {
            assertThat(span.path("context").path("tags").has("lucee_unscoped_lookups"))
                    .as("the span " + span.path("action").asText() + " carries the totals of the request")
                    .isFalse();
        }
    }

    /** Off by default: the same page reports none of it. */
    @Test
    void measuringInstrumentationsAreOffByDefault() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(extraJavaOpts().isEmpty());
        Scenario scenario = run("/stats.cfm");
        assertThat(scenario.transaction.path("context").path("tags").has("lucee_unscoped_lookups"))
                .isFalse();
        assertThat(scenario.transaction.path("context").path("tags").has("lucee_page_load_count"))
                .isFalse();
    }

    @Test
    void lockSpanCoversTheWaitForTheLockNotTheBody() throws Exception {
        Scenario scenario = run("/lock-body.cfm");
        List<JsonNode> locks = scenario.spansNamed("CFLock named:held");
        assertThat(locks).as(scenario.toString()).hasSize(1);
        // the body of the lock sleeps for a second, the span is only the time to get the lock
        assertThat(locks.get(0).path("duration").asDouble())
                .as(scenario.toString())
                .isLessThan(500);
        assertThat(scenario.transaction.path("duration").asDouble()).isGreaterThan(900);
    }

    @Test
    void lockSpans() throws Exception {
        Scenario scenario = run("/lock.cfm");
        assertThat(scenario.transaction).isNotNull();
        assertThat(scenario.spansNamed("CFLock named:live-lock")).hasSize(1);
        assertThat(scenario.spansNamed("CFLock named:live-lock")
                        .get(0)
                        .path("action")
                        .asText())
                .isEqualTo("lock-exclusive");
        assertThat(scenario.spansNamed("CFLock scoped:application")).hasSize(1);
        assertThat(scenario.spansNamed("CFLock scoped:application")
                        .get(0)
                        .path("action")
                        .asText())
                .isEqualTo("lock-shared");
        assertThat(scenario.errors).isEmpty();
    }

    @Test
    void cfhttpIsAnExternalSpanAndPropagatesTheTrace() throws Exception {
        Scenario scenario = run("/http.cfm");
        List<JsonNode> external = scenario.spans("external", "http", null);
        assertThat(external).as(scenario.toString()).isNotEmpty();
        // the public API has no http context, the url and the status code are labels
        JsonNode labels = external.get(0).path("context").path("tags");
        assertThat(labels.path("http_url").asText()).isEqualTo("http://apm-server:8080/echo");
        assertThat(labels.path("http_status_code").asText()).isEqualTo("200");
        List<LoggedRequest> echoed = apm.requestsTo("/echo");
        assertThat(echoed).hasSize(1);
        String traceparent = echoed.get(0).getHeader("traceparent");
        assertThat(traceparent).contains(scenario.transaction.get("trace_id").asText());
        assertThat(scenario.errors).isEmpty();
    }

    @Test
    void abortAndLocationAreNotErrors() throws Exception {
        assertThat(run("/abort.cfm").errors).isEmpty();
        assertThat(run("/location.cfm").errors).isEmpty();
    }

    @Test
    void uncaughtErrorIsReportedOnce() throws Exception {
        // handled by onError of the application, and ending in the error page of Lucee
        for (String page : new String[] {"/error.cfm", "/plain/error.cfm"}) {
            Scenario scenario = run(page);
            assertThat(scenario.errorMessages()).as(page).hasSize(1).allMatch(m -> m.contains("live-boom"));
        }
    }

    @Test
    void caughtErrorsAndMissingFileAreNotReported() throws Exception {
        Scenario scenario = run("/caught.cfm");
        assertThat(scenario.transaction).isNotNull();
        assertThat(scenario.errorMessages()).isEmpty();
    }

    @Test
    void cfexecuteSpanDoesNotReportArguments() throws Exception {
        Scenario scenario = run("/execute.cfm");
        assertThat(scenario.spans("process", null, null).size()
                        + scenario.spans(null, "execute", "process").size())
                .as(scenario.toString())
                .isGreaterThan(0);
        assertThat(scenario.spansNamed("Execute echo")).isNotEmpty();
        assertThat(scenario.dump()).doesNotContain("live-secret-argument");
    }

    /** An operation on a file is one span: what it calls (copyTo: exists, listResources: list) is not a span of its own. */
    @Test
    void operationsOnResourcesAreNotNested() throws Exception {
        Scenario scenario = run("/resource.cfm");
        assertThat(scenario.body).as(scenario.toString()).contains("hello 2");
        List<JsonNode> resources = scenario.spans("app", "resource", null);
        assertThat(resources).as(scenario.toString()).isNotEmpty();
        java.util.Set<String> ids = new java.util.HashSet<>();
        resources.forEach(x -> ids.add(x.path("id").asText()));
        for (JsonNode span : resources) {
            assertThat(ids)
                    .as(span.path("action").asText() + " is inside another resource span")
                    .doesNotContain(span.path("parent_id").asText());
        }
    }

    /** A spreadsheet that is written is one span, whatever the format (the xlsx writes nest). */
    @Test
    @Tag("spreadsheet")
    void spreadsheetWritesAreOneSpanEach() throws Exception {
        Scenario scenario = run("/spreadsheet.cfm");
        assertThat(scenario.body).as(scenario.toString()).contains("xls ok").contains("xlsx ok");
        List<JsonNode> writes = scenario.spansWithAction("spreadsheet-write");
        assertThat(writes).as(scenario.toString()).hasSize(2);
        assertThat(writes.stream().map(x -> x.path("name").asText()).collect(java.util.stream.Collectors.toList()))
                .as(scenario.toString())
                .anyMatch(n -> n.equals("Write HSSFWorkbook"))
                .anyMatch(n -> n.startsWith("Write ") && n.contains("XSSF"));
    }

    @Test
    void transactionIsBegunCommittedAndEndedWithoutADatasource() throws Exception {
        Scenario scenario = run("/transaction.cfm");
        assertThat(scenario.body).as(scenario.toString()).contains("transaction done");
        assertThat(scenario.spansWithAction("begin")).as(scenario.toString()).hasSize(1);
        assertThat(scenario.spansWithAction("commit")).as(scenario.toString()).isNotEmpty();
        assertThat(scenario.spansWithAction("end")).as(scenario.toString()).hasSize(1);
    }

    @Test
    void cfimageIsASpanOfItsAction() throws Exception {
        Scenario scenario = run("/image.cfm");
        assertThat(scenario.body).as(scenario.toString()).contains("image done");
        List<JsonNode> images = scenario.spansWithAction("image:convert");
        assertThat(images).as(scenario.toString()).hasSize(1);
        assertThat(images.get(0).path("name").asText()).startsWith("cfImage convert on ");
    }

    @Test
    void compilingATemplateIsASpan() throws Exception {
        Scenario scenario = run("/compile.cfm");
        List<JsonNode> compiles = scenario.spansNamed("Compilation of /compiled-");
        assertThat(compiles).as(scenario.toString()).hasSize(1);
        assertThat(compiles.get(0).path("action").asText()).isEqualTo("compile");
    }

    @Test
    void duplicateAndJavaCallsAreSpans() throws Exception {
        Scenario scenario = run("/java.cfm");
        assertThat(scenario.spansWithAction("duplicate"))
                .as(scenario.toString())
                .isNotEmpty();
        assertThat(scenario.spansWithAction("createObject").size()
                        + scenario.spansWithAction("javaCall").size())
                .as(scenario.toString())
                .isGreaterThan(0);
    }

    @Test
    void internalRequestIsASpan() throws Exception {
        // the public internalRequest() exists since Lucee 6.0.0.161, before there is only _internalRequest()
        String page = imageTag.matches("5\\..*") ? "/internal5.cfm" : "/internal.cfm";
        Scenario scenario = run(page);
        assertThat(scenario.spansWithAction("internalRequest"))
                .as(scenario + " " + scenario.body)
                .isNotEmpty();
    }

    @Test
    void internalRequestInsideAnotherSpanKeepsTheActivationStackConsistent() throws Exception {
        // the hook of the application is a span, and it is active while the internal request runs
        String page = imageTag.matches("5\\..*") ? "/nested5/index.cfm" : "/nested/index.cfm";
        Scenario scenario = run(page);
        List<JsonNode> hooks = scenario.spansWithAction("onRequestStart");
        List<JsonNode> internal = scenario.spansWithAction("internalRequest");
        assertThat(hooks).as(scenario.toString()).hasSize(1);
        assertThat(internal).as(scenario.toString()).hasSize(1);
        assertThat(internal.get(0).path("parent_id").asText())
                .as("the internal request is a child of the hook")
                .isEqualTo(hooks.get(0).get("id").asText());
        assertThat(lucee.getLogs())
                .as("the agent complains when a context is deactivated out of order")
                .doesNotContain("Deactivating a context");
    }

    @Test
    void mailIsSubmittedInTheRequestAndDeliveredByTheSpoolerInTheSameTrace() throws Exception {
        Scenario scenario = run("/mail.cfm");
        List<JsonNode> submit = scenario.spansWithAction("submit");
        assertThat(submit).as(scenario.toString()).hasSize(1);
        assertThat(submit.get(0).path("name").asText()).isEqualTo("cfmail");

        JsonNode delivery =
                spoolerTransaction(scenario.transaction.get("trace_id").asText());
        assertThat(delivery.path("type").asText()).isEqualTo("scheduled");
        assertThat(delivery.path("parent_id").asText())
                .as("the delivery continues the submission")
                .isEqualTo(submit.get(0).get("id").asText());
        assertThat(delivery.path("outcome").asText()).isEqualTo("success");

        String id = delivery.get("id").asText();
        List<JsonNode> sends = Scenario.spansOf(apm.events(), id).stream()
                .filter(s -> "mailer".equals(s.path("subtype").asText())
                        && "send".equals(s.path("action").asText()))
                .collect(java.util.stream.Collectors.toList());
        assertThat(sends).isNotEmpty();
        assertThat(sends.get(0).toString()).contains("mailtrap");
        assertThat(Scenario.errorsOf(apm.events(), id)).isEmpty();

        await().atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(mailtrapRequest("GET")).contains("live-mail-subject"));
        // what the mail is about is the application's business, not the monitoring's
        String reported = apm.events().toString();
        assertThat(reported).doesNotContain("to-live@example.test", "live-mail-subject", "live-mail-body");
    }

    @Test
    void failedDeliveryIsAFailedTransactionWithTheError() throws Exception {
        Scenario scenario = run("/mail-refused.cfm");
        // the request itself is fine, the failure happens in the spooler
        assertThat(scenario.status).isEqualTo(200);
        assertThat(scenario.errors).isEmpty();

        JsonNode delivery =
                spoolerTransaction(scenario.transaction.get("trace_id").asText());
        assertThat(delivery.path("outcome").asText()).isEqualTo("failure");
        await().atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(Scenario.errorsOf(
                                apm.events(), delivery.get("id").asText()))
                        .isNotEmpty());
        assertThat(mailtrapRequest("GET")).doesNotContain("live-mail-subject");
    }

    @Test
    void synchronousMailIsASpanOfTheRequest() throws Exception {
        Scenario scenario = run("/mail-sync.cfm");
        assertThat(scenario.spansWithAction("submit")).as(scenario.toString()).isNotEmpty();
        assertThat(scenario.spans(null, "mailer", "send"))
                .as(scenario.toString())
                .isNotEmpty();
        assertThat(scenario.errors).isEmpty();
        await().atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(mailtrapRequest("GET")).contains("live-mail-subject"));
    }

    /**
     * Runs last by name: whatever the pages did, the agent did not log a failure of an advice, a helper or a class, and
     * neither the agent nor the plugin logged a warning or an error (the first failures that an advice swallows are warnings).
     */
    @Test
    void zzNothingFailedInTheInstrumentation() {
        List<String> failures = lucee.getLogs()
                .lines()
                // the agent's reminder at startup, nothing to do with the plugin
                .filter(l -> !l.contains("StartupInfo"))
                .filter(l -> l.contains("IllegalAccessError")
                        || l.contains("VerifyError")
                        || l.contains("NoClassDefFoundError")
                        || l.contains("NoSuchMethodError")
                        || l.contains("Failed to instrument")
                        || l.matches(".* \\[[^]]*] (WARN|ERROR|SEVERE) +(co\\.elastic|org\\.lucee).*"))
                .collect(java.util.stream.Collectors.toList());
        assertThat(failures).isEmpty();
    }

    // ------------------------------------------------------------------------------------------------ helpers

    /** The log of the container is mostly the debug output of the agent tracing types and spans: keeps the end of what is worth reading. */
    private static String relevant(String logs) {
        List<String> lines = java.util.Arrays.stream(logs.split("\n"))
                // what the plugin logged, the warnings and the errors: the rest is the agent tracing every type and
                // span
                .filter(l -> l.contains("org.lucee.apm.") || l.matches(".* (WARN|ERROR) .*") || l.contains("Exception"))
                .collect(java.util.stream.Collectors.toList());
        return String.join("\n", lines.subList(Math.max(0, lines.size() - 150), lines.size()));
    }

    /** Requests the page, and returns what the agent reported for it. */
    private Scenario run(String path) throws Exception {
        apm.reset();
        HttpResponse<String> response = http.send(
                HttpRequest.newBuilder(
                                URI.create("http://" + lucee.getHost() + ":" + lucee.getMappedPort(HTTP_PORT) + path))
                        .timeout(Duration.ofSeconds(60))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        JsonNode transaction = await().atMost(30, TimeUnit.SECONDS)
                .pollInterval(500, TimeUnit.MILLISECONDS)
                .until(() -> transactionOf(path), t -> t != null);
        return new Scenario(response.statusCode(), response.body(), transaction, apm.events());
    }

    private JsonNode transactionOf(String path) {
        JsonNode found = null;
        for (JsonNode event : apm.events()) {
            if (event.has("transaction")
                    && path.equals(event.get("transaction")
                            .path("context")
                            .path("request")
                            .path("url")
                            .path("pathname")
                            .asText())) {
                found = event.get("transaction");
            }
        }
        return found;
    }

    /** The transaction of the first delivery attempt of the mail submitted in the trace. */
    private JsonNode spoolerTransaction(String traceId) {
        Supplier<JsonNode> find = () -> {
            for (JsonNode event : apm.events()) {
                if (event.has("transaction")
                        && "Lucee mail spooler"
                                .equals(event.get("transaction").path("name").asText())
                        && traceId.equals(
                                event.get("transaction").path("trace_id").asText())) {
                    return event.get("transaction");
                }
            }
            return null;
        };
        // the spooler tries the delivery in its own thread, shortly after the submission
        return await().atMost(60, TimeUnit.SECONDS)
                .pollInterval(500, TimeUnit.MILLISECONDS)
                .until(find::get, t -> t != null);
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
}
