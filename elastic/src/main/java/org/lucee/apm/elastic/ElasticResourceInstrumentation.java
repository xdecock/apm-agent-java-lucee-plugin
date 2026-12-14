package org.lucee.apm.elastic;

import org.lucee.apm.LuceeResourceInstrumentation;

public class ElasticResourceInstrumentation extends ElasticInstrumentation {

    public ElasticResourceInstrumentation() {
        super(new LuceeResourceInstrumentation());
    }
}
