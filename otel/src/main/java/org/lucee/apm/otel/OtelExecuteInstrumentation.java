package org.lucee.apm.otel;

import org.lucee.apm.LuceeExecuteInstrumentation;

public class OtelExecuteInstrumentation extends OtelInstrumentation {

    public OtelExecuteInstrumentation() {
        super(new LuceeExecuteInstrumentation());
    }
}
