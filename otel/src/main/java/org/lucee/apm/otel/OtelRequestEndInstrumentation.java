package org.lucee.apm.otel;

import org.lucee.apm.LuceeRequestEndInstrumentation;

public class OtelRequestEndInstrumentation extends OtelInstrumentation {

    public OtelRequestEndInstrumentation() {
        super(new LuceeRequestEndInstrumentation());
    }
}
