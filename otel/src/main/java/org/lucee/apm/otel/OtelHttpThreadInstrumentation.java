package org.lucee.apm.otel;

import org.lucee.apm.LuceeHttpThreadInstrumentation;

public class OtelHttpThreadInstrumentation extends OtelInstrumentation {

    public OtelHttpThreadInstrumentation() {
        super(new LuceeHttpThreadInstrumentation());
    }
}
