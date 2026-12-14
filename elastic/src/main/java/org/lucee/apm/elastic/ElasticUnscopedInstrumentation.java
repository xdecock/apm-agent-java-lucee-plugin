package org.lucee.apm.elastic;

import org.lucee.apm.LuceeUnscopedInstrumentation;

public class ElasticUnscopedInstrumentation extends ElasticInstrumentation {

    public ElasticUnscopedInstrumentation() {
        super(new LuceeUnscopedInstrumentation());
    }
}
