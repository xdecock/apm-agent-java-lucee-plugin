package org.lucee.apm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The spans the OpenTelemetry agent exported, from the OTLP/JSON lines of its {@code logging-otlp} exporter in the log of
 * the container.
 */
class OtelSpans {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    static final int INTERNAL = 1;
    static final int SERVER = 2;
    static final int CLIENT = 3;

    final List<Span> all;

    private OtelSpans(List<Span> all) {
        this.all = all;
    }

    static OtelSpans parse(String log) {
        List<Span> spans = new ArrayList<>();
        for (String line : log.split("\n")) {
            // the exporter logs one JSON document per batch and resource: {"resource":{...},"scopeSpans":[...]}
            int start = line.indexOf("OtlpJsonLoggingSpanExporter - ");
            if (start < 0) {
                continue;
            }
            try {
                JsonNode root = MAPPER.readTree(line.substring(start + "OtlpJsonLoggingSpanExporter - ".length()));
                for (JsonNode scope : root.path("scopeSpans")) {
                    for (JsonNode span : scope.path("spans")) {
                        spans.add(new Span(scope.path("scope").path("name").asText(), span));
                    }
                }
            } catch (Exception e) {
                // a line that is cut: the next read has it whole
            }
        }
        return new OtelSpans(spans);
    }

    OtelSpans ofTrace(String traceId) {
        return new OtelSpans(
                all.stream().filter(s -> s.traceId().equals(traceId)).collect(java.util.stream.Collectors.toList()));
    }

    List<Span> named(String name) {
        return all.stream().filter(s -> s.name().equals(name)).collect(Collectors.toList());
    }

    List<Span> ofType(String type, String subtype) {
        return all.stream()
                .filter(s -> type.equals(s.attribute("lucee.span.type"))
                        && (subtype == null || subtype.equals(s.attribute("lucee.span.subtype"))))
                .collect(Collectors.toList());
    }

    List<Span> withAction(String action) {
        return all.stream()
                .filter(s -> action.equals(s.attribute("lucee.span.action")))
                .collect(Collectors.toList());
    }

    Span byId(String id) {
        return all.stream().filter(s -> s.spanId().equals(id)).findFirst().orElse(null);
    }

    @Override
    public String toString() {
        return all.stream().map(Span::toString).collect(Collectors.joining("\n"));
    }

    static class Span {
        final String scope;
        final JsonNode json;

        Span(String scope, JsonNode json) {
            this.scope = scope;
            this.json = json;
        }

        String name() {
            return json.path("name").asText();
        }

        String traceId() {
            return json.path("traceId").asText();
        }

        String spanId() {
            return json.path("spanId").asText();
        }

        String parentId() {
            return json.path("parentSpanId").asText();
        }

        int kind() {
            return json.path("kind").asInt();
        }

        /** The string or number of the attribute, as text; null when there is none. */
        String attribute(String key) {
            for (JsonNode a : json.path("attributes")) {
                if (key.equals(a.path("key").asText())) {
                    JsonNode v = a.path("value");
                    return v.fieldNames().hasNext()
                            ? v.get(v.fieldNames().next()).asText()
                            : null;
                }
            }
            return null;
        }

        /** 0 unset, 1 ok, 2 error. */
        int status() {
            return json.path("status").path("code").asInt();
        }

        List<JsonNode> events(String name) {
            List<JsonNode> events = new ArrayList<>();
            for (JsonNode e : json.path("events")) {
                if (name.equals(e.path("name").asText())) {
                    events.add(e);
                }
            }
            return events;
        }

        double millis() {
            return (json.path("endTimeUnixNano").asLong()
                            - json.path("startTimeUnixNano").asLong())
                    / 1e6;
        }

        @Override
        public String toString() {
            return name() + " kind=" + kind() + " id=" + spanId() + " parent=" + parentId() + " "
                    + json.path("attributes");
        }
    }
}
