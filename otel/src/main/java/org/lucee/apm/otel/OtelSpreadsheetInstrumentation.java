package org.lucee.apm.otel;

import org.lucee.apm.LuceeSpreadsheetInstrumentation;

public class OtelSpreadsheetInstrumentation extends OtelInstrumentation {

    public OtelSpreadsheetInstrumentation() {
        super(new LuceeSpreadsheetInstrumentation());
    }
}
