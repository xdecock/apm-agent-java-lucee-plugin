package org.lucee.apm;

/** Lucee 7.1 with the spreadsheet extension: runs the test of the spreadsheets, which the other classes skip. */
public class Lucee71SpreadsheetOtelIT extends AbstractOtelIT {
    public Lucee71SpreadsheetOtelIT() {
        super("7.1");
    }

    @Override
    boolean withSpreadsheetExtension() {
        return true;
    }
}
