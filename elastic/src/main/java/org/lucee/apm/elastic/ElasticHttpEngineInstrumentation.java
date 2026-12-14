package org.lucee.apm.elastic;

import org.lucee.apm.LuceeHttpEngineInstrumentation;

public class ElasticHttpEngineInstrumentation extends ElasticInstrumentation {

    public ElasticHttpEngineInstrumentation() {
        super(new LuceeHttpEngineInstrumentation());
    }
}
