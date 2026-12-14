package org.lucee.apm.elastic;

import org.lucee.apm.LuceeMailQueueInstrumentation;

public class ElasticMailQueueInstrumentation extends ElasticInstrumentation {

    public ElasticMailQueueInstrumentation() {
        super(new LuceeMailQueueInstrumentation());
    }
}
