package com.testlum.testing.framework.interpreter.lib.ui.executor;

import com.testlum.testing.framework.EnvToRoutesMap;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.interpreter.lib.ui.ExecutorDependencies;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.webmock.BrowserMock;
import com.testlum.testing.framework.webmock.WebMockRegistry;
import com.testlum.testing.model.global_config.HttpMethod;
import com.testlum.testing.model.global_config.Routes;
import com.testlum.testing.model.global_config.WebRoute;
import com.testlum.testing.model.scenario.MockResponse;
import com.testlum.testing.model.scenario.WebMock;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.openqa.selenium.WebDriver;
import org.springframework.context.ApplicationContext;

import java.util.List;
import java.util.Map;

import static com.testlum.testing.framework.webmock.WebRoutesForTest.routes;
import static com.testlum.testing.framework.webmock.WebRoutesForTest.webRoute;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WebMockExecutorTest {

    private final WebDriver driver = mock(WebDriver.class);
    private final WebMockRegistry registry = mock(WebMockRegistry.class);
    private final CommandResult result = new CommandResult();

    @Test
    void registersTheMockOfTheEnvironmentRouteAndReportsIt() {
        WebMockExecutor executor = executor("stage", Map.of(
                "dev", routes(webRoute("PAYMENTS", HttpMethod.POST, "/api/payments")),
                "stage", routes(webRoute("PAYMENTS", HttpMethod.PUT, "/v2/payments"))));

        executor.execute(webMock("PAYMENTS", null, 503, "{\"error\": 1}"), result);

        ArgumentCaptor<BrowserMock> mock = ArgumentCaptor.forClass(BrowserMock.class);
        verify(registry).register(eq(driver), mock.capture());
        assertTrue(mock.getValue().matches("PUT", "/v2/payments"));
        assertEquals("PAYMENTS", result.getMetadata().get("Alias"));
        assertEquals("PUT", result.getMetadata().get("Method"));
        assertEquals("/v2/payments", result.getMetadata().get("Path"));
        assertEquals(503, result.getMetadata().get("Response status"));
        assertEquals("{\"error\": 1}", result.getMetadata().get("Response body"));
        assertEquals(List.of("Content-Type: application/json; charset=utf-8"),
                result.getMetadata().get("Response headers"));
    }

    @Test
    void reportsThePathWithMatchValue() {
        WebMockExecutor executor = executor("dev", Map.of("dev", routes(webRoute("ORDER", null, "/orders/{id}"))));

        executor.execute(webMock("ORDER", "42", 200, null), result);

        assertEquals("/orders/42", result.getMetadata().get("Path"));
        assertFalse(result.getMetadata().containsKey("Method"));
        assertFalse(result.getMetadata().containsKey("Response body"));
    }

    @Test
    void unknownOrDisabledRouteIsRejected() {
        WebRoute disabled = webRoute("OLD", null, "/old");
        disabled.setEnabled(false);
        WebMockExecutor executor = executor("dev", Map.of("dev", routes(disabled)));

        for (String alias : List.of("OLD", "UNKNOWN")) {
            DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class,
                    () -> executor.execute(webMock(alias, null, 200, null), result));
            assertTrue(e.getMessage().contains(alias) && e.getMessage().contains("routes.xml"), e.getMessage());
        }
        verifyNoInteractions(registry);
    }

    private WebMockExecutor executor(final String environment, final Map<String, Routes> routes) {
        ApplicationContext context = mock(ApplicationContext.class);
        when(context.getBean(any(Class.class))).thenAnswer(call -> mock((Class<?>) call.getArgument(0)));
        when(context.getBean(EnvToRoutesMap.class)).thenReturn(new EnvToRoutesMap(routes));
        when(context.getBean(WebMockRegistry.class)).thenReturn(registry);
        return new WebMockExecutor(ExecutorDependencies.builder()
                .context(context)
                .driver(driver)
                .environment(environment)
                .build());
    }

    private static WebMock webMock(final String alias, final String matchValue, final int status, final String body) {
        MockResponse response = new MockResponse();
        response.setStatus(status);
        response.setBody(body);
        WebMock webMock = new WebMock();
        webMock.setAlias(alias);
        webMock.setMatchValue(matchValue);
        webMock.setResponse(response);
        return webMock;
    }
}
