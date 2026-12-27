<!--- the spreadsheet extension (cfspreadsheet) is installed in the image by the test class (see SpreadsheetSupport): an xls and an xlsx --->
<cfscript>
tmp = getTempDirectory() & "apm-sheet-" & createUUID();
try {
    directoryCreate(tmp);
    xls = spreadsheetNew("Sheet1");
    spreadsheetSetCellValue(xls, "a", 1, 1);
    spreadsheetWrite(xls, tmp & "/a.xls", true);
    writeOutput("xls ok ");
    xlsx = spreadsheetNew("Sheet1", true);
    spreadsheetSetCellValue(xlsx, "b", 1, 1);
    spreadsheetWrite(xlsx, tmp & "/b.xlsx", true);
    writeOutput("xlsx ok");
} finally {
    if (directoryExists(tmp)) {
        directoryDelete(tmp, true);
    }
}
</cfscript>
