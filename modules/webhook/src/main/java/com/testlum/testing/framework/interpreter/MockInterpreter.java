package com.testlum.testing.framework.interpreter;

import com.testlum.log.LogFormat;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.inbound.server.dto.InboundResponse;
import com.testlum.testing.framework.inbound.server.server.InboundServer;
import com.testlum.testing.framework.interpreter.lib.AbstractInterpreter;
import com.testlum.testing.framework.interpreter.lib.InterpreterDependencies;
import com.testlum.testing.framework.interpreter.lib.InterpreterForClass;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.webhook.WebhookEndpoint;
import com.testlum.testing.framework.webhook.WebhookIntegrationRegistry;
import com.testlum.testing.framework.webhook.mock.HttpMock;
import com.testlum.testing.framework.webhook.mock.HttpMockFactory;
import com.testlum.testing.framework.webhook.mock.HttpMockRegistry;
import com.testlum.testing.model.scenario.Mock;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.nio.charset.StandardCharsets;

@Slf4j
@InterpreterForClass(Mock.class)
public class MockInterpreter extends AbstractInterpreter<Mock> {

    private static final String ENDPOINT = "Endpoint";
    private static final String REQUEST = "Request";
    private static final String RESPONSE_STATUS = "Response status";
    private static final String RESPONSE_FILE = "Response file";
    private static final String RESPONSE_BODY = "Response body";
    private static final String RESPONSE_HEADERS = "Response headers";

    private final WebhookIntegrationRegistry integrations;
    private final HttpMockRegistry mocks;
    private final InboundServer inboundServer;
    private final HttpMockFactory mockFactory;

    public MockInterpreter(final InterpreterDependencies dependencies) {
        super(dependencies);
        this.integrations = dependencies.getContext().getBean(WebhookIntegrationRegistry.class);
        this.mocks = dependencies.getContext().getBean(HttpMockRegistry.class);
        this.inboundServer = dependencies.getContext().getBean(InboundServer.class);
        this.mockFactory = new HttpMockFactory(integrations);
    }

    @Override
    protected void acceptImpl(final Mock o, final CommandResult result) {
        checkInboundServerIsRunning();
        Mock mock = injectCommand(o);
        WebhookEndpoint endpoint = integrations.require(mock.getAlias(), dependencies.getEnvironment());
        HttpMock httpMock = mockFactory.create(mock, endpoint, readResponseFile(mock.getResponse().getFile()));
        mocks.register(dependencies.getScenarioContext(), httpMock);
        reportMock(httpMock, mock.getResponse().getFile(), result);
    }

    private void checkInboundServerIsRunning() {
        if (!inboundServer.isRunning()) {
            throw new DefaultFrameworkException("<mock> needs the HTTP server that serves <httpServerRoutes>: "
                    + "add <httpServer enabled=\"true\"/> to global-config.xml");
        }
    }

    private String readResponseFile(final String file) {
        if (StringUtils.isBlank(file)) {
            return null;
        }
        return inject(fileSearcher.searchFileToString(file, dependencies.getFile()));
    }

    private void reportMock(final HttpMock mock, final String file, final CommandResult result) {
        report(ALIAS, mock.getAlias(), result);
        report(ENDPOINT, mock.getEndpoint().getPath(), result);
        report(REQUEST, mock.getRequestMatcher().toString(), result);
        report(RESPONSE_STATUS, mock.getResponse().getStatus(), result);
        reportResponseHeaders(mock.getResponse(), result);
        byte[] body = mock.getResponse().getBody();
        if (StringUtils.isNotBlank(file)) {
            report(RESPONSE_FILE, file, result);
        } else if (body.length > 0) {
            report(RESPONSE_BODY, new String(body, StandardCharsets.UTF_8), result);
        }
    }

    private void reportResponseHeaders(final InboundResponse response, final CommandResult result) {
        if (response.getHeaders().isEmpty()) {
            return;
        }
        result.put(RESPONSE_HEADERS, response.getHeaders().entrySet().stream()
                .map(header -> String.format(HEADER_TEMPLATE, header.getKey(), String.join(", ", header.getValue())))
                .toList());
    }

    private static void report(final String name, final Object value, final CommandResult result) {
        log.info(LogFormat.table(name), value);
        result.put(name, value);
    }
}
