package org.lucee.apm.otel;

import org.lucee.apm.LuceeDBManagerBeginStringInstrumentation;

public class OtelDBManagerBeginStringInstrumentation extends OtelInstrumentation {

    public OtelDBManagerBeginStringInstrumentation() {
        super(new LuceeDBManagerBeginStringInstrumentation());
    }
}
