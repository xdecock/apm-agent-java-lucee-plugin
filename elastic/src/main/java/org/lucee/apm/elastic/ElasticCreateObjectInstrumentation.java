package org.lucee.apm.elastic;

import org.lucee.apm.LuceeCreateObjectInstrumentation;

public class ElasticCreateObjectInstrumentation extends ElasticInstrumentation {

    public ElasticCreateObjectInstrumentation() {
        super(new LuceeCreateObjectInstrumentation());
    }
}
