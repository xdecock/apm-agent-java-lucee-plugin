package org.lucee.apm.elastic;

import org.lucee.apm.LuceeDbManagerInstrumentation;

public class ElasticDbManagerInstrumentation extends ElasticInstrumentation {

    public ElasticDbManagerInstrumentation() {
        super(new LuceeDbManagerInstrumentation());
    }
}
