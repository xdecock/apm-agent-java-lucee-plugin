package org.lucee.apm;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.matching.UrlPattern;
import com.github.tomakehurst.wiremock.matching.RequestPatternBuilder;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder.responseDefinition;

/**
 * The HTTP server the {@code cfhttp} page calls: answers 200 to everything, and tells what it received.
 */
class EchoServer extends GenericContainer<EchoServer> {

    private WireMock wireMock;

    EchoServer() {
        super("wiremock/wiremock:3.13.2");
        addExposedPorts(8080);
        waitStrategy = Wait.forHealthcheck();
    }

    @Override
    protected void containerIsStarted(com.github.dockerjava.api.command.InspectContainerResponse containerInfo) {
        super.containerIsStarted(containerInfo);
        wireMock = WireMock.create().host(getHost()).port(getMappedPort(8080)).build();
        wireMock.register(any(UrlPattern.ANY).willReturn(responseDefinition().withStatus(200)));
    }

    void reset() {
        wireMock.resetRequests();
    }

    List<LoggedRequest> requestsTo(String path) {
        return wireMock.find(RequestPatternBuilder.newRequestPattern().withUrl(path));
    }
}
