# Launcher (proof of concept)

Starts Lucee with an upstream APM agent and the instrumentations of this project, from pinned and checksummed downloads.

```
./fetch-agents.sh [elastic|otel|all]     # downloads into agents/ (ignored by git), fails on a SHA-256 mismatch
docker compose --profile elastic up      # or --profile otel; LUCEE_TAG=7.1 picks the Lucee image
```

`versions.properties` pins the plugin release and the agent versions and the SHA-256 of every jar. To bump a version, change the
version and the hash together.

Checked: Lucee 6.2 starts with the Elastic agent 1.57.2 and loads `lucee-apm-elastic-plugin.jar`, and with the OpenTelemetry agent
2.34.0 and the extension on the command line. Checked with the CommandBox module (CommandBox 6.3.5, Lucee 6.2, Linux): both agents load and
spans reach a local receiver. Not checked: spans from the Docker Compose setup, other Lucee lines, Windows and macOS.
