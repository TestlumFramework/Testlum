package com.testlum.testing.framework.inbound.server.dto;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Representation of an inbound HTTP request.
 */
public class InboundRequest {

    private final String method;
    private final String path;
    private final String rawQuery;
    private final Map<String, List<String>> headers;
    private final Map<String, List<String>> queryParams;
    private final byte[] body;

    public InboundRequest(final String method,
                          final String path,
                          final String rawQuery,
                          final Map<String, List<String>> headers,
                          final Map<String, List<String>> queryParams,
                          final byte[] body) {
        this.method = method;
        this.path = path;
        this.rawQuery = rawQuery;
        TreeMap<String, List<String>> caseInsensitiveHeaders = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (headers != null) {
            caseInsensitiveHeaders.putAll(headers);
        }
        this.headers = Collections.unmodifiableSortedMap(caseInsensitiveHeaders);
        this.queryParams = queryParams == null ? Map.of() : Map.copyOf(queryParams);
        this.body = body == null ? new byte[0] : body.clone();
    }

    public String getMethod() {
        return method;
    }

    public String getPath() {
        return path;
    }

    public Optional<String> getRawQuery() {
        return Optional.ofNullable(rawQuery);
    }

    public Map<String, List<String>> getHeaders() {
        return headers;
    }

    public Map<String, List<String>> getQueryParams() {
        return queryParams;
    }

    public byte[] getBody() {
        return body.clone();
    }

    @Override
    public String toString() {
        return method + " " + path + (rawQuery == null ? "" : "?" + rawQuery)
                + " (" + body.length + " bytes)";
    }
}
