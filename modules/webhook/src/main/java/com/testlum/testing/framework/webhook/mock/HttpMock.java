package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.framework.inbound.server.dto.InboundResponse;
import com.testlum.testing.framework.webhook.WebhookEndpoint;
import lombok.AccessLevel;
import lombok.Getter;

import java.util.concurrent.atomic.AtomicInteger;

@Getter
public final class HttpMock {

    private final String alias;
    private final WebhookEndpoint endpoint;
    private final HttpMockMatcher matcher;
    private final InboundResponse response;
    @Getter(AccessLevel.NONE)
    private final AtomicInteger hits = new AtomicInteger();

    public HttpMock(final String alias,
                    final WebhookEndpoint endpoint,
                    final HttpMockMatcher matcher,
                    final InboundResponse response) {
        this.alias = alias;
        this.endpoint = endpoint;
        this.matcher = matcher;
        this.response = response;
    }

    public boolean matches(final WebhookEndpoint target, final InboundRequest request) {
        return endpoint.getRoutingKey().equals(target.getRoutingKey()) && matcher.matches(request);
    }

    public InboundResponse respond() {
        hits.incrementAndGet();
        return response;
    }

    public int getHits() {
        return hits.get();
    }

    @Override
    public String toString() {
        return "'" + alias + "' [" + matcher + "]";
    }
}
