package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.inbound.server.dto.InboundResponse;
import com.testlum.testing.framework.inbound.server.util.InboundResponseFactory;
import com.testlum.testing.framework.util.WebhookUrlUtil;
import com.testlum.testing.framework.webhook.HttpRouteRegistry;
import com.testlum.testing.framework.webhook.WebhookEndpoint;
import com.testlum.testing.model.scenario.Mock;
import com.testlum.testing.model.scenario.MockBodyKey;
import com.testlum.testing.model.scenario.MockHeader;
import com.testlum.testing.model.scenario.MockQueryParam;
import com.testlum.testing.model.scenario.MockRequest;
import com.testlum.testing.model.scenario.MockResponse;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PatternParseException;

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

    private final HttpRouteRegistry routes;

    public HttpMockFactory(final HttpRouteRegistry routes) {
        this.routes = routes;
    }

    public HttpMock create(final Mock mock, final WebhookEndpoint endpoint, final String fileContent) {
        MockRequestMatcher requestMatcher = requestMatcher(mock.getAlias(), endpoint, mock.getRequest());
        return new HttpMock(mock.getAlias(), endpoint, requestMatcher, response(mock.getResponse(), fileContent));
    }

    private MockRequestMatcher requestMatcher(final String alias,
                                              final WebhookEndpoint endpoint,
                                              final MockRequest request) {
        MockRequestMatcher.Builder matcher = MockRequestMatcher.builder();
        if (request == null) {
            return matcher.build();
        }
        if (StringUtils.isNotBlank(request.getMethod())) {
            matcher.method(request.getMethod());
        }
        if (StringUtils.isNotBlank(request.getPath())) {
            matcher.path(pathPattern(alias, endpoint, request.getMethod(), request.getPath()));
        }
        request.getHeaderOrQueryParamOrBodyKey().forEach(condition -> addCondition(matcher, condition));
        return matcher.build();
    }

    private PathPattern pathPattern(final String alias,
                                    final WebhookEndpoint endpoint,
                                    final String method,
                                    final String path) {
        String normalized = WebhookUrlUtil.normalizePath(path);
        PathPattern pattern = parse(normalized);
        if (!pattern.hasPatternSyntax()) {
            checkRoutedTo(alias, endpoint, method, normalized);
        }
        return pattern;
    }

    private static PathPattern parse(final String path) {
        try {
            return WebhookUrlUtil.parsePathPattern(path);
        } catch (PatternParseException e) {
            throw new DefaultFrameworkException(String.format(
                    "Mock path '%s' is not a valid path pattern: %s", path, e.getMessage()), e);
        }
    }

    /**
     * Checks that requests with the mock's method (the route's method if the mock has none) and path go to the route.
     */
    private void checkRoutedTo(final String alias,
                               final WebhookEndpoint endpoint,
                               final String method,
                               final String path) {
        String requestMethod = StringUtils.isNotBlank(method) ? method : endpoint.getMethod();
        boolean routed = routes.findByRequest(requestMethod, path)
                .map(route -> route.getRoutingKey().equals(endpoint.getRoutingKey()))
                .orElse(false);
        if (!routed) {
            String requests = StringUtils.isBlank(requestMethod) ? "requests" : requestMethod + " requests";
            throw new DefaultFrameworkException(String.format(
                    "Mock path '%s' would never get a request: %s to it don't go to route '%s' (%s)",
                    path, requests, alias, endpoint));
        }
    }

    private static void addCondition(final MockRequestMatcher.Builder matcher, final Object condition) {
        if (condition instanceof MockHeader header) {
            matcher.header(header.getName(), header.getValue());
        } else if (condition instanceof MockQueryParam param) {
            matcher.queryParam(param.getName(), param.getValue());
        } else if (condition instanceof MockBodyKey bodyKey) {
            matcher.bodyKey(bodyKey.getKey(), bodyKey.getValue());
        } else {
            throw new DefaultFrameworkException("Unsupported mock request condition: " + condition);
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
