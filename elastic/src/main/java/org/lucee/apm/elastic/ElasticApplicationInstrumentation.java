package org.lucee.apm.elastic;

import org.lucee.apm.LuceeApplicationInstrumentation;

public class ElasticApplicationInstrumentation extends ElasticInstrumentation {

    public ElasticApplicationInstrumentation() {
        super(new LuceeApplicationInstrumentation());
    }
}
