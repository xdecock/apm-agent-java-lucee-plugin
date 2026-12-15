package org.lucee.apm;

/** Lucee 7.1 with the spreadsheet extension: runs the test of the spreadsheets, which the other classes skip. */
public class Lucee71SpreadsheetIT extends AbstractLuceeIT {
    public Lucee71SpreadsheetIT() {
        super("7.1");
    }

    @Override
    java.util.Map<String, String> extraEnv() {
        return java.util.Collections.singletonMap("LUCEE_EXTENSIONS", SPREADSHEET_EXTENSION);
    }
}
