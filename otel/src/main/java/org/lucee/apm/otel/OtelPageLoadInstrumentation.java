package org.lucee.apm.otel;

import org.lucee.apm.LuceePageLoadInstrumentation;

public class OtelPageLoadInstrumentation extends OtelInstrumentation {

    public OtelPageLoadInstrumentation() {
        super(new LuceePageLoadInstrumentation());
    }
}
