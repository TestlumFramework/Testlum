package com.testlum.testing.framework.webhook;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.util.WebhookUrlUtil;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebhookEndpointTest {

    @Test
    void usesOnlyThePathOfTheIntegrationUrl() {
        assertEquals("/hooks/payment", WebhookUrlUtil.pathOf("https://my.ngrok.app/hooks/payment"));
        assertEquals("/hooks/payment", WebhookUrlUtil.pathOf("http://localhost:8080/hooks/payment/?a=1#x"));
        assertEquals("/", WebhookUrlUtil.pathOf("https://my.ngrok.app"));
        assertEquals("/orders/{orderId}", WebhookUrlUtil.pathOf("https://my.ngrok.app/orders/{orderId}"));
    }

    @Test
    void exactPathMatchesWithOrWithoutTrailingSlash() {
        WebhookEndpoint endpoint = endpoint("https://x.app/hooks/payment", WebhookMatcherType.NONE, null);
        assertTrue(endpoint.matchesPath("/hooks/payment"));
        assertTrue(endpoint.matchesPath("/hooks/payment/"));
        assertFalse(endpoint.matchesPath("/hooks/payment/extra"));
        assertFalse(endpoint.matchesPath("/hooks"));
    }

    @Test
    void pathVariableMatchesExactlyOneSegment() {
        WebhookEndpoint endpoint = endpoint("https://x.app/orders/{orderId}/paid", WebhookMatcherType.NONE, null);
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
        WebhookEndpoint endpoint = endpoint("https://x.app/orders/{orderId:\\d{3}}", WebhookMatcherType.PATH_VAR,
                "orderId");
        assertEquals("/orders/{:\\d{3}}", endpoint.getRoutingKey());
        assertEquals(Set.of("orderId"), endpoint.getPathVariables());
        assertTrue(endpoint.matchesPath("/orders/123"));
        assertFalse(endpoint.matchesPath("/orders/1234"));
        assertFalse(endpoint.matchesPath("/orders/abc"));
    }

    @Test
    void singleStarMatchesOneSegmentOrPartOfIt() {
        WebhookEndpoint anySegment = endpoint("https://x.app/hooks/*", WebhookMatcherType.NONE, null);
        assertTrue(anySegment.matchesPath("/hooks/refunds"));
        assertFalse(anySegment.matchesPath("/hooks/refunds/42"));
        assertFalse(anySegment.matchesPath("/hooks"));

        WebhookEndpoint json = endpoint("https://x.app/hooks/*.json", WebhookMatcherType.NONE, null);
        assertTrue(json.matchesPath("/hooks/event.json"));
        assertFalse(json.matchesPath("/hooks/event.xml"));
    }

    @Test
    void doubleStarMatchesThePathAndEverythingUnderIt() {
        WebhookEndpoint hooks = endpoint("https://x.app/hooks/**", WebhookMatcherType.NONE, null);
        assertTrue(hooks.matchesPath("/hooks"));
        assertTrue(hooks.matchesPath("/hooks/refunds"));
        assertTrue(hooks.matchesPath("/hooks/refunds/42/items/"));
        assertFalse(hooks.matchesPath("/hooksx"));
        assertFalse(hooks.matchesPath("/other/hooks"));

        WebhookEndpoint everything = endpoint("http://127.0.0.1:58743/**", WebhookMatcherType.NONE, null);
        assertTrue(everything.matchesPath("/"));
        assertTrue(everything.matchesPath("/any/path/at/all"));
    }

    @Test
    void catchAllVariableCapturesTheRestOfThePath() {
        WebhookEndpoint endpoint = endpoint("https://x.app/hooks/{*rest}", WebhookMatcherType.PATH_VAR, "rest");
        assertEquals("/hooks/{*}", endpoint.getRoutingKey());
        assertEquals(Map.of("rest", "/refunds/42"), endpoint.extractPathVariables("/hooks/refunds/42"));
    }

    @Test
    void hostOnlyUrlIsTheRootPathOnly() {
        WebhookEndpoint endpoint = endpoint("http://127.0.0.1:58743", WebhookMatcherType.NONE, null);
        assertTrue(endpoint.matchesPath("/"));
        assertFalse(endpoint.matchesPath("/hooks/refunds"));
    }

    @Test
    void requestPathIsMatchedAsItIsWithoutDecodingAgain() {
        WebhookEndpoint endpoint = endpoint("https://x.app/discounts/{code}", WebhookMatcherType.NONE, null);
        assertEquals(Map.of("code", "100%"), endpoint.extractPathVariables("/discounts/100%"));
    }

    @Test
    void invalidPathPatternIsRejected() {
        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class,
                () -> endpoint("https://x.app/hooks/**/refunds", WebhookMatcherType.NONE, null));
        assertTrue(e.getMessage().contains("/hooks/**/refunds"), e.getMessage());
    }

    @Test
    void pathVarMatcherMustNameAVariableOfTheUrl() {
        assertThrows(DefaultFrameworkException.class,
                () -> endpoint("https://x.app/orders/{orderId}", WebhookMatcherType.PATH_VAR, "id"));
        assertThrows(DefaultFrameworkException.class,
                () -> endpoint("https://x.app/orders/**", WebhookMatcherType.PATH_VAR, "orderId"));
    }

    static WebhookEndpoint endpoint(final String url, final WebhookMatcherType type, final String key) {
        return new WebhookEndpoint(url, 200, Duration.ofSeconds(5), type, key);
    }
}
