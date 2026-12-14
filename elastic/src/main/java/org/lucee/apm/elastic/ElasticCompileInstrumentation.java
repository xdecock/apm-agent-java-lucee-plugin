package org.lucee.apm.elastic;

import org.lucee.apm.LuceeCompileInstrumentation;

public class ElasticCompileInstrumentation extends ElasticInstrumentation {

    public ElasticCompileInstrumentation() {
        super(new LuceeCompileInstrumentation());
    }
}
