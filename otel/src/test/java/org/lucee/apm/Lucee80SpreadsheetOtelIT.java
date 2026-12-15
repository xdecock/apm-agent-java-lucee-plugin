package org.lucee.apm;

/** Lucee 8.0 with the spreadsheet extension: runs the test of the spreadsheets, which the other classes skip. */
public class Lucee80SpreadsheetOtelIT extends AbstractOtelIT {
    public Lucee80SpreadsheetOtelIT() {
        super("8.0");
    }

    @Override
    java.util.Map<String, String> extraEnv() {
        return java.util.Collections.singletonMap("LUCEE_EXTENSIONS", SPREADSHEET_EXTENSION);
    }
}
