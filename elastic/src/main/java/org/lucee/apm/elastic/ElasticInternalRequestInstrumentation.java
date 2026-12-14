package org.lucee.apm.elastic;

import org.lucee.apm.LuceeInternalRequestInstrumentation;

public class ElasticInternalRequestInstrumentation extends ElasticInstrumentation {

    public ElasticInternalRequestInstrumentation() {
        super(new LuceeInternalRequestInstrumentation());
    }
}
