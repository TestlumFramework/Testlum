package com.testlum.testing.framework.webmock;

import com.testlum.testing.framework.mock.MockedResponse;
import com.testlum.testing.model.global_config.HttpMethod;
import com.testlum.testing.model.global_config.WebRoute;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.openqa.selenium.bidi.BiDiException;
import org.openqa.selenium.bidi.module.Network;
import org.openqa.selenium.bidi.network.AddInterceptParameters;
import org.openqa.selenium.bidi.network.BeforeRequestSent;
import org.openqa.selenium.bidi.network.BytesValue;
import org.openqa.selenium.bidi.network.ContinueRequestParameters;
import org.openqa.selenium.bidi.network.Header;
import org.openqa.selenium.bidi.network.ProvideResponseParameters;
import org.openqa.selenium.bidi.network.RequestData;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

import static com.testlum.testing.framework.webmock.WebRoutesForTest.webRoute;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BrowserRequestInterceptorTest {

    private static final String URL = "https://shop.com/api/payments";
    private static final WebRoute POST_PAYMENTS = webRoute("PAY", HttpMethod.POST, "/api/payments");
    private static final WebRoute ANY_PAYMENTS = webRoute("ANY", null, "/api/payments");

    private final Network network = mock(Network.class);
    private BrowserRequestInterceptor interceptor;
    private Consumer<BeforeRequestSent> browser;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        interceptor = new BrowserRequestInterceptor(network);
        ArgumentCaptor<Consumer<BeforeRequestSent>> listener = ArgumentCaptor.forClass(Consumer.class);
        verify(network).onBeforeRequestSent(listener.capture());
        browser = listener.getValue();
    }

    @Test
    void matchingRequestGetsTheMockedResponse() {
        final BrowserMock mock = register(POST_PAYMENTS, 503, "{\"error\": \"Помилка\"}");

        send("POST", URL + "?a=/b#c");

        Map<String, Object> response = provided();
        assertEquals(503, response.get("statusCode"));
        assertEquals("Service Unavailable", response.get("reasonPhrase"));
        assertEquals(Map.of("type", "base64", "value", Base64.getEncoder().encodeToString(
                "{\"error\": \"Помилка\"}".getBytes(StandardCharsets.UTF_8))), response.get("body"));
        assertEquals(1, mock.getHits());
        verify(network, never()).continueRequest(any());
    }

    @Test
    void reasonPhraseIsNeverEmpty() {
        register(POST_PAYMENTS, 299, "ok");

        send("POST", URL);

        assertFalse(provided().get("reasonPhrase").toString().isEmpty());
    }

    @Test
    void otherMethodGoesToTheRealServer() {
        final BrowserMock mock = register(POST_PAYMENTS, 503, null);

        send("GET", URL);

        verify(network).continueRequest(any(ContinueRequestParameters.class));
        verify(network, never()).provideResponse(any());
        assertEquals(0, mock.getHits());
    }

    @Test
    void requestThatIsNotHeldIsIgnored() {
        register(POST_PAYMENTS, 503, null);

        browser.accept(event("POST", URL, false));

        verify(network, never()).provideResponse(any());
        verify(network, never()).continueRequest(any());
    }

    @Test
    void latestMockWins() {
        register(POST_PAYMENTS, 503, null);
        register(POST_PAYMENTS, 201, null);

        send("POST", URL);

        assertEquals(201, provided().get("statusCode"));
        verify(network, times(1)).addIntercept(any());
    }

    @Test
    void mockWithMethodWinsOverLaterMockOfAnyMethod() {
        register(POST_PAYMENTS, 503, null);
        register(ANY_PAYMENTS, 200, null);

        send("POST", URL);

        assertEquals(503, provided().get("statusCode"));
    }

    @Test
    void crossOriginResponseIsAllowedForTheOriginOfThePage() {
        register(POST_PAYMENTS, 200, "ok");

        send("POST", URL, "origin", "https://app.com");

        String headers = provided().get("headers").toString();
        assertTrue(headers.contains("Access-Control-Allow-Origin") && headers.contains("https://app.com"), headers);
        assertTrue(headers.contains("Access-Control-Allow-Credentials"), headers);
    }

    @Test
    void originHeaderOfTheStepIsNotOverridden() {
        interceptor.register(new BrowserMock(POST_PAYMENTS, null, new MockedResponse(200,
                new TreeMap<>(Map.of("Access-Control-Allow-Origin", List.of("https://other.com"))), "ok")));

        send("POST", URL, "Origin", "https://app.com");

        String headers = provided().get("headers").toString();
        assertTrue(headers.contains("https://other.com") && !headers.contains("https://app.com"), headers);
    }

    @Test
    void preflightOfMockedRequestIsAllowedAndIsNotHit() {
        final BrowserMock mock = register(POST_PAYMENTS, 503, "error");

        send("OPTIONS", URL, "Origin", "https://app.com",
                "Access-Control-Request-Method", "POST", "Access-Control-Request-Headers", "x-token");

        Map<String, Object> response = provided();
        assertEquals(204, response.get("statusCode"));
        assertTrue(response.get("headers").toString().contains("x-token"));
        assertEquals(0, mock.getHits());
    }

    @Test
    void preflightOfNotMockedMethodGoesToTheRealServer() {
        register(POST_PAYMENTS, 503, "error");

        send("OPTIONS", URL, "Origin", "https://app.com", "Access-Control-Request-Method", "DELETE");

        verify(network).continueRequest(any());
        verify(network, never()).provideResponse(any());
    }

    @Test
    void requestIsReleasedIfTheResponseFails() {
        final BrowserMock mock = register(POST_PAYMENTS, 503, null);
        doThrow(new BiDiException("invalid argument")).when(network).provideResponse(any());

        send("POST", URL);

        verify(network).continueRequest(any());
        assertEquals(0, mock.getHits());
    }

    @Test
    void specialCharactersOfThePathAreEscapedForTheBrowser() {
        interceptor.register(new BrowserMock(webRoute("FILE", null, "/files/{name}"), "a(1)*", response(200, null)));

        ArgumentCaptor<AddInterceptParameters> parameters = ArgumentCaptor.forClass(AddInterceptParameters.class);
        verify(network).addIntercept(parameters.capture());
        assertTrue(parameters.getValue().toMap().toString().contains("/files/a\\(1\\)\\*"),
                parameters.getValue().toMap().toString());
    }

    private BrowserMock register(final WebRoute route, final int status, final String body) {
        BrowserMock mock = new BrowserMock(route, null, response(status, body));
        interceptor.register(mock);
        return mock;
    }

    private static MockedResponse response(final int status, final String body) {
        return new MockedResponse(status, new TreeMap<>(), body);
    }

    private void send(final String method, final String url, final String... headers) {
        browser.accept(event(method, url, true, headers));
    }

    private static BeforeRequestSent event(final String method, final String url, final boolean blocked,
                                           final String... headers) {
        List<Header> list = new ArrayList<>();
        for (int i = 0; i < headers.length; i += 2) {
            list.add(new Header(headers[i], new BytesValue(BytesValue.Type.STRING, headers[i + 1])));
        }
        RequestData request = new RequestData("1", url, method, list, List.of(), 0, 0L, "", "", null);
        BeforeRequestSent event = mock(BeforeRequestSent.class);
        when(event.isBlocked()).thenReturn(blocked);
        when(event.getRequest()).thenReturn(request);
        return event;
    }

    private Map<String, Object> provided() {
        ArgumentCaptor<ProvideResponseParameters> parameters =
                ArgumentCaptor.forClass(ProvideResponseParameters.class);
        verify(network).provideResponse(parameters.capture());
        return parameters.getValue().toMap();
    }
}
