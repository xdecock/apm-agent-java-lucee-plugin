package org.lucee.apm.otel;

import org.lucee.apm.LuceeDBManagerBeginIntegerInstrumentation;

public class OtelDBManagerBeginIntegerInstrumentation extends OtelInstrumentation {

    public OtelDBManagerBeginIntegerInstrumentation() {
        super(new LuceeDBManagerBeginIntegerInstrumentation());
    }
}
