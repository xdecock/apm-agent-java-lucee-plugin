package org.lucee.apm.elastic;

import org.lucee.apm.LuceeHttpInstrumentation;

public class ElasticHttpInstrumentation extends ElasticInstrumentation {

    public ElasticHttpInstrumentation() {
        super(new LuceeHttpInstrumentation());
    }
}
