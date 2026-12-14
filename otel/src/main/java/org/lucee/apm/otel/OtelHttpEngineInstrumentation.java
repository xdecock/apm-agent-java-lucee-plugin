package org.lucee.apm.otel;

import org.lucee.apm.LuceeHttpEngineInstrumentation;

public class OtelHttpEngineInstrumentation extends OtelInstrumentation {

    public OtelHttpEngineInstrumentation() {
        super(new LuceeHttpEngineInstrumentation());
    }
}
