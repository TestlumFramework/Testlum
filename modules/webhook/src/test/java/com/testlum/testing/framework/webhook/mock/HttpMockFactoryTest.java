package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.inbound.server.dto.InboundResponse;
import com.testlum.testing.framework.webhook.HttpRouteRegistry;
import com.testlum.testing.framework.webhook.WebhookEndpoint;
import com.testlum.testing.framework.webhook.WebhookMatcherType;
import com.testlum.testing.model.scenario.Mock;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static com.testlum.testing.framework.webhook.mock.MockModels.bodyKey;
import static com.testlum.testing.framework.webhook.mock.MockModels.header;
import static com.testlum.testing.framework.webhook.mock.MockModels.inbound;
import static com.testlum.testing.framework.webhook.mock.MockModels.inlineResponse;
import static com.testlum.testing.framework.webhook.mock.MockModels.mock;
import static com.testlum.testing.framework.webhook.mock.MockModels.queryParam;
import static com.testlum.testing.framework.webhook.mock.MockModels.request;
import static com.testlum.testing.framework.webhook.mock.MockModels.response;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HttpMockFactoryTest {

    private static final String CARD = "{\"card\": {\"number\": \"4111\"}}";

    private final WebhookEndpoint bank = new WebhookEndpoint(null, "/bank/**", WebhookMatcherType.NONE, null);
    private final WebhookEndpoint refunds =
            new WebhookEndpoint(null, "/bank/v1/refunds/{id}", WebhookMatcherType.NONE, null);
    private final HttpMockFactory factory = new HttpMockFactory(routes());

    @Test
    void requestBlockBecomesTheMatcher() {
        Mock mock = mock("BANK",
                request("POST", "/bank/v1/payments",
                        header("X-Api-Key", "secret"), queryParam("mode", "test"), bodyKey("card.number", "4111")),
                response(null, null));

        HttpMock httpMock = factory.create(mock, bank, null);

        Map<String, List<String>> headers = Map.of("X-Api-Key", List.of("secret"));
        Map<String, List<String>> query = Map.of("mode", List.of("test"));
        assertTrue(httpMock.matches(bank, inbound("POST", "/bank/v1/payments", headers, query, CARD)));
        assertFalse(httpMock.matches(bank, inbound("POST", "/bank/v1/payments", headers, query, "{}")));
        assertEquals("POST /bank/v1/payments, header X-Api-Key = secret, query param mode = test, "
                + "body key card.number = 4111", httpMock.getRequestMatcher().toString());
    }

    @Test
    void withoutRequestBlockAnyRequestToTheEndpointMatches() {
        HttpMock httpMock = factory.create(mock("BANK", null, response(null, null)), bank, null);

        assertTrue(httpMock.matches(bank, inbound("DELETE", "/bank/anything", "")));
        assertFalse(httpMock.matches(refunds, inbound("DELETE", "/bank/v1/refunds/1", "")),
                "requests routed to another integration are not the mock's");
    }

    @Test
    void literalPathOutsideTheIntegrationUrlIsRejected() {
        Mock mock = mock("BANK", request("POST", "/shop/v1/orders"), response(null, null));

        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class,
                () -> factory.create(mock, bank, null));

        assertTrue(e.getMessage().contains("'/shop/v1/orders'"), e.getMessage());
        assertTrue(e.getMessage().contains("'BANK'"), e.getMessage());
    }

    @Test
    void literalPathRoutedToAMoreSpecificIntegrationIsRejected() {
        Mock mock = mock("BANK", request(null, "/bank/v1/refunds/7"), response(null, null));

        assertThrows(DefaultFrameworkException.class, () -> factory.create(mock, bank, null));
    }

    @Test
    void literalPathIsRoutedByTheMockMethodOrTheRouteMethod() {
        WebhookEndpoint payments = new WebhookEndpoint("POST", "/payments/**", WebhookMatcherType.NONE, null);
        HttpRouteRegistry routes = new HttpRouteRegistry();
        routes.register("dev", "PAYMENTS", payments);
        HttpMockFactory paymentsFactory = new HttpMockFactory(routes);

        assertDoesNotThrow(() -> paymentsFactory.create(
                mock("PAYMENTS", request(null, "/payments/42"), response(null, null)), payments, null));
        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class, () -> paymentsFactory.create(
                mock("PAYMENTS", request("GET", "/payments/42"), response(null, null)), payments, null));
        assertTrue(e.getMessage().contains("GET requests"), e.getMessage());
    }

    @Test
    void pathPatternIsAccepted() {
        Mock mock = mock("BANK", request(null, "bank/v1/payments/{id}/"), response(null, null));

        HttpMock httpMock = factory.create(mock, bank, null);

        assertTrue(httpMock.matches(bank, inbound("GET", "/bank/v1/payments/7", "")));
    }

    @Test
    void invalidPathPatternIsRejected() {
        Mock mock = mock("BANK", request(null, "/bank/{id"), response(null, null));

        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class,
                () -> factory.create(mock, bank, null));

        assertTrue(e.getMessage().contains("not a valid path pattern"), e.getMessage());
    }

    @Test
    void responseHasTheStatusHeadersAndBodyWithContentTypeOfTheFile() {
        Mock mock = mock("BANK", null, response(201, "bank_approved.json", header("X-Bank-Id", "7")));

        InboundResponse response = factory.create(mock, bank, "{\"status\": \"APPROVED\"}").getResponse();

        assertEquals(201, response.getStatus());
        assertEquals(List.of("7"), response.getHeaders().get("x-bank-id"));
        assertEquals(List.of("application/json; charset=utf-8"), response.getHeaders().get("Content-Type"));
        assertArrayEquals("{\"status\": \"APPROVED\"}".getBytes(StandardCharsets.UTF_8), response.getBody());
    }

    @Test
    void givenContentTypeIsKept() {
        Mock mock = mock("BANK", null, response(null, "bank.json", header("content-type", "application/vnd+json")));

        InboundResponse response = factory.create(mock, bank, "{}").getResponse();

        assertEquals(200, response.getStatus());
        assertEquals(List.of("application/vnd+json"), response.getHeaders().get("Content-Type"));
    }

    @Test
    void contentTypeOfOtherFilesIsXmlOrText() {
        InboundResponse xml = factory.create(mock("BANK", null, response(null, "a.xml")), bank, "<a/>")
                .getResponse();
        InboundResponse text = factory.create(mock("BANK", null, response(null, "a.txt")), bank, "ok")
                .getResponse();

        assertEquals(List.of("application/xml; charset=utf-8"), xml.getHeaders().get("Content-Type"));
        assertEquals(List.of("text/plain; charset=utf-8"), text.getHeaders().get("Content-Type"));
    }

    @Test
    void inlineBodyIsSentWithoutTheIndentationAroundIt() {
        Mock mock = mock("BANK", null, inlineResponse(402, "\n        {\"status\": \"DECLINED\"}\n    "));

        InboundResponse response = factory.create(mock, bank, null).getResponse();

        assertEquals(402, response.getStatus());
        assertArrayEquals("{\"status\": \"DECLINED\"}".getBytes(StandardCharsets.UTF_8), response.getBody());
        assertEquals(List.of("application/json; charset=utf-8"), response.getHeaders().get("Content-Type"));
    }

    @Test
    void contentTypeOfInlineBodyComesFromItsFirstCharacter() {
        assertEquals(List.of("application/json; charset=utf-8"), inlineContentType("[1, 2]"));
        assertEquals(List.of("application/xml; charset=utf-8"), inlineContentType(" <payment/>"));
        assertEquals(List.of("text/plain; charset=utf-8"), inlineContentType("APPROVED"));
    }

    @Test
    void givenContentTypeIsKeptForInlineBody() {
        Mock mock = mock("BANK", null, inlineResponse(null, "a=1", header("Content-Type", "application/x-www-form")));

        InboundResponse response = factory.create(mock, bank, null).getResponse();

        assertEquals(List.of("application/x-www-form"), response.getHeaders().get("Content-Type"));
    }

    @Test
    void fileAndInlineBodyTogetherAreRejected() {
        Mock mock = mock("BANK", null, response(null, "bank_approved.json"));
        mock.getResponse().setBody("{}");

        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class,
                () -> factory.create(mock, bank, "{}"));

        assertTrue(e.getMessage().contains("bank_approved.json"), e.getMessage());
    }

    @Test
    void responseWithoutFileIsEmpty() {
        InboundResponse response = factory.create(mock("BANK", null, response(204, null)), bank, null)
                .getResponse();

        assertEquals(204, response.getStatus());
        assertEquals(0, response.getBody().length);
        assertTrue(response.getHeaders().isEmpty());
    }

    private List<String> inlineContentType(final String body) {
        return factory.create(mock("BANK", null, inlineResponse(null, body)), bank, null)
                .getResponse().getHeaders().get("Content-Type");
    }

    private HttpRouteRegistry routes() {
        HttpRouteRegistry routes = new HttpRouteRegistry();
        routes.register("dev", "BANK", bank);
        routes.register("dev", "REFUNDS", refunds);
        return routes;
    }
}
