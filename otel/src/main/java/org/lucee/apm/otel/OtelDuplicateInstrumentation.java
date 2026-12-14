package org.lucee.apm.otel;

import org.lucee.apm.LuceeDuplicateInstrumentation;

public class OtelDuplicateInstrumentation extends OtelInstrumentation {

    public OtelDuplicateInstrumentation() {
        super(new LuceeDuplicateInstrumentation());
    }
}
