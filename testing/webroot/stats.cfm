<!--- unscoped variables (counter, i) are looked up in the scopes one after the other, and a template is loaded --->
<cfset counter = 0>
<cfloop from="1" to="500" index="i"><cfset counter = counter + i></cfloop>
<cfinclude template="stats-included.cfm">
<cfoutput>#counter#</cfoutput>
