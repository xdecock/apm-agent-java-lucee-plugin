package org.lucee.apm.elastic;

import org.lucee.apm.LuceeSpreadsheetInstrumentation;

public class ElasticSpreadsheetInstrumentation extends ElasticInstrumentation {

    public ElasticSpreadsheetInstrumentation() {
        super(new LuceeSpreadsheetInstrumentation());
    }
}
