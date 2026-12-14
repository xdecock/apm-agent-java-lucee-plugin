package org.lucee.apm.elastic;

import org.lucee.apm.LuceeMailSendInstrumentation;

public class ElasticMailSendInstrumentation extends ElasticInstrumentation {

    public ElasticMailSendInstrumentation() {
        super(new LuceeMailSendInstrumentation());
    }
}
