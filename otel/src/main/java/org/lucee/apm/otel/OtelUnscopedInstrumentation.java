package org.lucee.apm.otel;

import org.lucee.apm.LuceeUnscopedInstrumentation;

public class OtelUnscopedInstrumentation extends OtelInstrumentation {

    public OtelUnscopedInstrumentation() {
        super(new LuceeUnscopedInstrumentation());
    }
}
