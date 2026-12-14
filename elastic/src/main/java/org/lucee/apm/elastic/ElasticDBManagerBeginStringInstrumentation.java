package org.lucee.apm.elastic;

import org.lucee.apm.LuceeDBManagerBeginStringInstrumentation;

public class ElasticDBManagerBeginStringInstrumentation extends ElasticInstrumentation {

    public ElasticDBManagerBeginStringInstrumentation() {
        super(new LuceeDBManagerBeginStringInstrumentation());
    }
}
