<!--- a template that did not exist a moment ago: it is compiled when it is included, whatever ran before --->
<cfscript>
name = "compiled-" & createUUID() & ".cfm";
file = expandPath("./" & name);
fileWrite(file, "<cfoutput>generated</cfoutput>");
try {
    include "/#name#";
} finally {
    fileDelete(file);
}
</cfscript>
