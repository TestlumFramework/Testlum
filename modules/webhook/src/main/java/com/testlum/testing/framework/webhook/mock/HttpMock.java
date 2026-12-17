package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.framework.inbound.server.dto.InboundResponse;
import com.testlum.testing.framework.webhook.WebhookEndpoint;
import lombok.AccessLevel;
import lombok.Getter;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * A stub registered by a <mock> step: a request routed to its endpoint that matches its request matcher
 * gets its response at once.
 */
@Getter
public final class HttpMock {

    private final String alias;
    private final WebhookEndpoint endpoint;
    private final MockRequestMatcher requestMatcher;
    private final InboundResponse response;
    @Getter(AccessLevel.NONE)
    private final AtomicInteger hits = new AtomicInteger();

    public HttpMock(final String alias,
                    final WebhookEndpoint endpoint,
                    final MockRequestMatcher requestMatcher,
                    final InboundResponse response) {
        this.alias = alias;
        this.endpoint = endpoint;
        this.requestMatcher = requestMatcher;
        this.response = response;
    }

    /**
     * Whether a request routed to the target endpoint gets this mock's response.
     */
    public boolean matches(final WebhookEndpoint target, final InboundRequest request) {
        return endpoint.getRoutingKey().equals(target.getRoutingKey()) && requestMatcher.matches(request);
    }

    public InboundResponse answer() {
        hits.incrementAndGet();
        return response;
    }

    public int getHits() {
        return hits.get();
    }

    @Override
    public String toString() {
        return "'" + alias + "' [" + requestMatcher + "]";
    }
}
