package org.lucee.apm.otel;

import org.lucee.apm.LuceeHttpInstrumentation;

public class OtelHttpInstrumentation extends OtelInstrumentation {

    public OtelHttpInstrumentation() {
        super(new LuceeHttpInstrumentation());
    }
}
