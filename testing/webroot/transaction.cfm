<!--- a transaction without a datasource: Lucee begins, commits and ends it all the same --->
<cfscript>
transaction {
    transaction action="commit";
}
writeOutput("transaction done");
</cfscript>
