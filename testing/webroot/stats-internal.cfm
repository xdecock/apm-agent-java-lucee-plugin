<!--- unscoped lookups before and after an internalRequest(): the request reports all of them, the internal request none --->
<cfset counter = 0>
<cfloop from="1" to="400" index="i"><cfset counter = counter + i></cfloop>
<cfset inner = internalRequest("/stats-included.cfm", "GET")>
<cfloop from="1" to="50" index="j"><cfset counter = counter + j></cfloop>
<cfoutput>#counter# #inner.status#</cfoutput>
