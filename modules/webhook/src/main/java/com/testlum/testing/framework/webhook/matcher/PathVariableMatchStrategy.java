package com.testlum.testing.framework.webhook.matcher;

import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.framework.webhook.WebhookEndpoint;

public class PathVariableMatchStrategy implements WebhookMatchStrategy {

    private final WebhookEndpoint endpoint;
    private final String variable;
    private final String value;

    public PathVariableMatchStrategy(final WebhookEndpoint endpoint, final String variable, final String value) {
        this.endpoint = endpoint;
        this.variable = variable;
        this.value = value;
    }

    @Override
    public boolean matches(final InboundRequest request) {
        return value.equals(endpoint.extractPathVariables(request.getPath()).get(variable));
    }
}
