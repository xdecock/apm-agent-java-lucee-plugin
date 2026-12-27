/**
 * Adds an APM agent to the JVM of a CommandBox server, when server.json asks for it:
 *
 *   "luceeapm": { "agent": "elastic" }      // or "otel"; absent or "none": the module does nothing
 *
 * The agent and the plugin/extension are downloaded once into <commandbox home>/lucee-apm, from the versions pinned in
 * versions.properties, and every jar is checked against its SHA-256 at every start. A jar that does not match is not used.
 */
component {

	function configure() {
		interceptors = [ { class: "#moduleMapping#.interceptors.ServerStart", name: "luceeApmServerStart" } ];
	}

}
