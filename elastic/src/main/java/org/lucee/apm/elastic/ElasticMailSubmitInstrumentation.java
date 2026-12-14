package org.lucee.apm.elastic;

import org.lucee.apm.LuceeMailSubmitInstrumentation;

public class ElasticMailSubmitInstrumentation extends ElasticInstrumentation {

    public ElasticMailSubmitInstrumentation() {
        super(new LuceeMailSubmitInstrumentation());
    }
}
