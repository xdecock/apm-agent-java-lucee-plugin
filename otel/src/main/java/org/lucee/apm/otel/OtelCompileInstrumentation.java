package org.lucee.apm.otel;

import org.lucee.apm.LuceeCompileInstrumentation;

public class OtelCompileInstrumentation extends OtelInstrumentation {

    public OtelCompileInstrumentation() {
        super(new LuceeCompileInstrumentation());
    }
}
