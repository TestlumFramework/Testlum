package com.testlum.testing.framework.webhook;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.util.WebhookUrlUtil;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebhookEndpointTest {

    @Test
    void routePathIsNormalized() {
        assertEquals("/hooks/payment", endpoint("/hooks/payment/", WebhookMatcherType.NONE, null).getPath());
        assertEquals("/hooks/payment", endpoint("hooks/payment", WebhookMatcherType.NONE, null).getPath());
        assertEquals("/", endpoint("/", WebhookMatcherType.NONE, null).getPath());
        assertEquals("/", WebhookUrlUtil.normalizePath(""));
    }

    @Test
    void exactPathMatchesWithOrWithoutTrailingSlash() {
        WebhookEndpoint endpoint = endpoint("/hooks/payment", WebhookMatcherType.NONE, null);
        assertTrue(endpoint.matchesPath("/hooks/payment"));
        assertTrue(endpoint.matchesPath("/hooks/payment/"));
        assertFalse(endpoint.matchesPath("/hooks/payment/extra"));
        assertFalse(endpoint.matchesPath("/hooks"));
    }

    @Test
    void pathVariableMatchesExactlyOneSegment() {
        WebhookEndpoint endpoint = endpoint("/orders/{orderId}/paid", WebhookMatcherType.NONE, null);
        assertEquals("/orders/{}/paid", endpoint.getRoutingKey());
        assertEquals(Set.of("orderId"), endpoint.getPathVariables());
        assertTrue(endpoint.matchesPath("/orders/123/paid"));
        assertFalse(endpoint.matchesPath("/orders/1/2/paid"));
        assertFalse(endpoint.matchesPath("/orders//paid"));
        assertEquals(Map.of("orderId", "123"), endpoint.extractPathVariables("/orders/123/paid"));
        assertEquals(Map.of(), endpoint.extractPathVariables("/orders/123"));
    }

    @Test
    void pathVariableWithRegexMatchesOnlyThatRegex() {
        WebhookEndpoint endpoint = endpoint("/orders/{orderId:\\d{3}}", WebhookMatcherType.PATH_VAR,
                "orderId");
        assertEquals("/orders/{:\\d{3}}", endpoint.getRoutingKey());
        assertEquals(Set.of("orderId"), endpoint.getPathVariables());
        assertTrue(endpoint.matchesPath("/orders/123"));
        assertFalse(endpoint.matchesPath("/orders/1234"));
        assertFalse(endpoint.matchesPath("/orders/abc"));
    }

    @Test
    void singleStarMatchesOneSegmentOrPartOfIt() {
        WebhookEndpoint anySegment = endpoint("/hooks/*", WebhookMatcherType.NONE, null);
        assertTrue(anySegment.matchesPath("/hooks/refunds"));
        assertFalse(anySegment.matchesPath("/hooks/refunds/42"));
        assertFalse(anySegment.matchesPath("/hooks"));

        WebhookEndpoint json = endpoint("/hooks/*.json", WebhookMatcherType.NONE, null);
        assertTrue(json.matchesPath("/hooks/event.json"));
        assertFalse(json.matchesPath("/hooks/event.xml"));
    }

    @Test
    void doubleStarMatchesThePathAndEverythingUnderIt() {
        WebhookEndpoint hooks = endpoint("/hooks/**", WebhookMatcherType.NONE, null);
        assertTrue(hooks.matchesPath("/hooks"));
        assertTrue(hooks.matchesPath("/hooks/refunds"));
        assertTrue(hooks.matchesPath("/hooks/refunds/42/items/"));
        assertFalse(hooks.matchesPath("/hooksx"));
        assertFalse(hooks.matchesPath("/other/hooks"));

        WebhookEndpoint everything = endpoint("/**", WebhookMatcherType.NONE, null);
        assertTrue(everything.matchesPath("/"));
        assertTrue(everything.matchesPath("/any/path/at/all"));
    }

    @Test
    void catchAllVariableCapturesTheRestOfThePath() {
        WebhookEndpoint endpoint = endpoint("/hooks/{*rest}", WebhookMatcherType.PATH_VAR, "rest");
        assertEquals("/hooks/{*}", endpoint.getRoutingKey());
        assertEquals(Map.of("rest", "/refunds/42"), endpoint.extractPathVariables("/hooks/refunds/42"));
    }

    @Test
    void rootPathIsTheRootPathOnly() {
        WebhookEndpoint endpoint = endpoint("/", WebhookMatcherType.NONE, null);
        assertTrue(endpoint.matchesPath("/"));
        assertFalse(endpoint.matchesPath("/hooks/refunds"));
    }

    @Test
    void requestPathIsMatchedAsItIsWithoutDecodingAgain() {
        WebhookEndpoint endpoint = endpoint("/discounts/{code}", WebhookMatcherType.NONE, null);
        assertEquals(Map.of("code", "100%"), endpoint.extractPathVariables("/discounts/100%"));
    }

    @Test
    void invalidPathPatternIsRejected() {
        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class,
                () -> endpoint("/hooks/**/refunds", WebhookMatcherType.NONE, null));
        assertTrue(e.getMessage().contains("/hooks/**/refunds"), e.getMessage());
    }

    @Test
    void pathVarMatcherMustNameAVariableOfThePath() {
        assertThrows(DefaultFrameworkException.class,
                () -> endpoint("/orders/{orderId}", WebhookMatcherType.PATH_VAR, "id"));
        assertThrows(DefaultFrameworkException.class,
                () -> endpoint("/orders/**", WebhookMatcherType.PATH_VAR, "orderId"));
    }

    static WebhookEndpoint endpoint(final String path, final WebhookMatcherType type, final String key) {
        return new WebhookEndpoint(path, type, key);
    }
}
