package org.lucee.apm.elastic;

import org.lucee.apm.LuceeJavaObjectInstrumentation;

public class ElasticJavaObjectInstrumentation extends ElasticInstrumentation {

    public ElasticJavaObjectInstrumentation() {
        super(new LuceeJavaObjectInstrumentation());
    }
}
