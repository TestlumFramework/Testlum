package com.testlum.testing.framework.webmock;

import com.testlum.testing.framework.mock.MockedResponse;
import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.bidi.module.Network;
import org.openqa.selenium.bidi.network.AddInterceptParameters;
import org.openqa.selenium.bidi.network.BeforeRequestSent;
import org.openqa.selenium.bidi.network.BytesValue;
import org.openqa.selenium.bidi.network.ContinueRequestParameters;
import org.openqa.selenium.bidi.network.Header;
import org.openqa.selenium.bidi.network.InterceptPhase;
import org.openqa.selenium.bidi.network.ProvideResponseParameters;
import org.openqa.selenium.bidi.network.RequestData;
import org.openqa.selenium.bidi.network.UrlPattern;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;

/**
 * Answers requests of one browser session with its mocks
 */
@Slf4j
class BrowserRequestInterceptor {

    private static final String PREFLIGHT_METHOD = HttpMethod.OPTIONS.name();
    private static final String DEFAULT_REASON_PHRASE = "Mocked";
    private static final Pattern URL_PATTERN_SPECIAL_CHARS = Pattern.compile("[(){}*\\\\]");
    private static final Pattern URL_BEFORE_PATH = Pattern.compile("^[^:/?#]+://[^/?#]*");
    private static final Pattern URL_AFTER_PATH = Pattern.compile("[?#].*$", Pattern.DOTALL);
    private static final Comparator<BrowserMock> WITH_METHOD_FIRST =
            Comparator.comparing(BrowserMock::matchesAnyMethod);

    private final Network network;
    private final List<BrowserMock> mocks = new CopyOnWriteArrayList<>();
    private final Set<String> interceptedPaths = new HashSet<>();

    BrowserRequestInterceptor(final Network network) {
        this.network = network;
        network.onBeforeRequestSent(this::onRequest);
    }

    synchronized void register(final BrowserMock mock) {
        mocks.add(0, mock);
        mock.getPaths().stream().filter(path -> !interceptedPaths.contains(path)).forEach(this::intercept);
    }

    List<BrowserMock> getMocks() {
        return List.copyOf(mocks);
    }

    private void intercept(final String path) {
        String pathname = URL_PATTERN_SPECIAL_CHARS.matcher(path).replaceAll("\\\\$0");
        network.addIntercept(new AddInterceptParameters(InterceptPhase.BEFORE_REQUEST_SENT)
                .urlPattern(new UrlPattern().pathname(pathname)));
        interceptedPaths.add(path);
    }

    private void onRequest(final BeforeRequestSent event) {
        if (!event.isBlocked()) {
            return;
        }
        RequestData request = event.getRequest();
        try {
            answer(request);
        } catch (RuntimeException e) {
            log.warn("Failed to mock {} {}, sending it to the real server: {}",
                    request.getMethod(), request.getUrl(), e.getMessage());
            sendToRealServer(request);
        }
    }

    private void answer(final RequestData request) {
        Optional<String> preflightFor = fetchHeader(request, HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD)
                .filter(method -> PREFLIGHT_METHOD.equalsIgnoreCase(request.getMethod()));
        Optional<BrowserMock> found = findMock(preflightFor.orElse(request.getMethod()), pathOf(request.getUrl()));
        if (found.isEmpty()) {
            sendToRealServer(request);
        } else if (preflightFor.isPresent()) {
            respondWithAllowedCrossOrigin(request, preflightFor.get());
        } else {
            respond(request, found.get());
        }
    }

    private Optional<BrowserMock> findMock(final String method, final String path) {
        return mocks.stream().filter(mock -> mock.matches(method, path)).min(WITH_METHOD_FIRST);
    }

    private void respond(final RequestData request, final BrowserMock mock) {
        MockedResponse response = mock.getResponse();
        List<Header> headers = new ArrayList<>();
        response.headers().forEach((name, values) -> values.forEach(value -> headers.add(toHeader(name, value))));
        if (!response.headers().containsKey(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)) {
            headers.addAll(allowOrigin(request));
        }
        provideResponse(request, response.status(), headers, response.body());
        mock.hit();
        log.info("Web mock {} {} -> {}", request.getMethod(), pathOf(request.getUrl()), response.status());
    }

    private void respondWithAllowedCrossOrigin(final RequestData request, final String method) {
        List<Header> headers = new ArrayList<>(allowOrigin(request));
        headers.add(toHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, method));
        fetchHeader(request, HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS)
                .ifPresent(names -> headers.add(toHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, names)));
        provideResponse(request, HttpStatus.NO_CONTENT.value(), headers, null);
    }

    private void provideResponse(final RequestData request, final int status, final List<Header> headers,
                                 final String body) {
        HttpStatus knownStatus = HttpStatus.resolve(status);
        ProvideResponseParameters parameters = new ProvideResponseParameters(request.getRequestId())
                .statusCode(status)
                .reasonPhrase(knownStatus == null ? DEFAULT_REASON_PHRASE : knownStatus.getReasonPhrase())
                .headers(headers);
        if (body != null) {
            parameters.body(toBase64(body));
        }
        network.provideResponse(parameters);
    }

    private void sendToRealServer(final RequestData request) {
        try {
            network.continueRequest(new ContinueRequestParameters(request.getRequestId()));
        } catch (RuntimeException e) {
            log.warn("Failed to continue {} {}: {}", request.getMethod(), request.getUrl(), e.getMessage());
        }
    }

    private static List<Header> allowOrigin(final RequestData request) {
        return fetchHeader(request, HttpHeaders.ORIGIN)
                .map(origin -> List.of(toHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin),
                        toHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true")))
                .orElseGet(List::of);
    }

    private static Optional<String> fetchHeader(final RequestData request, final String name) {
        return request.getHeaders().stream()
                .filter(header -> header.getName().equalsIgnoreCase(name))
                .map(header -> header.getValue().getValue())
                .findFirst();
    }

    private static Header toHeader(final String name, final String value) {
        return new Header(name, new BytesValue(BytesValue.Type.STRING, value));
    }

    /**
     * Some browser versions (e.g. Firefox 145) garble non-Latin text of a plain string body
     */
    private static BytesValue toBase64(final String body) {
        return new BytesValue(BytesValue.Type.BASE64,
                Base64.getEncoder().encodeToString(body.getBytes(StandardCharsets.UTF_8)));
    }

    private static String pathOf(final String url) {
        return URL_AFTER_PATH.matcher(URL_BEFORE_PATH.matcher(url).replaceFirst("")).replaceFirst("");
    }
}
