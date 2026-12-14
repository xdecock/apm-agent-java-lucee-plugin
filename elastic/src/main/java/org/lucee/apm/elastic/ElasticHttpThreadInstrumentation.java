package org.lucee.apm.elastic;

import org.lucee.apm.LuceeHttpThreadInstrumentation;

public class ElasticHttpThreadInstrumentation extends ElasticInstrumentation {

    public ElasticHttpThreadInstrumentation() {
        super(new LuceeHttpThreadInstrumentation());
    }
}
