<!--- file operations of a request: the spans are those of the operations, not of what they call --->
<cfscript>
dir = getTempDirectory() & "apm-resource-" & createUUID();
directoryCreate(dir);
try {
    fileWrite(dir & "/a.txt", "hello");
    fileCopy(dir & "/a.txt", dir & "/b.txt");
    content = fileRead(dir & "/b.txt");
    names = directoryList(dir, false, "name");
} finally {
    directoryDelete(dir, true);
}
writeOutput(content & " " & arrayLen(names));
</cfscript>
