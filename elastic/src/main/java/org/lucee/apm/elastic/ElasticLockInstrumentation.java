package org.lucee.apm.elastic;

import org.lucee.apm.LuceeLockInstrumentation;

public class ElasticLockInstrumentation extends ElasticInstrumentation {

    public ElasticLockInstrumentation() {
        super(new LuceeLockInstrumentation());
    }
}
