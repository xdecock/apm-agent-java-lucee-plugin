package org.lucee.apm.otel;

import org.lucee.apm.LuceeMailSendInstrumentation;

public class OtelMailSendInstrumentation extends OtelInstrumentation {

    public OtelMailSendInstrumentation() {
        super(new LuceeMailSendInstrumentation());
    }
}
