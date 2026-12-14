package org.lucee.apm.elastic;

import org.lucee.apm.LuceeExtensionImageTagInstrumentation;

public class ElasticExtensionImageTagInstrumentation extends ElasticInstrumentation {

    public ElasticExtensionImageTagInstrumentation() {
        super(new LuceeExtensionImageTagInstrumentation());
    }
}
