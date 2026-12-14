package org.lucee.apm.otel;

import org.lucee.apm.LuceeJavaObjectInstrumentation;

public class OtelJavaObjectInstrumentation extends OtelInstrumentation {

    public OtelJavaObjectInstrumentation() {
        super(new LuceeJavaObjectInstrumentation());
    }
}
