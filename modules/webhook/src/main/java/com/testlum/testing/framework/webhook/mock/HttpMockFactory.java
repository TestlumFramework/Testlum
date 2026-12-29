package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.inbound.server.dto.InboundResponse;
import com.testlum.testing.framework.inbound.server.util.InboundResponseFactory;
import com.testlum.testing.framework.mock.MockedResponse;
import com.testlum.testing.framework.webhook.WebhookEndpoint;
import com.testlum.testing.framework.webhook.WebhookMatcherType;
import com.testlum.testing.model.scenario.Mock;
import com.testlum.testing.model.scenario.MockResponse;
import org.apache.commons.lang3.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.function.UnaryOperator;

public class HttpMockFactory {

    public HttpMock create(final Mock mock, final WebhookEndpoint endpoint, final UnaryOperator<String> fileReader) {
        HttpMockMatcher matcher = createMatcher(mock, endpoint);
        return new HttpMock(mock.getAlias(), endpoint, matcher, createResponse(mock.getResponse(), fileReader));
    }

    private static HttpMockMatcher createMatcher(final Mock mock, final WebhookEndpoint endpoint) {
        HttpMockMatcher.Builder matcher = HttpMockMatcher.builder();
        if (StringUtils.isNotBlank(mock.getMethod())) {
            addMethodCondition(matcher, mock, endpoint);
        }
        if (StringUtils.isNotBlank(mock.getMatchValue())) {
            if (endpoint.getMatcherType() == WebhookMatcherType.NONE) {
                throw new DefaultFrameworkException(ExceptionMessage.MOCK_MATCH_VALUE_WITHOUT_MATCHER,
                        mock.getAlias(), mock.getMatchValue());
            }
            matcher.matchValue(endpoint, mock.getMatchValue());
        }
        return matcher.build();
    }

    private static void addMethodCondition(final HttpMockMatcher.Builder matcher,
                                           final Mock mock,
                                           final WebhookEndpoint endpoint) {
        if (endpoint.matchesAnyMethod()) {
            matcher.method(mock.getMethod());
        } else if (!endpoint.getMethod().equalsIgnoreCase(mock.getMethod())) {
            throw new DefaultFrameworkException(ExceptionMessage.MOCK_METHOD_NOT_ROUTED,
                    mock.getMethod(), mock.getAlias(), endpoint.getMethod());
        }
    }

    private static InboundResponse createResponse(final MockResponse mockResponse,
                                                  final UnaryOperator<String> fileReader) {
        MockedResponse response = MockedResponse.of(mockResponse, fileReader);
        byte[] bytes = response.body() == null ? new byte[0] : response.body().getBytes(StandardCharsets.UTF_8);
        return InboundResponseFactory.of(response.status(), response.headers(), bytes);
    }
}
