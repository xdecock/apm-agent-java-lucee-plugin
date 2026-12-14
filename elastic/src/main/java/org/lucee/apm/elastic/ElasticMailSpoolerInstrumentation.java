package org.lucee.apm.elastic;

import org.lucee.apm.LuceeMailSpoolerInstrumentation;

public class ElasticMailSpoolerInstrumentation extends ElasticInstrumentation {

    public ElasticMailSpoolerInstrumentation() {
        super(new LuceeMailSpoolerInstrumentation());
    }
}
