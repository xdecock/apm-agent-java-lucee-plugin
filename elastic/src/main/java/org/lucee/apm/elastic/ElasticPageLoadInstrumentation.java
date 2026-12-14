package org.lucee.apm.elastic;

import org.lucee.apm.LuceePageLoadInstrumentation;

public class ElasticPageLoadInstrumentation extends ElasticInstrumentation {

    public ElasticPageLoadInstrumentation() {
        super(new LuceePageLoadInstrumentation());
    }
}
