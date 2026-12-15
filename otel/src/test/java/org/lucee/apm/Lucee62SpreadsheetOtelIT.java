package org.lucee.apm;

/** Lucee 6.2 with the spreadsheet extension: runs the test of the spreadsheets, which the other classes skip. */
public class Lucee62SpreadsheetOtelIT extends AbstractOtelIT {
    public Lucee62SpreadsheetOtelIT() {
        super("6.2");
    }

    @Override
    java.util.Map<String, String> extraEnv() {
        return java.util.Collections.singletonMap("LUCEE_EXTENSIONS", SPREADSHEET_EXTENSION);
    }
}
