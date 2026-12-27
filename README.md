# APM instrumentations for Lucee

Traces of the [Lucee](https://www.lucee.org) CFML server, from 5.3 to 8.0, for the
[Elastic APM Java agent](https://github.com/elastic/apm-agent-java) (an external plugin) and for the
[OpenTelemetry Java agent](https://github.com/open-telemetry/opentelemetry-java-instrumentation) (an extension). One jar of each for all the versions. Lucee 7.1 and later ship the mail and a few other features as
extensions, and the instrumentations match both the core classes and the extension ones.

It started as a proposal for the agent ([elastic/apm-agent-java#4648](https://github.com/elastic/apm-agent-java/pull/4648)),
which the agent team prefers to see as an external plugin.

## Install the plugin of the Elastic agent

Build it (it needs a JDK 17 or later, the jars run wherever Lucee does)  (`./mvnw package`, the jar is `elastic/target/lucee-apm-elastic-<version>-plugin.jar`), put it in a directory of its
own and tell the agent where to find it:

```
-javaagent:/agent/elastic-apm-agent.jar
-Delastic.apm.plugins_dir=/agent/plugins
```

or `ELASTIC_APM_PLUGINS_DIR=/agent/plugins`. With the Lucee docker images the options go in `LUCEE_JAVA_OPTS`.

The plugin uses the public API of the agent (`co.elastic.apm.api`), which the agent only serves when the `public-api`
instrumentation is enabled (it is by default): do not disable it.

## OpenTelemetry Java agent

The same instrumentations run on the OpenTelemetry Java agent, as an extension. Put `lucee-apm-otel-<version>-extension.jar` next to
the agent and load it:

```
-javaagent:/agent/opentelemetry-javaagent.jar -Dotel.javaagent.extensions=/agent/lucee-apm-otel-<version>-extension.jar
```

The spans go wherever the agent exports to. OpenTelemetry has no span type, subtype, action or transaction type: they are the attributes
`lucee.span.type`, `lucee.span.subtype` and `lucee.span.action` (`lucee.framework` on the spans that stand for a unit of work).
Calls to another service (`cfhttp`, SMTP) are client spans with the attributes of the HTTP client and the destination, the rest are
internal spans. A mail delivery and an `internalRequest()` are child spans of the span that started them, not transactions of their
own. Errors are recorded as exception events. Each instrumentation is switched off with
`-Dotel.instrumentation.<name>.enabled=false`, `lucee-lock`, `lucee-cfhttp`... or `lucee` for all of them (except the measuring ones, see
below, which are off and switched on one by one).

A failure of an instrumentation never reaches the application: it is logged by `org.lucee.apm` (the first ten as warnings, then at `FINE`).

Built and tested against the agent 2.34.0 (the extension API is `alpha` and changes between releases: pin the agent version, test an
upgrade). The agent instruments the Apache HttpClient that `cfhttp` uses: the call makes a client span of its own, under the one of
the plugin, which is where the trace goes on to the server.

## Software bill of materials

Each jar of a release comes with its SBOM ([CycloneDX](https://cyclonedx.org) 1.6, JSON) next to it:
`lucee-apm-elastic-<version>-plugin.cdx.json` and `lucee-apm-otel-<version>-extension.cdx.json`. They list what is *in* the
jar (the modules of this project, and for the Elastic plugin the `apm-agent-api` that the shade plugin puts in it), not what
the agent or Lucee provide, nor the test dependencies. The build writes them to `target/`, and the CI (and the release)
checks that each one lists exactly the artifacts the jar contains (`.github/scripts/check-sbom.sh`).

## Agent versions

Built and tested against the Elastic APM Java agent 1.57.2. It only uses the plugin SDK and the public API (`co.elastic.apm.api`),
which the agent keeps stable, but no other agent version has been tested yet.

## What is reported

| What | Reported as | Group |
|---|---|---|
| Incoming request | transaction (through the servlet plugin of the agent) | |
| `internalRequest()` / `_internalRequest()` | span, and a transaction of the same trace for the request | `internal-request` |
| `cfhttp`, HTTP file access | `external/http` exit span, trace headers propagated | `http-client`, `lucee-cfhttp` |
| `cfexecute` | `process` span (action `execute`) named after the program, arguments are not reported | `execute` |
| `cflock` | `lock-exclusive` / `lock-shared` span, the time spent waiting for the lock (it ends once the lock is acquired) | `lock` |
| `cfmail` | `app/mailer` submission span in the request, then one `scheduled` transaction per delivery attempt of the spooler (same trace), with an `app/mailer` span for the SMTP send. Recipients, subject and body are never reported | `mail` |
| Spreadsheet writes | `app/internal` span, action `spreadsheet-write` | `spreadsheet` |
| Uncaught errors | error, reported once, at `ApplicationListener.onError` | `error` |
| Datasource transactions and connection acquisition | span | `transaction`, `get-connection` |
| Application listener hooks | `app/handler` span | `application` |
| Template compilation | span | `compilation` |
| Resources (file system, S3, ...) | `app/resource` span | `resource` |
| `createObject()`, Java method calls | span | `createobject`, `java-call` |
| `duplicate()` | span | `duplicate` |
| Image tag | span | `image` |
| Page loads (`PageSourceImpl#loadPage`) | no span: the number, total time and slowest page on the request. **Off by default** | `page-load` |
| Lookups of the undefined scope (variables without a scope) | no span: the number and total time on the request. **Off by default** | `unscoped` |

Errors that are expected are not reported: `cfabort`, `cflocation` and `cfcontent` (`lucee.runtime.exp.Abort`), and the files that are not
there (`FileNotFoundException`, `NoSuchFileException`) in a resource call. An exception that goes through a span marks it as failed, the error itself is
reported once, where Lucee gives up on the request. The agent's `ignore_exceptions` applies. Queries are left to the JDBC plugin of the agent, and templates and components
are not reported as spans of their own.

### Measuring instrumentations, off by default

`unscoped` and `page-load` measure rather than trace. A lookup of a variable without a scope (`foo` and not `variables.foo`) takes
microseconds and a page has thousands, a load of a template is instant when it is cached: a span for each would say nothing and fill
the transaction. They are counted and timed instead, and the request reports the totals once, when Lucee releases it, as labels of the
transaction (attributes of the span that is current when Lucee releases the request, the server span, with OpenTelemetry, the `.` of the names is a `_` in the labels of Elastic):

| Name | Value |
|---|---|
| `lucee.unscoped.lookups`, `lucee.unscoped.total_us` | the lookups of the request (the outermost ones, they call each other) and the microseconds they took |
| `lucee.page_load.count`, `lucee.page_load.total_us` | the loads of a template by `loadPage` and the microseconds in it: reading the class of a template that is not loaded yet, and compiling it if it changed |
| `lucee.page_load.slowest`, `lucee.page_load.slowest_us` | the slowest load and its template |

The time of a load is the time in the method. Lucee 5.3 declares `loadPage` `synchronized` and the instrumentation starts once the lock
is held: the wait for the lock is not in it (the later versions don't lock there). Compilations have a span of their own.

The lookups that are counted are `get`, `set`... of the scope, not the calls of functions, whose time is the function's. An `internalRequest()`
is counted with the request that makes it. A third instrumentation, `request-stats`, reports the totals when Lucee releases the request: it goes on
with either of the two.

They are off until you turn them on, each by itself:

- Elastic agent: `-Dlucee.apm.unscoped.enabled=true` and/or `-Dlucee.apm.page-load.enabled=true` (a JVM option, read when the agent
  starts; the agent's own `enable_experimental_instrumentations` is not involved, it turns on all of the agent's at once).
- OpenTelemetry agent: `-Dotel.instrumentation.lucee-unscoped.enabled=true` and/or `-Dotel.instrumentation.lucee-page-load.enabled=true`.

### Turning instrumentations off

All the groups belong to the `lucee` group too, so `disable_instrumentations=lucee` turns the plugin off, and
`disable_instrumentations=resource,java-call,createobject,duplicate` turns off the ones that create the most spans. A transaction keeps
`transaction_max_spans` spans (500 by default): on pages that loop over files, Java objects or structs these can push out the spans
that tell more, like `cfhttp`, `cflock` or `cfmail`.

### What the public API can not do

The plugin only uses the public API of the agent, which keeps it working across agent releases. It has a few limits compared to code
inside the agent:

- the `cfhttp` spans have no `http.url` and no status code in their context, the public API has no way to set them. They are labels
  instead, `labels.http_url` (without credentials, query and fragment) and `labels.http_status_code`, and the status code sets the
  outcome (4xx and 5xx are failures). The span also has the destination and the service target, so it shows in the dependencies;
- `resource` spans can't be discarded by the plugin when they are very short. Set
  [`span_min_duration`](https://www.elastic.co/docs/reference/apm/agent/java/config-core#config-span-min-duration) (for example
  `0.5ms`) to let the agent do it;
- the transactions the plugin starts (mail deliveries, `internalRequest`) are named and typed by the plugin, with the framework name
  `Lucee`.

## Layout

One code base of what is Lucee, one thin module per agent:

| Module | What |
|:-------|:-----|
| `tracing-api` | `HeaderSetter` and the signatures of `Tracing`, the facade the instrumentations are written against. Only `HeaderSetter` is shipped |
| `core` | The 26 instrumentations: matchers and advices, the error rules. They only know `Tracing`, never an agent |
| `elastic` | The plugin of the Elastic agent: its `Tracing` (public API `co.elastic.apm.api`), one adapter per instrumentation, the integration tests |
| `otel` | The extension of the OpenTelemetry Java agent: its `Tracing` (OpenTelemetry API), one module per instrumentation, the integration tests |

An agent may copy an advice into the instrumented class (the OpenTelemetry agent does before its 3.0) or run it isolated from it, so the advices only
refer to the JDK, Lucee and a short list of public helpers (`AdviceContractTest`), and the state that advices share (the re-entrancy guards,
what a request adds up, the mail submissions) is in those helpers. The integration tests check that it works with both agents; the
isolation rules of the OpenTelemetry agent are not documented by it, so another version of it may need a look. A module that supports another
agent supplies its own `Tracing` with the same methods (`ElasticModuleTest` and `OtelModuleTest` check that they are the same).

## Build and test

```
./mvnw package                  # the plugin jar, elastic/target
./mvnw verify                   # also runs the integration tests, which need docker
./mvnw verify -pl elastic -am -Dit.test='Lucee71IT'   # the Elastic plugin
./mvnw verify -pl otel -am -Dit.test='Lucee71OtelIT'  # the OpenTelemetry extension
./mvnw verify -Delastic.agent.version=1.57.2
./mvnw test -pl core -am -Plucee-6.2   # the matcher test, against the jar of another Lucee line
./run-version-matrix.sh         # ... and against all of them
```

- `elastic/src/test/java/org/lucee/apm/Lucee*IT`: the agent and the plugin run in the official `lucee/lucee` docker images, one test class per
  Lucee line (5.3, 5.4, 6.0, 6.1, 6.2, 7.0, 7.1, 8.0). A WireMock container plays the APM server, Mailpit receives the mails, and every
  event the agent reports is validated against the intake schemas of the APM server. The pages Lucee serves are in `testing/webroot`.
- `LuceeVersionMatrixTest` (core) loads the real Lucee jar of a line and asserts that every instrumentation matches a method of it, so that a
  Lucee change that breaks a matcher is found by the tests and not in production. It does not look at the classes that the core jar does not
  have: the image tag and the spreadsheets and, from 7.1, the mail. The integration tests cover the image tag (the extension is in the images,
  its tag class is named differently from Lucee 7 on: `ImageTagMatcherTest` pins the names) and the mail.
- `Lucee53SpreadsheetIT`, `62`, `71`, `80` (and the `…SpreadsheetOtelIT` ones) cover the spreadsheets: the images do not have the extension
  (`cfspreadsheet` 3.0.5), so these classes give it to the container. The test of the spreadsheets (tag `spreadsheet`) and the check of
  the logs (tag `log-check`) are the only ones that run in these classes, and the tests tagged `spreadsheet` are skipped in all the others.
  The logic is in `SpreadsheetSupport` (the same file in `elastic` and `otel`).
  - Skip: `-Dlucee.it.spreadsheet.skip=true` skips the spreadsheet classes (no container is started) and the spreadsheet test.
  - Cache: the `.lex` is downloaded once from the extension provider of Lucee into `~/.cache/lucee-apm-it` (change it with
    `-Dlucee.it.extension.cache=<dir>`; delete the file to fetch it again) and copied into `/opt/lucee/server/lucee-server/deploy`,
    where Lucee installs it when it starts. If the download fails, the container installs it itself (`LUCEE_EXTENSIONS`), which
    can take minutes: hence the long timeouts of these classes. CI caches the directory.
- `Lucee71StatsIT` and `Lucee71StatsOtelIT` are Lucee 7.1 with the measuring instrumentations switched on, and run the other tests too.

## Notes

- A matcher names the Lucee class and the method. A few match on a super type, because Lucee has several implementations (resources, datasource
  managers, `internalRequest`, spreadsheets, the undefined scope, `cfhttp`): the matrix test checks them against every line.
- `cfmail`: Lucee persists the queued mail and the spooler reads back a copy, so the object that was queued is not the one that is sent.
  The trace context is therefore kept by the id of the spooler task, and the delivery transaction continues from it.

## Code style

The Java code is formatted by [Spotless](https://github.com/diffplug/spotless) with the
[Palantir Java format](https://github.com/palantir/palantir-java-format) (4 spaces, 120 columns), unused imports are removed.
The `.editorconfig` sets the rest. It needs a JDK 17 or later, like the build.

```
./mvnw spotless:check    # what is not formatted
./mvnw spotless:apply    # formats it
```

The CI fails on code that is not formatted (the "Code style" check), and so does `./mvnw verify`
(`-Dspotless.check.skip=true` skips it while experimenting).

`git blame --ignore-revs-file .git-blame-ignore-revs` skips the commits that only format (`git config blame.ignoreRevsFile
.git-blame-ignore-revs` makes it the default).

## License

Apache License 2.0, see [LICENSE](LICENSE).
