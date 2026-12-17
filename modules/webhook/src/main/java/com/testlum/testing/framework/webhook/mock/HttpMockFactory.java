package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.inbound.server.dto.InboundResponse;
import com.testlum.testing.framework.inbound.server.util.InboundResponseFactory;
import com.testlum.testing.framework.webhook.WebhookEndpoint;
import com.testlum.testing.framework.webhook.WebhookMatcherType;
import com.testlum.testing.model.scenario.Mock;
import com.testlum.testing.model.scenario.MockHeader;
import com.testlum.testing.model.scenario.MockResponse;
import org.apache.commons.lang3.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

public class HttpMockFactory {

    private static final String CONTENT_TYPE = "Content-Type";
    private static final String JSON = "application/json; charset=utf-8";
    private static final String XML = "application/xml; charset=utf-8";
    private static final String HTML = "text/html; charset=utf-8";
    private static final String TEXT = "text/plain; charset=utf-8";

    public HttpMock create(final Mock mock, final WebhookEndpoint endpoint, final String fileContent) {
        MockRequestMatcher requestMatcher = requestMatcher(mock, endpoint);
        return new HttpMock(mock.getAlias(), endpoint, requestMatcher, response(mock.getResponse(), fileContent));
    }

    private static MockRequestMatcher requestMatcher(final Mock mock, final WebhookEndpoint endpoint) {
        MockRequestMatcher.Builder matcher = MockRequestMatcher.builder();
        if (StringUtils.isNotBlank(mock.getMethod())) {
            addMethod(matcher, mock, endpoint);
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

    private static void addMethod(final MockRequestMatcher.Builder matcher,
                                  final Mock mock,
                                  final WebhookEndpoint endpoint) {
        if (endpoint.matchesAnyMethod()) {
            matcher.method(mock.getMethod());
        } else if (!endpoint.getMethod().equalsIgnoreCase(mock.getMethod())) {
            throw new DefaultFrameworkException(ExceptionMessage.MOCK_METHOD_NOT_ROUTED,
                    mock.getMethod(), mock.getAlias(), endpoint.getMethod());
        }
    }

    private static InboundResponse response(final MockResponse response, final String fileContent) {
        Map<String, List<String>> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (MockHeader header : response.getHeader()) {
            headers.computeIfAbsent(header.getName(), name -> new ArrayList<>()).add(header.getValue());
        }
        String body = body(response, fileContent);
        if (StringUtils.isNotEmpty(body) && !headers.containsKey(CONTENT_TYPE)) {
            headers.put(CONTENT_TYPE, List.of(contentTypeOf(response.getFile(), body)));
        }
        byte[] bytes = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
        return InboundResponseFactory.of(response.getStatus(), headers, bytes);
    }

    private static String body(final MockResponse response, final String fileContent) {
        if (response.getBody() == null) {
            return fileContent;
        }
        if (StringUtils.isNotBlank(response.getFile())) {
            throw new DefaultFrameworkException(
                    "Mock response has both file '%s' and an inline <body>, use one of them", response.getFile());
        }
        return response.getBody().strip();
    }

    private static String contentTypeOf(final String file, final String body) {
        if (StringUtils.isBlank(file)) {
            return contentTypeOfInline(body);
        }
        String name = file.toLowerCase(Locale.ROOT);
        if (name.endsWith(".json")) {
            return JSON;
        }
        if (name.endsWith(".xml")) {
            return XML;
        }
        return name.endsWith(".html") ? HTML : TEXT;
    }

    private static String contentTypeOfInline(final String body) {
        char first = body.charAt(0);
        if (first == '{' || first == '[') {
            return JSON;
        }
        return first == '<' ? XML : TEXT;
    }
}
