package org.lucee.apm;

/** Lucee 5.3 with the spreadsheet extension: runs the test of the spreadsheets, which the other classes skip. */
public class Lucee53SpreadsheetIT extends AbstractLuceeIT {
    public Lucee53SpreadsheetIT() {
        super("5.3");
    }

    @Override
    java.util.Map<String, String> extraEnv() {
        return java.util.Collections.singletonMap("LUCEE_EXTENSIONS", SPREADSHEET_EXTENSION);
    }
}
