package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.model.scenario.Mock;
import com.testlum.testing.model.scenario.MockBodyKey;
import com.testlum.testing.model.scenario.MockHeader;
import com.testlum.testing.model.scenario.MockQueryParam;
import com.testlum.testing.model.scenario.MockRequest;
import com.testlum.testing.model.scenario.MockResponse;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

final class MockModels {

    private MockModels() {
    }

    static Mock mock(final String alias, final MockRequest request, final MockResponse response) {
        Mock mock = new Mock();
        mock.setAlias(alias);
        mock.setRequest(request);
        mock.setResponse(response);
        return mock;
    }

    static MockRequest request(final String method, final String path, final Object... conditions) {
        MockRequest request = new MockRequest();
        request.setMethod(method);
        request.setPath(path);
        request.getHeaderOrQueryParamOrBodyKey().addAll(List.of(conditions));
        return request;
    }

    static MockResponse response(final Integer status, final String file, final MockHeader... headers) {
        MockResponse response = new MockResponse();
        response.setStatus(status);
        response.setFile(file);
        response.getHeader().addAll(List.of(headers));
        return response;
    }

    static MockResponse inlineResponse(final Integer status, final String body, final MockHeader... headers) {
        MockResponse response = response(status, null, headers);
        response.setBody(body);
        return response;
    }

    static MockHeader header(final String name, final String value) {
        MockHeader header = new MockHeader();
        header.setName(name);
        header.setValue(value);
        return header;
    }

    static MockQueryParam queryParam(final String name, final String value) {
        MockQueryParam param = new MockQueryParam();
        param.setName(name);
        param.setValue(value);
        return param;
    }

    static MockBodyKey bodyKey(final String key, final String value) {
        MockBodyKey bodyKey = new MockBodyKey();
        bodyKey.setKey(key);
        bodyKey.setValue(value);
        return bodyKey;
    }

    static InboundRequest inbound(final String method, final String path, final String body) {
        return inbound(method, path, Map.of(), Map.of(), body);
    }

    static InboundRequest inbound(final String method,
                                  final String path,
                                  final Map<String, List<String>> headers,
                                  final Map<String, List<String>> query,
                                  final String body) {
        return new InboundRequest(method, path, null, headers, query, body.getBytes(StandardCharsets.UTF_8));
    }
}
