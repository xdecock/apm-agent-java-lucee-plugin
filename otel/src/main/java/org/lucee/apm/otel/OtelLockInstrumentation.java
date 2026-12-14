package org.lucee.apm.otel;

import org.lucee.apm.LuceeLockInstrumentation;

public class OtelLockInstrumentation extends OtelInstrumentation {

    public OtelLockInstrumentation() {
        super(new LuceeLockInstrumentation());
    }
}
