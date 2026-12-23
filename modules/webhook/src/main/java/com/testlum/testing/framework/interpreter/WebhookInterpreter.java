package com.testlum.testing.framework.interpreter;

import com.testlum.log.LogFormat;
import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.framework.inbound.server.server.InboundServer;
import com.testlum.testing.framework.interpreter.lib.AbstractInterpreter;
import com.testlum.testing.framework.interpreter.lib.InterpreterDependencies;
import com.testlum.testing.framework.interpreter.lib.InterpreterForClass;
import com.testlum.testing.framework.interpreter.lib.http.HttpValidator;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.webhook.BufferedWebhook;
import com.testlum.testing.framework.webhook.HttpRouteRegistry;
import com.testlum.testing.framework.webhook.WebhookBuffer;
import com.testlum.testing.framework.webhook.WebhookEndpoint;
import com.testlum.testing.framework.webhook.WebhookMatcherType;
import com.testlum.testing.framework.webhook.WebhookMatchers;
import com.testlum.testing.model.scenario.Webhook;
import com.testlum.testing.model.scenario.WebhookHeader;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Waits for a request of an http route of routes.xml, replies to its sender
 * with the step's status (200 by default) and validates the received body and headers.
 */
@Slf4j
@InterpreterForClass(Webhook.class)
public class WebhookInterpreter extends AbstractInterpreter<Webhook> {

    private static final int DEFAULT_REPLY_STATUS = 200;
    private static final String ENDPOINT = "Endpoint";
    private static final String MATCH_VALUE = "Match value";
    private static final String TIMEOUT = "Timeout";
    private static final String REPLY_STATUS = "Reply status";
    private static final String RECEIVED_REQUEST = "Received request";
    private static final String RECEIVED_HEADERS = "Received headers";

    private final HttpRouteRegistry routes;
    private final WebhookBuffer buffer;
    private final InboundServer inboundServer;

    public WebhookInterpreter(final InterpreterDependencies dependencies) {
        super(dependencies);
        this.routes = dependencies.getContext().getBean(HttpRouteRegistry.class);
        this.buffer = dependencies.getContext().getBean(WebhookBuffer.class);
        this.inboundServer = dependencies.getContext().getBean(InboundServer.class);
    }

    @Override
    protected void acceptImpl(final Webhook o, final CommandResult result) {
        checkInboundServerIsRunning();
        Webhook webhook = injectCommand(o);
        WebhookStep step = resolveStep(webhook);
        reportStep(step, result);

        BufferedWebhook received = awaitWebhook(step);
        reportReply(received, step, result);

        InboundRequest request = received.getRequest();
        Map<String, String> actualHeaders = firstValues(request.getHeaders());
        String actualBody = new String(request.getBody(), StandardCharsets.UTF_8);
        reportReceivedRequest(request, actualHeaders, result);
        setContextBody(getContextBodyKey(webhook.getExpected()), actualBody);
        validate(webhook, actualHeaders, actualBody, result);
    }

    private void checkInboundServerIsRunning() {
        if (!inboundServer.isRunning()) {
            throw new DefaultFrameworkException(ExceptionMessage.HTTP_SERVER_DISABLED, "webhook");
        }
    }

    private WebhookStep resolveStep(final Webhook webhook) {
        String alias = webhook.getAlias();
        WebhookEndpoint endpoint = routes.require(alias, dependencies.getEnvironment());
        return new WebhookStep(alias, endpoint, webhook.getMatchValue(),
                Duration.ofSeconds(webhook.getTimeout()),
                Objects.requireNonNullElse(webhook.getStatus(), DEFAULT_REPLY_STATUS));
    }

    private BufferedWebhook awaitWebhook(final WebhookStep step) {
        return buffer.claim(step.endpoint(),
                        WebhookMatchers.forStep(step.alias(), step.endpoint(), step.matchValue()),
                        step.timeout())
                .orElseThrow(() -> noWebhookReceived(step));
    }

    private void reportStep(final WebhookStep step, final CommandResult result) {
        report(ALIAS, step.alias(), result);
        log.info(ENDPOINT_LOG, step.endpoint());
        result.put(ENDPOINT, step.endpoint().toString());
        if (step.hasMatchValue()) {
            report(MATCH_VALUE, step.matchValue(), result);
        }
        report(TIMEOUT, step.timeoutText(), result);
        result.put(REPLY_STATUS, step.replyStatus());
    }

    /**
     * A webhook that a <mock> answered on arrival keeps the mock's response; the step's status is not sent.
     */
    private void reportReply(final BufferedWebhook received, final WebhookStep step, final CommandResult result) {
        boolean answeredByMock = received.isReplied();
        int replied = received.reply(step.replyStatus());
        if (answeredByMock) {
            report(REPLY_STATUS, replied + " (answered by <mock>)", result);
        } else {
            report(REPLY_STATUS, replied, result);
        }
    }

    private void reportReceivedRequest(final InboundRequest request,
                                       final Map<String, String> actualHeaders,
                                       final CommandResult result) {
        String received = request.getMethod() + " " + request.getPath()
                + request.getRawQuery().map(query -> "?" + query).orElse("");
        report(RECEIVED_REQUEST, received, result);
        result.put(RECEIVED_HEADERS, actualHeaders.entrySet().stream()
                .map(e -> String.format(HEADER_TEMPLATE, e.getKey(), e.getValue()))
                .toList());
    }

    private static void report(final String name, final Object value, final CommandResult result) {
        log.info(LogFormat.table(name), value);
        result.put(name, value);
    }

    private void validate(final Webhook webhook,
                          final Map<String, String> actualHeaders,
                          final String actualBody,
                          final CommandResult result) {
        HttpValidator validator = new HttpValidator(this, stringPrettifier);
        validateHeaders(webhook, actualHeaders, validator);
        validateBody(webhook, actualBody, validator, result);
        validator.rethrowOnErrors();
    }

    private void validateHeaders(final Webhook webhook,
                                 final Map<String, String> actualHeaders,
                                 final HttpValidator validator) {
        if (Objects.isNull(webhook.getHeaders()) || webhook.getHeaders().getHeader().isEmpty()) {
            return;
        }
        Map<String, String> expectedHeaders = new LinkedHashMap<>();
        for (WebhookHeader header : webhook.getHeaders().getHeader()) {
            expectedHeaders.put(header.getName(), header.getValue());
        }
        validator.validateHeaders(expectedHeaders, actualHeaders);
    }

    private void validateBody(final Webhook webhook,
                              final String actualBody,
                              final HttpValidator validator,
                              final CommandResult result) {
        String expectedBody = getContentIfFile(webhook.getExpected());
        if (StringUtils.isNotBlank(expectedBody)) {
            result.setActual(stringPrettifier.asJsonResult(actualBody));
            result.setExpected(stringPrettifier.asJsonResult(expectedBody));
            validator.validateBody(expectedBody, actualBody);
        }
    }

    private DefaultFrameworkException noWebhookReceived(final WebhookStep step) {
        if (step.endpoint().getMatcherType() == WebhookMatcherType.NONE) {
            return new DefaultFrameworkException(ExceptionMessage.WEBHOOK_NOT_RECEIVED,
                    step.alias(), step.endpoint(), step.timeout().getSeconds());
        }
        return noWebhookReceivedByMatchValue(step);
    }

    private DefaultFrameworkException noWebhookReceivedByMatchValue(final WebhookStep step) {
        WebhookEndpoint endpoint = step.endpoint();
        long timeout = step.timeout().getSeconds();
        String matcher = WebhookMatchers.describe(endpoint.getMatcherType());
        int unmatched = buffer.size(endpoint);
        if (unmatched == 0) {
            return new DefaultFrameworkException(ExceptionMessage.WEBHOOK_NOT_RECEIVED_BY_MATCH_VALUE,
                    step.alias(), endpoint, timeout, matcher, endpoint.getMatcherKey(), step.matchValue());
        }
        return new DefaultFrameworkException(ExceptionMessage.WEBHOOK_NOT_RECEIVED_OTHERS_UNMATCHED,
                step.alias(), endpoint, timeout, matcher, endpoint.getMatcherKey(), step.matchValue(), unmatched);
    }

    private Map<String, String> firstValues(final Map<String, List<String>> headers) {
        Map<String, String> flat = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        headers.forEach((name, values) -> {
            if (Objects.nonNull(values) && !values.isEmpty()) {
                flat.put(name, values.get(0));
            }
        });
        return flat;
    }

    private record WebhookStep(String alias, WebhookEndpoint endpoint, String matchValue,
                               Duration timeout, int replyStatus) {

        boolean hasMatchValue() {
            return StringUtils.isNotBlank(matchValue);
        }

        String timeoutText() {
            return timeout.getSeconds() + "s";
        }

    }
}
