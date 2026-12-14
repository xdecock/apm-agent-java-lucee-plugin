<!--- file operations of a request: the spans are those of the operations, not of what they call --->
<cfset dir = getTempDirectory() & "apm-resource-" & createUUID()>
<cfset directoryCreate(dir)>
<cfset fileWrite(dir & "/a.txt", "hello")>
<cfset fileCopy(dir & "/a.txt", dir & "/b.txt")>
<cfset content = fileRead(dir & "/b.txt")>
<cfset names = directoryList(dir, false, "name")>
<cfset directoryDelete(dir, true)>
<cfoutput>#content# #arrayLen(names)#</cfoutput>
