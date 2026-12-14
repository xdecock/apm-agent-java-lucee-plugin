package org.lucee.apm.otel;

import org.lucee.apm.LuceeDbManagerInstrumentation;

public class OtelDbManagerInstrumentation extends OtelInstrumentation {

    public OtelDbManagerInstrumentation() {
        super(new LuceeDbManagerInstrumentation());
    }
}
