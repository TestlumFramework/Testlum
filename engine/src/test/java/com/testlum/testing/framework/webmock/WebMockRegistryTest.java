package com.testlum.testing.framework.webmock;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.interpreter.lib.ui.MockDriver;
import com.testlum.testing.framework.mock.MockedResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
        String message = registrationError(new ImmutableCapabilities(
                "browserName", "safari", "browserVersion", "26.6", "webSocketUrl", "ws://x"));

        assertTrue(message.contains("Chrome, Edge and Firefox") && message.contains("safari"), message);
    }

    @ParameterizedTest
    @CsvSource({"142.0", "143.0.4", "99.0"})
    void firefoxThatCrashesOnMocksIsRejected(final String version) {
        String message = registrationError(new ImmutableCapabilities(
                "browserName", "firefox", "browserVersion", version, "webSocketUrl", "ws://x"));

        assertTrue(message.contains("144") && message.contains(version), message);
    }

    @ParameterizedTest
    @CsvSource({"chrome, 159.0", "MicrosoftEdge, 159.0", "firefox, 144.0", "firefox, 162.0.2", "firefox, ''"})
    void supportedBrowserWithoutBiDiIsRejected(final String name, final String version) {
        String message = registrationError(new ImmutableCapabilities("browserName", name, "browserVersion", version));

        assertTrue(message.contains("webSocketUrl"), message);
    }

    @Test
    void scenarioWithoutWebMocksFinishes() {
        assertDoesNotThrow(() -> registry.scenarioFinished(new MockDriver("no browser")));
    }

    private String registrationError(final ImmutableCapabilities capabilities) {
        WebDriver driver = driver(capabilities);
        return assertThrows(DefaultFrameworkException.class, () -> registry.register(driver, mock)).getMessage();
    }

    private static WebDriver driver(final ImmutableCapabilities capabilities) {
        RemoteWebDriver driver = mock(RemoteWebDriver.class);
        when(driver.getCapabilities()).thenReturn(capabilities);
        return driver;
    }
}
