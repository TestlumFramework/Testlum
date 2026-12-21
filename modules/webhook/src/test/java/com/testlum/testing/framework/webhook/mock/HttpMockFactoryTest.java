package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.inbound.server.dto.InboundResponse;
import com.testlum.testing.framework.webhook.WebhookEndpoint;
import com.testlum.testing.framework.webhook.WebhookMatcherType;
import com.testlum.testing.model.scenario.Mock;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.UnaryOperator;

import static com.testlum.testing.framework.webhook.mock.MockModelsForTest.header;
import static com.testlum.testing.framework.webhook.mock.MockModelsForTest.inbound;
import static com.testlum.testing.framework.webhook.mock.MockModelsForTest.inlineResponse;
import static com.testlum.testing.framework.webhook.mock.MockModelsForTest.mock;
import static com.testlum.testing.framework.webhook.mock.MockModelsForTest.response;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class HttpMockFactoryTest {

    private static final String CARD = "{\"card\": {\"number\": \"4111\"}}";

    private final WebhookEndpoint bank = new WebhookEndpoint(null, "/bank/**", WebhookMatcherType.NONE, null);
    private final WebhookEndpoint byCard =
            new WebhookEndpoint(null, "/cards/**", WebhookMatcherType.BODY_KEY, "card.number");
    private final WebhookEndpoint payments = new WebhookEndpoint("POST", "/payments/**", WebhookMatcherType.NONE, null);
    private final HttpMockFactory factory = new HttpMockFactory();

    @Test
    void withoutMethodAndMatchValueAnyRequestToTheEndpointMatches() {
        HttpMock httpMock = factory.create(mock("BANK", response(null, null)), bank, null);

        assertTrue(httpMock.matches(bank, inbound("DELETE", "/bank/anything", "")));
        assertFalse(httpMock.matches(byCard, inbound("DELETE", "/cards/1", "")),
                "requests routed to another route are not the mock's");
        assertEquals("any request", httpMock.getMatcher().toString());
    }

    @Test
    void matchValueIsLookedForByTheMatcherOfTheRoute() {
        HttpMock httpMock = factory.create(mock("CARDS", null, "4111", response(null, null)), byCard, null);

        assertTrue(httpMock.matches(byCard, inbound("POST", "/cards/pay", CARD)));
        assertFalse(httpMock.matches(byCard, inbound("POST", "/cards/pay", "{\"card\": {\"number\": \"5\"}}")));
        assertEquals("body key card.number = 4111", httpMock.getMatcher().toString());
    }

    @Test
    void matchValueOnRouteWithoutMatcherIsRejected() {
        Mock mock = mock("BANK", null, "4111", response(null, null));

        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class,
                () -> factory.create(mock, bank, null));

        assertTrue(e.getMessage().contains("<BANK> has no <matcher>"), e.getMessage());
        assertTrue(e.getMessage().contains("'4111'"), e.getMessage());
    }

    @Test
    void methodNarrowsRouteWithoutMethod() {
        HttpMock httpMock = factory.create(mock("CARDS", "POST", "4111", response(null, null)), byCard, null);

        assertTrue(httpMock.matches(byCard, inbound("POST", "/cards/pay", CARD)));
        assertFalse(httpMock.matches(byCard, inbound("PUT", "/cards/pay", CARD)));
        assertEquals("POST, body key card.number = 4111", httpMock.getMatcher().toString());
    }

    @Test
    void methodOfRouteWithMethodNarrowsNothing() {
        HttpMock httpMock = factory.create(mock("PAYMENTS", "POST", null, response(null, null)), payments, null);

        assertEquals(0, httpMock.getMatcher().specificity());
        assertTrue(httpMock.matches(payments, inbound("POST", "/payments/42", "")));
    }

    @Test
    void otherMethodThanTheRouteOneIsRejected() {
        Mock mock = mock("PAYMENTS", "GET", null, response(null, null));

        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class,
                () -> factory.create(mock, payments, null));

        assertTrue(e.getMessage().contains("Mock method GET would never get a request"), e.getMessage());
        assertTrue(e.getMessage().contains("takes only POST requests"), e.getMessage());
    }

    @Test
    void responseHasTheStatusHeadersAndBodyWithContentTypeOfTheFile() {
        Mock mock = mock("BANK", response(201, "bank_approved.json", header("X-Bank-Id", "7")));

        InboundResponse response = factory.create(mock, bank, fileContent("{\"status\": \"APPROVED\"}"))
                .getResponse();

        assertEquals(201, response.getStatus());
        assertEquals(List.of("7"), response.getHeaders().get("x-bank-id"));
        assertEquals(List.of("application/json; charset=utf-8"), response.getHeaders().get("Content-Type"));
        assertArrayEquals("{\"status\": \"APPROVED\"}".getBytes(StandardCharsets.UTF_8), response.getBody());
    }

    @Test
    void givenContentTypeIsKept() {
        Mock mock = mock("BANK", response(null, "bank.json", header("content-type", "application/vnd+json")));

        InboundResponse response = factory.create(mock, bank, fileContent("{}")).getResponse();

        assertEquals(200, response.getStatus());
        assertEquals(List.of("application/vnd+json"), response.getHeaders().get("Content-Type"));
    }

    @Test
    void contentTypeOfOtherFilesIsXmlOrText() {
        InboundResponse xml = factory.create(mock("BANK", response(null, "a.xml")), bank, fileContent("<a/>"))
                .getResponse();
        InboundResponse text = factory.create(mock("BANK", response(null, "a.txt")), bank, fileContent("ok"))
                .getResponse();

        assertEquals(List.of("application/xml; charset=utf-8"), xml.getHeaders().get("Content-Type"));
        assertEquals(List.of("text/plain; charset=utf-8"), text.getHeaders().get("Content-Type"));
    }

    @Test
    void inlineBodyIsSentWithoutTheIndentationAroundIt() {
        Mock mock = mock("BANK", inlineResponse(402, "\n        {\"status\": \"DECLINED\"}\n    "));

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
        Mock mock = mock("BANK", inlineResponse(null, "a=1", header("Content-Type", "application/x-www-form")));

        InboundResponse response = factory.create(mock, bank, null).getResponse();

        assertEquals(List.of("application/x-www-form"), response.getHeaders().get("Content-Type"));
    }

    @Test
    void fileAndInlineBodyTogetherAreRejected() {
        Mock mock = mock("BANK", response(null, "bank_approved.json"));
        mock.getResponse().setBody("{}");

        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class,
                () -> factory.create(mock, bank, file -> fail("the file is read before the check")));

        assertTrue(e.getMessage().contains("bank_approved.json"), e.getMessage());
    }

    @Test
    void responseWithoutFileIsEmpty() {
        InboundResponse response = factory.create(mock("BANK", response(204, null)), bank, null)
                .getResponse();

        assertEquals(204, response.getStatus());
        assertEquals(0, response.getBody().length);
        assertTrue(response.getHeaders().isEmpty());
    }

    private static UnaryOperator<String> fileContent(final String content) {
        return file -> content;
    }

    private List<String> inlineContentType(final String body) {
        return factory.create(mock("BANK", inlineResponse(null, body)), bank, null)
                .getResponse().getHeaders().get("Content-Type");
    }
}
