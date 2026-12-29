package com.testlum.testing.framework.webmock;

import com.sun.net.httpserver.HttpServer;
import com.testlum.testing.framework.EnvToRoutesMap;
import com.testlum.testing.framework.EnvironmentLoader;
import com.testlum.testing.framework.FileSearcher;
import com.testlum.testing.framework.UIConfiguration;
import com.testlum.testing.framework.configuration.ui.DriverFailureContextProvider;
import com.testlum.testing.framework.configuration.ui.WebDriverFactory;
import com.testlum.testing.framework.env.EnvManager;
import com.testlum.testing.framework.interpreter.lib.ui.ExecutorDependencies;
import com.testlum.testing.framework.interpreter.lib.ui.executor.WebMockExecutor;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.scenario.ScenarioContext;
import com.testlum.testing.framework.util.BrowserUtil;
import com.testlum.testing.framework.util.ConditionUtil;
import com.testlum.testing.framework.util.DriverFailureDiagnostic;
import com.testlum.testing.framework.util.InjectionService;
import com.testlum.testing.framework.util.JacksonService;
import com.testlum.testing.framework.util.ScenarioInjectionUtil;
import com.testlum.testing.framework.util.SeleniumDriverUtil;
import com.testlum.testing.model.global_config.AbstractBrowser;
import com.testlum.testing.model.global_config.BrowserType;
import com.testlum.testing.model.global_config.HttpMethod;
import com.testlum.testing.model.global_config.LocalBrowser;
import com.testlum.testing.model.scenario.MockResponse;
import com.testlum.testing.model.scenario.WebMock;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.Timeout;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WindowType;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.context.ApplicationContext;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static com.testlum.testing.framework.webmock.WebRoutesForTest.routes;
import static com.testlum.testing.framework.webmock.WebRoutesForTest.webRoute;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Timeout(60)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class AbstractWebMockBrowserTest {

    private static final String PAGE = """
            <button id="pay" onclick="send('/api/payments', {method: 'POST'})">Pay</button><p id="result"></p>
            <script>
                window.results = [];
                function clearResults() {
                    results.length = 0;
                }
                async function send(url, options) {
                    let text;
                    try {
                        const response = await fetch(url, options);
                        text = response.status + ' ' + await response.text();
                    } catch (e) {
                        text = String(e);
                    }
                    results.push(text);
                    document.getElementById('result').textContent = text;
                }
                function sendWithXhr(url) {
                    const xhr = new XMLHttpRequest();
                    xhr.open('POST', url);
                    xhr.onload = () => results.push(xhr.status + ' ' + xhr.responseText);
                    xhr.send();
                }
                if (location.pathname === '/onload') send('/api/payments', {method: 'POST'});
            </script>
            """;

    private static final EnvToRoutesMap ROUTES = new EnvToRoutesMap(Map.of("dev", routes(
            webRoute("PAYMENTS", HttpMethod.POST, "/api/payments"),
            webRoute("ORDER", null, "/api/orders/{id}"))));

    private final AtomicInteger apiCalls = new AtomicInteger();
    private final WebMockRegistry registry = new WebMockRegistry();
    private HttpServer app;
    private HttpServer api;
    private WebDriver driver;

    abstract AbstractBrowser headlessBrowser();

    @BeforeAll
    void openBrowser() throws IOException {
        app = startServer();
        api = startServer();
        EnvManager.setCurrentEnv("dev");
        driver = createDriver();
    }

    @AfterAll
    void closeBrowser() {
        if (driver != null) {
            registry.scenarioFinished(driver);
            driver.quit();
        }
        app.stop(0);
        api.stop(0);
        EnvManager.clearCurrentEnv();
    }

    @BeforeEach
    void openPage() {
        driver.get(url(app) + "/");
        apiCalls.set(0);
    }

    @Test
    void clickGetsTheMockedResponseInsteadOfTheRealOne() {
        mockRequest("PAYMENTS", null, 503, "{\"error\": \"Сервіс недоступний\"}");

        driver.findElement(By.id("pay")).click();

        assertEquals(List.of("503 {\"error\": \"Сервіс недоступний\"}"), results(1));
        assertEquals(0, apiCalls.get());
    }

    @Test
    void xmlHttpRequestIsMocked() {
        mockRequest("PAYMENTS", null, 503, "mock");

        ((JavascriptExecutor) driver).executeScript("sendWithXhr('/api/payments'); sendWithXhr('/api/other')");

        assertEquals(Set.of("503 mock", "200 real"), Set.copyOf(results(2)));
    }

    @Test
    void otherRequestsGoToTheRealServer() {
        mockRequest("PAYMENTS", null, 503, "mock");

        assertEquals("200 real", send("/api/payments", "{method: 'GET'}"));
        assertEquals("200 real", send("/api/payments/7", "{method: 'POST'}"));
        assertEquals("503 mock", send("/api/payments?page=1", "{method: 'POST'}"));
        assertEquals(2, apiCalls.get());
    }

    @Test
    void latestMockWins() {
        mockRequest("PAYMENTS", null, 503, "first");
        mockRequest("PAYMENTS", null, 299, "second");

        assertEquals("299 second", send("/api/payments", "{method: 'POST'}"));
    }

    @Test
    void emptyResponseIsSupported() {
        mockRequest("PAYMENTS", null, 204, null);

        assertEquals("204 ", send("/api/payments", "{method: 'POST'}"));
    }

    @Test
    void matchValueChoosesTheRequest() {
        mockRequest("ORDER", "{{email}}", 200, "{{email}}");
        mockRequest("ORDER", "a/b (1)*", 200, "special");

        assertEquals("200 user@shop.com", send("/api/orders/user@shop.com", "{}"));
        assertEquals("200 user@shop.com", send("/api/orders/user%40shop.com", "{}"));
        assertEquals("200 special", send("/api/orders/a%2Fb%20(1)*", "{}"));
        assertEquals("200 real", send("/api/orders/other@shop.com", "{}"));
    }

    @Test
    void crossOriginRequestWithPreflightAndCredentialsIsMocked() {
        mockRequest("PAYMENTS", null, 201, "mock");

        assertEquals("201 mock", send(url(api) + "/api/payments",
                "{method: 'POST', credentials: 'include', headers: {'X-Token': '1', "
                        + "'Content-Type': 'application/json'}, body: '{}'}"));
        assertEquals(0, apiCalls.get());
    }

    @Test
    void simultaneousRequestsAreAllAnswered() {
        mockRequest("PAYMENTS", null, 200, "mock");

        ((JavascriptExecutor) driver).executeScript(
                "for (let i = 0; i < 30; i++) send('/api/payments', {method: 'POST'})");

        assertEquals(30, results(30).stream().filter("200 mock"::equals).count());
    }

    @Test
    void mockAppliesAfterReloadAndInNewTab() {
        mockRequest("PAYMENTS", null, 503, "mock");

        driver.get(url(app) + "/onload");
        assertEquals(List.of("503 mock"), results(1));

        final String firstTab = driver.getWindowHandle();
        driver.switchTo().newWindow(WindowType.TAB);
        driver.get(url(app) + "/onload");
        assertEquals(List.of("503 mock"), results(1));
        driver.close();
        driver.switchTo().window(firstTab);
    }

    private void mockRequest(final String alias, final String matchValue, final int status, final String body) {
        MockResponse response = new MockResponse();
        response.setStatus(status);
        response.setBody(body);
        WebMock webMock = new WebMock();
        webMock.setComment("Mock the backend");
        webMock.setAlias(alias);
        webMock.setMatchValue(matchValue);
        webMock.setResponse(response);
        CommandResult result = new CommandResult();
        new WebMockExecutor(executorDependencies()).apply(webMock, result);
        assertNull(result.getException());
        assertEquals(status, result.getMetadata().get("Response status"));
    }

    private String send(final String url, final String options) {
        ((JavascriptExecutor) driver).executeScript("clearResults(); send(arguments[0], " + options + ")", url);
        return results(1).get(0);
    }

    @SuppressWarnings("unchecked")
    private List<String> results(final int count) {
        return new WebDriverWait(driver, Duration.ofSeconds(5)).until(browser -> {
            List<String> results = (List<String>) ((JavascriptExecutor) browser).executeScript("return results");
            return results.size() == count ? results : null;
        });
    }

    private ExecutorDependencies executorDependencies() {
        ConditionUtil conditionUtil = mock(ConditionUtil.class);
        when(conditionUtil.isTrue(any(), any(), any())).thenReturn(true);
        JacksonService jacksonService = new JacksonService();
        ApplicationContext context = mock(ApplicationContext.class);
        when(context.getBean(any(Class.class))).thenAnswer(call -> mock((Class<?>) call.getArgument(0)));
        when(context.getBean(ConditionUtil.class)).thenReturn(conditionUtil);
        when(context.getBean(JacksonService.class)).thenReturn(jacksonService);
        when(context.getBean(ScenarioInjectionUtil.class)).thenReturn(
                new ScenarioInjectionUtil(null, new InjectionService(jacksonService, null)));
        when(context.getBean(FileSearcher.class)).thenReturn(mock(FileSearcher.class));
        when(context.getBean(EnvToRoutesMap.class)).thenReturn(ROUTES);
        when(context.getBean(WebMockRegistry.class)).thenReturn(registry);
        return ExecutorDependencies.builder()
                .context(context)
                .driver(driver)
                .environment("dev")
                .scenarioContext(new ScenarioContext(new HashMap<>(Map.of("email", "user@shop.com"))))
                .build();
    }

    private WebDriver createDriver() {
        BrowserType local = new BrowserType();
        local.setLocalBrowser(new LocalBrowser());
        AbstractBrowser browser = headlessBrowser();
        browser.setAlias("browser");
        browser.setBrowserType(local);
        BrowserUtil browserUtil = mock(BrowserUtil.class);
        when(browserUtil.getBrowserType(eq(browser))).thenReturn(BrowserUtil.BrowserType.LOCAL);
        EnvironmentLoader environmentLoader = mock(EnvironmentLoader.class);
        when(environmentLoader.getCurrentEnvWebSettings()).thenReturn(Optional.empty());
        return new WebDriverFactory(mock(SeleniumDriverUtil.class), environmentLoader, browserUtil,
                mock(UIConfiguration.class), ROUTES, mock(DriverFailureDiagnostic.class),
                mock(DriverFailureContextProvider.class)).createDriver(browser, null);
    }

    private HttpServer startServer() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newCachedThreadPool(task -> {
            Thread thread = new Thread(task);
            thread.setDaemon(true);
            return thread;
        }));
        server.createContext("/", exchange -> {
            boolean isApi = exchange.getRequestURI().getPath().startsWith("/api");
            if (isApi) {
                apiCalls.incrementAndGet();
            }
            byte[] body = (isApi ? "real" : PAGE).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", isApi ? "text/plain" : "text/html; charset=utf-8");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        return server;
    }

    private static String url(final HttpServer server) {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }
}
