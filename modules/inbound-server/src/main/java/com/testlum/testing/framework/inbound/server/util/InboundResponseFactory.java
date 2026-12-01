package com.testlum.testing.framework.inbound.server.util;

import com.testlum.testing.framework.inbound.server.dto.InboundResponse;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

public class InboundResponseFactory {

    public static InboundResponse json(final int status, final String jsonBody) {
        return new InboundResponse(
                status,
                Map.of("Content-Type", List.of("application/json; charset=utf-8")),
                jsonBody.getBytes(StandardCharsets.UTF_8));
    }

    public static InboundResponse of(final int status, final Map<String, List<String>> headers, final byte[] body) {
        return new InboundResponse(
                status,
                headers,
                body);
    }

    public static InboundResponse internalError(final String message) {
        return json(HttpStatus.INTERNAL_SERVER_ERROR.value(), "{\"error\":\"" + escape(message) + "\"}");
    }

    public static InboundResponse notFound(final String message) {
        return json(HttpStatus.NOT_FOUND.value(), "{\"error\":\"" + escape(message) + "\"}");
    }

    public static InboundResponse status(final int statusCode) {
        return new InboundResponse(statusCode, Map.of(), new byte[0]);
    }

    private static String escape(final String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

}
