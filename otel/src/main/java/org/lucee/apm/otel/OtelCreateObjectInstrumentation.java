package org.lucee.apm.otel;

import org.lucee.apm.LuceeCreateObjectInstrumentation;

public class OtelCreateObjectInstrumentation extends OtelInstrumentation {

    public OtelCreateObjectInstrumentation() {
        super(new LuceeCreateObjectInstrumentation());
    }
}
