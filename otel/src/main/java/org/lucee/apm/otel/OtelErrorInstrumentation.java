package org.lucee.apm.otel;

import org.lucee.apm.LuceeErrorInstrumentation;

public class OtelErrorInstrumentation extends OtelInstrumentation {

    public OtelErrorInstrumentation() {
        super(new LuceeErrorInstrumentation());
    }
}
