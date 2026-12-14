# Elastic APM Java agent plugin for Lucee

External plugin of the [Elastic APM Java agent](https://github.com/elastic/apm-agent-java) for the
[Lucee](https://www.lucee.org) CFML server (5.3 to 8.0). It lives outside of the agent: the agent loads it from the
[`plugins_dir`](https://www.elastic.co/docs/reference/apm/agent/java/config-core#config-plugins-dir).

```
-javaagent:/agent/elastic-apm-agent.jar -Delastic.apm.plugins_dir=/agent/plugins
```

## Status

Port of the instrumentations proposed in [elastic/apm-agent-java#4648](https://github.com/elastic/apm-agent-java/pull/4648),
which the agent team prefers to see as a plugin. Only `cflock` is ported so far, to prove the route end to end.

## Which API

The plugin may not use the internal classes of the agent (`co.elastic.apm.agent.tracer.*`, `GlobalTracer`...), they change
between releases. Two public ways to create spans exist:

| | OpenTelemetry API (what the plugin example uses) | Public API of the agent (`co.elastic.apm.api`) |
|---|---|---|
| span type, subtype, action | inferred by the bridge from attributes (`db.system`, `http.url`...), otherwise `app/internal` or `unknown`; no action | set explicitly |
| transaction type | `request`, `messaging` or `unknown` | set explicitly (`scheduled`, ...) |
| exit span | `SpanKind.CLIENT` | `startExitSpan(type, subtype, action)` |
| remote parent | W3C context | `startTransactionWithRemoteParent` |
| framework name | `OpenTelemetry` | `setFrameworkName` |

The public API keeps everything the Lucee instrumentations report today, so that is what this plugin uses. The OpenTelemetry
API would flatten the spans of the plugin to `app/internal` and lose their actions.

## Build and test

```
mvn verify                      # needs docker: the plugin runs in the official lucee/lucee images
mvn verify -Dit.test='Lucee71IT#lock*'
mvn verify -Delastic.agent.version=1.57.2
```

The integration tests start the agent and the plugin in a Lucee container, with a mock APM server and a mail catcher, one test
class per Lucee line.
