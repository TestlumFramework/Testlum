package com.testlum.testing.framework.webmock;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.interpreter.lib.ui.MockDriver;
import com.testlum.testing.framework.mock.MockedResponse;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.ImmutableCapabilities;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.remote.RemoteWebDriver;

import java.util.Map;

import static com.testlum.testing.framework.webmock.WebRoutesForTest.webRoute;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WebMockRegistryTest {

    private final WebMockRegistry registry = new WebMockRegistry();
    private final BrowserMock mock = new BrowserMock(
            webRoute("PAYMENTS", null, "/api/payments"), null, new MockedResponse(200, Map.of(), null));

    @Test
    void otherBrowsersAreRejected() {
        WebDriver firefox = driver(new ImmutableCapabilities("browserName", "firefox", "webSocketUrl", "ws://x"));

        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class,
                () -> registry.register(firefox, mock));

        assertTrue(e.getMessage().contains("only in Chrome") && e.getMessage().contains("firefox"), e.getMessage());
    }

    @Test
    void chromeWithoutBiDiIsRejected() {
        WebDriver chrome = driver(new ImmutableCapabilities("browserName", "chrome"));

        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class,
                () -> registry.register(chrome, mock));

        assertTrue(e.getMessage().contains("webSocketUrl"), e.getMessage());
    }

    @Test
    void scenarioWithoutWebMocksFinishes() {
        assertDoesNotThrow(() -> registry.scenarioFinished(new MockDriver("no browser")));
    }

    private static WebDriver driver(final ImmutableCapabilities capabilities) {
        RemoteWebDriver driver = mock(RemoteWebDriver.class);
        when(driver.getCapabilities()).thenReturn(capabilities);
        return driver;
    }
}
