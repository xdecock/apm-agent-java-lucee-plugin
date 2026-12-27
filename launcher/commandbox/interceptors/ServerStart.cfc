component extends="commandbox.system.Interceptor" {

	/** Announced by CommandBox before it builds the command line of the server: JVMargsArray is still ours to change. */
	function onServerStart( required struct interceptData ) {
		var info = interceptData.serverInfo;
		var agent = settingOf( interceptData, "agent" );
		if ( !len( agent ) || agent == "none" ) return;
		if ( !listFindNoCase( "elastic,otel", agent ) ) {
			warn( "luceeapm.agent must be 'elastic' or 'otel', not '#agent#': no agent." );
			return;
		}

		try {
			var versions = readVersions();
			var dir = expandPath( "/commandbox-home" ).replace( "\", "/", "all" ) & "/lucee-apm/" & versions[ "plugin.version" ];
			var files = ( agent == "elastic" )
				? [
					{ url: "https://repo1.maven.org/maven2/co/elastic/apm/elastic-apm-agent/#versions[ 'elastic.agent.version' ]#/elastic-apm-agent-#versions[ 'elastic.agent.version' ]#.jar", sha: versions[ "elastic.agent.sha256" ], path: "elastic/elastic-apm-agent.jar" },
					{ url: releaseUrl( versions, "lucee-apm-elastic-#versions[ 'plugin.version' ]#-plugin.jar" ), sha: versions[ "elastic.plugin.sha256" ], path: "elastic/plugins/lucee-apm-elastic-plugin.jar" }
				]
				: [
					{ url: "https://repo1.maven.org/maven2/io/opentelemetry/javaagent/opentelemetry-javaagent/#versions[ 'otel.agent.version' ]#/opentelemetry-javaagent-#versions[ 'otel.agent.version' ]#.jar", sha: versions[ "otel.agent.sha256" ], path: "otel/opentelemetry-javaagent.jar" },
					{ url: releaseUrl( versions, "lucee-apm-otel-#versions[ 'plugin.version' ]#-extension.jar" ), sha: versions[ "otel.extension.sha256" ], path: "otel/extensions/lucee-apm-otel-extension.jar" }
				];
			for ( var f in files ) ensure( f.url, f.sha, dir & "/" & f.path );
		} catch ( any e ) {
			warn( "the agent is not used: #e.message#" );
			return;
		}

		// the user's own arguments stay, and so does a -javaagent or a setting of theirs
		var args = info.JVMargsArray;
		var existing = arrayToList( args, " " ) & " " & info.JVMargs;
		if ( existing contains "-javaagent:" & dir ) return;
		if ( agent == "elastic" ) {
			args.append( "-javaagent:#dir#/elastic/elastic-apm-agent.jar" );
			if ( !( existing contains "-Delastic.apm.plugins_dir" ) ) args.append( "-Delastic.apm.plugins_dir=#dir#/elastic/plugins" );
		} else {
			args.append( "-javaagent:#dir#/otel/opentelemetry-javaagent.jar" );
			if ( !( existing contains "-Dotel.javaagent.extensions" ) ) args.append( "-Dotel.javaagent.extensions=#dir#/otel/extensions/lucee-apm-otel-extension.jar" );
		}
		log.info( "Lucee APM: #agent# agent from #dir#" );
		if ( structKeyExists( variables, "print" ) ) print.line( "Lucee APM: #agent# agent" ).toConsole();
	}

	// ---- helpers

	private string function settingOf( required struct d, required string key ) {
		var json = d.serverJSON ?: {};
		var defaults = d.defaults ?: {};
		if ( isStruct( json.luceeapm ?: "" ) && structKeyExists( json.luceeapm, key ) ) return json.luceeapm[ key ];
		if ( isStruct( defaults.luceeapm ?: "" ) && structKeyExists( defaults.luceeapm, key ) ) return defaults.luceeapm[ key ];
		return "";
	}

	private string function releaseUrl( versions, file ) {
		return "https://github.com/#versions[ 'plugin.repo' ]#/releases/download/v#versions[ 'plugin.version' ]#/#file#";
	}

	private struct function readVersions() {
		var props = createObject( "java", "java.util.Properties" ).init();
		var stream = createObject( "java", "java.io.FileInputStream" ).init( getDirectoryFromPath( getCurrentTemplatePath() ) & "../versions.properties" );
		try { props.load( stream ); } finally { stream.close(); }
		var result = {};
		for ( var k in props.stringPropertyNames() ) result[ k ] = props.getProperty( k );
		return result;
	}

	private function ensure( required string source, required string sha, required string target ) {
		if ( fileExists( target ) && sha256( target ) == sha ) return;
		directoryCreate( getDirectoryFromPath( target ), true, true );
		var part = target & ".part";
		cfhttp( url = source, method = "GET", file = getFileFromPath( part ), path = getDirectoryFromPath( part ), redirect = true, throwOnError = true, timeout = 300 );
		if ( sha256( part ) != sha ) {
			fileDelete( part );
			throw( message = "SHA-256 mismatch for #source#" );
		}
		fileMove( part, target );
	}

	private string function sha256( required string path ) {
		return lCase( hash( fileReadBinary( path ), "SHA-256" ) );
	}

	private function warn( required string message ) {
		log.warn( "Lucee APM: " & message );
		if ( structKeyExists( variables, "print" ) ) print.yellowLine( "Lucee APM: " & message ).toConsole();
	}

}
