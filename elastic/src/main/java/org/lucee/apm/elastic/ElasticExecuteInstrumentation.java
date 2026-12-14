package org.lucee.apm.elastic;

import org.lucee.apm.LuceeExecuteInstrumentation;

public class ElasticExecuteInstrumentation extends ElasticInstrumentation {

    public ElasticExecuteInstrumentation() {
        super(new LuceeExecuteInstrumentation());
    }
}
