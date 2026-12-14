package org.lucee.apm.otel;

import org.lucee.apm.LuceeMailQueueInstrumentation;

public class OtelMailQueueInstrumentation extends OtelInstrumentation {

    public OtelMailQueueInstrumentation() {
        super(new LuceeMailQueueInstrumentation());
    }
}
