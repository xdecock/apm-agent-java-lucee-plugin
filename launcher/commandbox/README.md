# Lucee APM for CommandBox

Starts a CommandBox Lucee server with the Elastic APM or OpenTelemetry Java agent and the
[Lucee instrumentations](https://github.com/xdecock/apm-agent-java-lucee-plugin).

**Proof of concept.** Tried with CommandBox 6.3.5 and Lucee 6.2 on Linux, with both agents.

## Install

```
box install commandbox-lucee-apm
```

## Use

Choose the agent in the `server.json` of your server, then start it:

```json
{
    "luceeapm": { "agent": "elastic" }
}
```

`agent` is `elastic` or `otel`. Without it, or with `none`, the module does nothing.

At the first start the agent and the plugin (or extension) are downloaded into `lucee-apm/` in the CommandBox home, from
Maven Central and the GitHub releases of the project. Versions and SHA-256 are pinned in `versions.properties`; a jar that
does not match is not used, and the server starts without the agent.

## Configure the agent

The module only loads the agent. Set it up as usual, with environment variables or JVM arguments, for example
`ELASTIC_APM_SERVER_URL` and `ELASTIC_APM_SERVICE_NAME`, or `OTEL_EXPORTER_OTLP_ENDPOINT` and `OTEL_SERVICE_NAME`.

What is reported, and how to switch instrumentations off, is in the
[project readme](https://github.com/xdecock/apm-agent-java-lucee-plugin#readme).

## License

Apache License 2.0.
