package org.lucee.apm;

/** Lucee 5.3 with the spreadsheet extension: runs the test of the spreadsheets, which the other classes skip. */
public class Lucee53SpreadsheetOtelIT extends AbstractOtelIT {
    public Lucee53SpreadsheetOtelIT() {
        super("5.3");
    }

    @Override
    boolean withSpreadsheetExtension() {
        return true;
    }
}
