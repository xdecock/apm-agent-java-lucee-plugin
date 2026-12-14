package org.lucee.apm.elastic;

import org.lucee.apm.LuceeRequestEndInstrumentation;

public class ElasticRequestEndInstrumentation extends ElasticInstrumentation {

    public ElasticRequestEndInstrumentation() {
        super(new LuceeRequestEndInstrumentation());
    }
}
