package org.lucee.apm.elastic;

import org.lucee.apm.LuceeDbManagerGetConnectionInstrumentation;

public class ElasticDbManagerGetConnectionInstrumentation extends ElasticInstrumentation {

    public ElasticDbManagerGetConnectionInstrumentation() {
        super(new LuceeDbManagerGetConnectionInstrumentation());
    }
}
