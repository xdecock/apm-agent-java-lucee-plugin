package org.lucee.apm.otel;

import org.lucee.apm.LuceeResourceInstrumentation;

public class OtelResourceInstrumentation extends OtelInstrumentation {

    public OtelResourceInstrumentation() {
        super(new LuceeResourceInstrumentation());
    }
}
