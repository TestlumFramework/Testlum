package com.testlum.testing.framework.webhook;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import org.junit.jupiter.api.Test;

import static com.testlum.testing.framework.webhook.WebhookEndpointTest.endpoint;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HttpRouteRegistryTest {

    @Test
    void samePathInSeveralEnvironmentsIsOneRoute() {
        HttpRouteRegistry registry = new HttpRouteRegistry();
        registry.register("dev", "PAYMENT", endpoint("/hooks/pay", WebhookMatcherType.NONE, null));
        registry.register("stage", "PAYMENT", endpoint("/hooks/pay", WebhookMatcherType.NONE, null));

        assertEquals(1, registry.getEndpoints().size());
        assertSame(registry.find("PAYMENT", "dev").orElseThrow(), registry.find("PAYMENT", "stage").orElseThrow());
        assertTrue(registry.find("PAYMENT", "prod").isEmpty());
    }

    @Test
    void requireFailsForAliasNotConfiguredInTheEnvironment() {
        HttpRouteRegistry registry = new HttpRouteRegistry();
        WebhookEndpoint pay = endpoint("/hooks/pay", WebhookMatcherType.NONE, null);
        registry.register("dev", "PAYMENT", pay);

        assertSame(pay, registry.require("PAYMENT", "dev"));
        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class,
                () -> registry.require("PAYMENT", "prod"));
        assertTrue(e.getMessage().contains("'PAYMENT'") && e.getMessage().contains("'prod'"), e.getMessage());
    }

    @Test
    void samePathWithDifferentSettingsIsRejected() {
        HttpRouteRegistry registry = new HttpRouteRegistry();
        registry.register("dev", "A", endpoint("/hooks/pay", WebhookMatcherType.NONE, null));
        WebhookEndpoint otherMatcher = endpoint("/hooks/pay", WebhookMatcherType.HEADER, "X-Id");

        assertThrows(DefaultFrameworkException.class, () -> registry.register("dev", "B", otherMatcher));
    }

    @Test
    void samePathWithDifferentMethodsIsTwoRoutes() {
        HttpRouteRegistry registry = new HttpRouteRegistry();
        WebhookEndpoint getPayment = route("GET", "/payments/{id}");
        WebhookEndpoint updatePayment = new WebhookEndpoint("PUT", "/payments/{id}", WebhookMatcherType.HEADER, "X-Id");
        registry.register("dev", "GET_PAYMENT", getPayment);
        registry.register("dev", "UPDATE_PAYMENT", updatePayment);

        assertEquals(2, registry.getEndpoints().size());
        assertNotSame(registry.find("GET_PAYMENT", "dev").orElseThrow(),
                registry.find("UPDATE_PAYMENT", "dev").orElseThrow());
        assertSame(getPayment, registry.findByRequest("GET", "/payments/42").orElseThrow());
        assertSame(updatePayment, registry.findByRequest("PUT", "/payments/42").orElseThrow());
        assertTrue(registry.findByRequest("POST", "/payments/42").isEmpty());
    }

    @Test
    void routeWithMethodWinsOverRouteWithoutMethodForTheSamePath() {
        HttpRouteRegistry registry = new HttpRouteRegistry();
        WebhookEndpoint anyMethod = endpoint("/payments", WebhookMatcherType.NONE, null);
        WebhookEndpoint post = route("POST", "/payments");
        registry.register("dev", "ANY", anyMethod);
        registry.register("dev", "POST", post);

        assertSame(post, registry.findByRequest("POST", "/payments").orElseThrow());
        assertSame(anyMethod, registry.findByRequest("GET", "/payments").orElseThrow());
    }

    @Test
    void moreSpecificPathWinsOverRouteWithMethod() {
        HttpRouteRegistry registry = new HttpRouteRegistry();
        WebhookEndpoint allPosts = route("POST", "/hooks/**");
        WebhookEndpoint refunds = endpoint("/hooks/refunds", WebhookMatcherType.NONE, null);
        registry.register("dev", "ALL_POSTS", allPosts);
        registry.register("dev", "REFUNDS", refunds);

        assertSame(refunds, registry.findByRequest("POST", "/hooks/refunds").orElseThrow());
        assertSame(allPosts, registry.findByRequest("POST", "/hooks/payments").orElseThrow());
    }

    @Test
    void exactPathWinsOverPathWithVariable() {
        HttpRouteRegistry registry = new HttpRouteRegistry();
        WebhookEndpoint byId = endpoint("/orders/{id}", WebhookMatcherType.PATH_VAR, "id");
        WebhookEndpoint latest = endpoint("/orders/latest", WebhookMatcherType.NONE, null);
        registry.register("dev", "BY_ID", byId);
        registry.register("dev", "LATEST", latest);

        assertSame(latest, registry.findByRequest("POST", "/orders/latest").orElseThrow());
        assertSame(byId, registry.findByRequest("POST", "/orders/42").orElseThrow());
        assertTrue(registry.findByRequest("POST", "/payments/42").isEmpty());
    }

    @Test
    void mostSpecificPatternGetsTheRequestWhateverTheRegistrationOrder() {
        HttpRouteRegistry registry = new HttpRouteRegistry();
        WebhookEndpoint everything = endpoint("/**", WebhookMatcherType.NONE, null);
        WebhookEndpoint hooks = endpoint("/hooks/**", WebhookMatcherType.NONE, null);
        WebhookEndpoint oneSegment = endpoint("/hooks/*", WebhookMatcherType.NONE, null);
        WebhookEndpoint refundByUser = endpoint("/hooks/refunds/{userId}", WebhookMatcherType.NONE, null);
        WebhookEndpoint refunds = endpoint("/hooks/refunds", WebhookMatcherType.NONE, null);
        registry.register("dev", "EVERYTHING", everything);
        registry.register("dev", "HOOKS", hooks);
        registry.register("dev", "ONE_SEGMENT", oneSegment);
        registry.register("dev", "REFUND_BY_USER", refundByUser);
        registry.register("dev", "REFUNDS", refunds);

        assertSame(refunds, registry.findByRequest("POST", "/hooks/refunds").orElseThrow());
        assertSame(refundByUser, registry.findByRequest("POST", "/hooks/refunds/42").orElseThrow());
        assertSame(oneSegment, registry.findByRequest("POST", "/hooks/payments").orElseThrow());
        assertSame(hooks, registry.findByRequest("POST", "/hooks/refunds/42/items").orElseThrow());
        assertSame(hooks, registry.findByRequest("POST", "/hooks").orElseThrow());
        assertSame(everything, registry.findByRequest("POST", "/other").orElseThrow());
        assertSame(everything, registry.findByRequest("POST", "/").orElseThrow());
    }

    @Test
    void samePatternWithAnotherVariableNameIsRejected() {
        HttpRouteRegistry registry = new HttpRouteRegistry();
        registry.register("dev", "A", endpoint("/orders/{id}", WebhookMatcherType.NONE, null));
        WebhookEndpoint otherName = endpoint("/orders/{orderId}", WebhookMatcherType.NONE, null);

        assertThrows(DefaultFrameworkException.class, () -> registry.register("dev", "B", otherName));
    }

    private static WebhookEndpoint route(final String method, final String path) {
        return new WebhookEndpoint(method, path, WebhookMatcherType.NONE, null);
    }
}
