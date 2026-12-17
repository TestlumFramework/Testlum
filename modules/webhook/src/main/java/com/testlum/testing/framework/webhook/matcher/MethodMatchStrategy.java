package com.testlum.testing.framework.webhook.matcher;

import com.testlum.testing.framework.inbound.server.dto.InboundRequest;

public class MethodMatchStrategy implements WebhookMatchStrategy {

    private final String method;

    public MethodMatchStrategy(final String method) {
        this.method = method;
    }

    @Override
    public boolean matches(final InboundRequest request) {
        return method.equalsIgnoreCase(request.getMethod());
    }
}
