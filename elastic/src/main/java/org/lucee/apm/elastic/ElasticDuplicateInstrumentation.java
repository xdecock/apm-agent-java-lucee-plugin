package org.lucee.apm.elastic;

import org.lucee.apm.LuceeDuplicateInstrumentation;

public class ElasticDuplicateInstrumentation extends ElasticInstrumentation {

    public ElasticDuplicateInstrumentation() {
        super(new LuceeDuplicateInstrumentation());
    }
}
