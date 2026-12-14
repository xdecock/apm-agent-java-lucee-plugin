package org.lucee.apm.otel;

import org.lucee.apm.LuceeMailSpoolerInstrumentation;

public class OtelMailSpoolerInstrumentation extends OtelInstrumentation {

    public OtelMailSpoolerInstrumentation() {
        super(new LuceeMailSpoolerInstrumentation());
    }
}
