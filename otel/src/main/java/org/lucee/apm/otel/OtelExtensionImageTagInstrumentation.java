package org.lucee.apm.otel;

import org.lucee.apm.LuceeExtensionImageTagInstrumentation;

public class OtelExtensionImageTagInstrumentation extends OtelInstrumentation {

    public OtelExtensionImageTagInstrumentation() {
        super(new LuceeExtensionImageTagInstrumentation());
    }
}
