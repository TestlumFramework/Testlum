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
import org.springframework.http.HttpHeaders;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.UnaryOperator;

public class HttpMockFactory {

    private static final String JSON_CONTENT_TYPE = "application/json; charset=utf-8";
    private static final String XML_CONTENT_TYPE = "application/xml; charset=utf-8";
    private static final String HTML_CONTENT_TYPE = "text/html; charset=utf-8";
    private static final String TEXT_CONTENT_TYPE = "text/plain; charset=utf-8";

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

    private static InboundResponse createResponse(final MockResponse response,
                                                  final UnaryOperator<String> fileReader) {
        Map<String, List<String>> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (MockHeader header : response.getHeader()) {
            headers.computeIfAbsent(header.getName(), name -> new ArrayList<>()).add(header.getValue());
        }
        String body = resolveBody(response, fileReader);
        if (StringUtils.isNotEmpty(body) && !headers.containsKey(HttpHeaders.CONTENT_TYPE)) {
            headers.put(HttpHeaders.CONTENT_TYPE, List.of(resolveContentType(response.getFile(), body)));
        }
        byte[] bytes = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
        return InboundResponseFactory.of(response.getStatus(), headers, bytes);
    }

    private static String resolveBody(final MockResponse response, final UnaryOperator<String> fileReader) {
        boolean hasFile = StringUtils.isNotBlank(response.getFile());
        if (response.getBody() == null) {
            return hasFile ? fileReader.apply(response.getFile()) : null;
        }
        if (hasFile) {
            throw new DefaultFrameworkException(ExceptionMessage.MOCK_BODY_AND_FILE, response.getFile());
        }
        return response.getBody().strip();
    }

    private static String resolveContentType(final String file, final String body) {
        if (StringUtils.isBlank(file)) {
            return detectContentType(body);
        }
        String name = file.toLowerCase(Locale.ROOT);
        if (name.endsWith(".json")) {
            return JSON_CONTENT_TYPE;
        }
        if (name.endsWith(".xml")) {
            return XML_CONTENT_TYPE;
        }
        return name.endsWith(".html") ? HTML_CONTENT_TYPE : TEXT_CONTENT_TYPE;
    }

    private static String detectContentType(final String body) {
        char first = body.charAt(0);
        if (first == '{' || first == '[') {
            return JSON_CONTENT_TYPE;
        }
        return first == '<' ? XML_CONTENT_TYPE : TEXT_CONTENT_TYPE;
    }
}
