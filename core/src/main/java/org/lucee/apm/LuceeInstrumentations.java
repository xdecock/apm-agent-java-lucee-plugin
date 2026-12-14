package org.lucee.apm;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Every instrumentation of Lucee, for the agents to register.
 */
public final class LuceeInstrumentations {

    private LuceeInstrumentations() {}

    public static List<LuceeInstrumentation> all() {
        return Collections.unmodifiableList(Arrays.<LuceeInstrumentation>asList(
                new LuceeApplicationInstrumentation(),
                new LuceeCompileInstrumentation(),
                new LuceeCreateObjectInstrumentation(),
                new LuceeDBManagerBeginIntegerInstrumentation(),
                new LuceeDBManagerBeginStringInstrumentation(),
                new LuceeDbManagerGetConnectionInstrumentation(),
                new LuceeDbManagerInstrumentation(),
                new LuceeDuplicateInstrumentation(),
                new LuceeErrorInstrumentation(),
                new LuceeExecuteInstrumentation(),
                new LuceeExtensionImageTagInstrumentation(),
                new LuceeHttpEngineInstrumentation(),
                new LuceeHttpInstrumentation(),
                new LuceeHttpThreadInstrumentation(),
                new LuceeInternalRequestInstrumentation(),
                new LuceeJavaObjectInstrumentation(),
                new LuceeLockInstrumentation(),
                new LuceeMailQueueInstrumentation(),
                new LuceeMailSendInstrumentation(),
                new LuceeMailSpoolerInstrumentation(),
                new LuceeMailSubmitInstrumentation(),
                new LuceePageLoadInstrumentation(),
                new LuceeRequestEndInstrumentation(),
                new LuceeResourceInstrumentation(),
                new LuceeSpreadsheetInstrumentation(),
                new LuceeUnscopedInstrumentation()));
    }
}
