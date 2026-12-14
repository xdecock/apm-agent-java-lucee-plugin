<cflock name="held" type="exclusive" timeout="5"><cfset sleep(1000)></cflock>
<cfoutput>done</cfoutput>
