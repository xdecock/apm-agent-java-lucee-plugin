package org.lucee.apm.otel;

import org.lucee.apm.LuceeDbManagerGetConnectionInstrumentation;

public class OtelDbManagerGetConnectionInstrumentation extends OtelInstrumentation {

    public OtelDbManagerGetConnectionInstrumentation() {
        super(new LuceeDbManagerGetConnectionInstrumentation());
    }
}
