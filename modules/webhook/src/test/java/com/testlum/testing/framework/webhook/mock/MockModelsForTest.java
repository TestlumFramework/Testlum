package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.model.scenario.Mock;
import com.testlum.testing.model.scenario.MockHeader;
import com.testlum.testing.model.scenario.MockResponse;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

final class MockModelsForTest {

    private MockModelsForTest() {
    }

    static Mock mock(final String alias, final MockResponse response) {
        return mock(alias, null, null, response);
    }

    static Mock mock(final String alias, final String method, final String matchValue, final MockResponse response) {
        Mock mock = new Mock();
        mock.setAlias(alias);
        mock.setMethod(method);
        mock.setMatchValue(matchValue);
        mock.setResponse(response);
        return mock;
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
