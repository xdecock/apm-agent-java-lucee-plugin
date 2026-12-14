package org.lucee.apm.otel;

import org.lucee.apm.LuceeApplicationInstrumentation;

public class OtelApplicationInstrumentation extends OtelInstrumentation {

    public OtelApplicationInstrumentation() {
        super(new LuceeApplicationInstrumentation());
    }
}
