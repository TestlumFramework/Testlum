package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.webhook.WebhookEndpoint;
import com.testlum.testing.framework.webhook.WebhookMatcherType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.testlum.testing.framework.webhook.mock.MockModels.inbound;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MockRequestMatcherTest {

    private static final String CARD = "{\"card\": {\"number\": \"4111\"}}";

    private final WebhookEndpoint byCard =
            new WebhookEndpoint(null, "/bank/**", WebhookMatcherType.BODY_KEY, "card.number");

    @Test
    void withoutConditionsMatchesAnyRequest() {
        MockRequestMatcher matcher = MockRequestMatcher.builder().build();

        assertTrue(matcher.matches(inbound("GET", "/anything", "")));
        assertEquals("any request", matcher.toString());
        assertEquals(0, matcher.specificity());
    }

    @Test
    void methodIsCaseInsensitive() {
        MockRequestMatcher matcher = MockRequestMatcher.builder().method("post").build();

        assertTrue(matcher.matches(inbound("POST", "/bank/payments", "")));
        assertFalse(matcher.matches(inbound("GET", "/bank/payments", "")));
        assertEquals("POST", matcher.toString());
    }

    @Test
    void matchValueIsLookedForByTheMatcherOfTheRoute() {
        MockRequestMatcher matcher = MockRequestMatcher.builder().matchValue(byCard, "4111").build();

        assertTrue(matcher.matches(inbound("POST", "/bank/payments", CARD)));
        assertFalse(matcher.matches(inbound("POST", "/bank/payments", "{\"card\": {\"number\": \"5555\"}}")));
        assertFalse(matcher.matches(inbound("POST", "/bank/payments", "card=4111")), "the body is not JSON");
        assertEquals("body key card.number = 4111", matcher.toString());
    }

    @Test
    void matchValueOfEveryRouteMatcher() {
        WebhookEndpoint byHeader = new WebhookEndpoint(null, "/bank/**", WebhookMatcherType.HEADER, "X-Tenant");
        WebhookEndpoint byQuery = new WebhookEndpoint(null, "/bank/**", WebhookMatcherType.QUERY_PARAM, "tenant");
        WebhookEndpoint byPath = new WebhookEndpoint(null, "/bank/{tenant}/**", WebhookMatcherType.PATH_VAR, "tenant");

        assertTrue(MockRequestMatcher.builder().matchValue(byHeader, "acme").build()
                .matches(inbound("GET", "/bank/a", Map.of("x-tenant", List.of("acme")), Map.of(), "")));
        assertTrue(MockRequestMatcher.builder().matchValue(byQuery, "acme").build()
                .matches(inbound("GET", "/bank/a", Map.of(), Map.of("tenant", List.of("acme")), "")));
        assertTrue(MockRequestMatcher.builder().matchValue(byPath, "acme").build()
                .matches(inbound("GET", "/bank/acme/accounts", "")));
        assertFalse(MockRequestMatcher.builder().matchValue(byPath, "acme").build()
                .matches(inbound("GET", "/bank/other/accounts", "")));
    }

    @Test
    void methodAndMatchValueMustBothHold() {
        MockRequestMatcher matcher = MockRequestMatcher.builder().method("POST").matchValue(byCard, "4111").build();

        assertTrue(matcher.matches(inbound("POST", "/bank/payments", CARD)));
        assertFalse(matcher.matches(inbound("PUT", "/bank/payments", CARD)));
        assertFalse(matcher.matches(inbound("POST", "/bank/payments", "{}")));
        assertEquals("POST, body key card.number = 4111", matcher.toString());
    }

    @Test
    void matchValueNarrowsMoreThanMethod() {
        int method = MockRequestMatcher.builder().method("POST").build().specificity();
        int matchValue = MockRequestMatcher.builder().matchValue(byCard, "4111").build().specificity();
        int both = MockRequestMatcher.builder().method("POST").matchValue(byCard, "4111").build().specificity();

        assertTrue(0 < method, "a method narrows an any-request mock");
        assertTrue(method < matchValue);
        assertTrue(matchValue < both);
    }
}
