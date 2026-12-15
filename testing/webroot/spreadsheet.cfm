<!--- the spreadsheet extension (cfspreadsheet) is installed by the image when the test class asks for it: an xls and an xlsx --->
<cfscript>
tmp = getTempDirectory() & "apm-sheet-" & createUUID();
directoryCreate(tmp);
try {
    xls = spreadsheetNew("Sheet1");
    spreadsheetSetCellValue(xls, "a", 1, 1);
    spreadsheetWrite(xls, tmp & "/a.xls", true);
    writeOutput("xls ok ");
    xlsx = spreadsheetNew("Sheet1", true);
    spreadsheetSetCellValue(xlsx, "b", 1, 1);
    spreadsheetWrite(xlsx, tmp & "/b.xlsx", true);
    writeOutput("xlsx ok");
} finally {
    directoryDelete(tmp, true);
}
</cfscript>
