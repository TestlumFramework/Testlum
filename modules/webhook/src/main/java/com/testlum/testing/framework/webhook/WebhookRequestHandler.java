package com.testlum.testing.framework.webhook;

import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.framework.inbound.server.dto.InboundResponse;
import com.testlum.testing.framework.inbound.server.handler.InboundRequestHandler;
import com.testlum.testing.framework.inbound.server.util.InboundResponseFactory;
import com.testlum.testing.framework.webhook.mock.HttpMockRegistry;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;

/**
 * Handles requests to the inbound server. A request that an http route of routes.xml receives is buffered.
 * <p>
 * A request that a <mock> matches gets the mock's response at once; any other request waits for
 * a <webhook> step to answer it.
 */
@Slf4j
public class WebhookRequestHandler implements InboundRequestHandler {

    private final HttpRouteRegistry registry;
    private final WebhookBuffer buffer;
    private final HttpMockRegistry mocks;

    public WebhookRequestHandler(final HttpRouteRegistry registry,
                                 final WebhookBuffer buffer,
                                 final HttpMockRegistry mocks) {
        this.registry = registry;
        this.buffer = buffer;
        this.mocks = mocks;
    }

    @Override
    public InboundResponse handle(final InboundRequest request) {
        Optional<WebhookEndpoint> endpoint = registry.findByRequest(request.getMethod(), request.getPath());
        if (endpoint.isEmpty()) {
            log.warn("Inbound request {} doesn't match any http route", request);
            return handlerNotFound(request);
        }
        log.info("Request received on route {}: {}", endpoint.get(), request);
        BufferedWebhook webhook = new BufferedWebhook(request, endpoint.get());
        answerByMock(webhook);
        buffer.add(webhook);
        InboundResponse response = webhook.awaitReply();
        log.info("Request {} answered with status {}", request, response.getStatus());
        return response;
    }

    private void answerByMock(final BufferedWebhook webhook) {
        mocks.findMatching(webhook.getEndpoint(), webhook.getRequest()).ifPresent(mock -> {
            log.info("Mock {} answers {}", mock, webhook.getRequest());
            webhook.reply(mock.answer());
        });
    }

    private InboundResponse handlerNotFound(final InboundRequest request) {
        return InboundResponseFactory.notFound(
                String.format("No http route for %s %s", request.getMethod(), request.getPath()));
    }
}
