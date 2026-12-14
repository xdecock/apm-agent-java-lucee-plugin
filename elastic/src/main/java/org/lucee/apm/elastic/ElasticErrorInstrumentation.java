package org.lucee.apm.elastic;

import org.lucee.apm.LuceeErrorInstrumentation;

public class ElasticErrorInstrumentation extends ElasticInstrumentation {

    public ElasticErrorInstrumentation() {
        super(new LuceeErrorInstrumentation());
    }
}
