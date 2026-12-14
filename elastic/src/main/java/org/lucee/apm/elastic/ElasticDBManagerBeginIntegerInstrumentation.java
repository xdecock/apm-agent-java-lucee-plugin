package org.lucee.apm.elastic;

import org.lucee.apm.LuceeDBManagerBeginIntegerInstrumentation;

public class ElasticDBManagerBeginIntegerInstrumentation extends ElasticInstrumentation {

    public ElasticDBManagerBeginIntegerInstrumentation() {
        super(new LuceeDBManagerBeginIntegerInstrumentation());
    }
}
