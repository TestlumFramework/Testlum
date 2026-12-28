package com.testlum.testing.framework.webmock;

import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.Capabilities;
import org.openqa.selenium.HasCapabilities;
import org.openqa.selenium.ImmutableCapabilities;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.bidi.HasBiDi;
import org.openqa.selenium.bidi.module.Network;
import org.openqa.selenium.remote.Augmenter;
import org.openqa.selenium.remote.Browser;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Web mocks of the running scenarios. Every scenario has its own browser, so mocks of parallel scenarios don't mix.
 */
@Slf4j
@Component
public class WebMockRegistry {

    private static final String BIDI_CAPABILITY = "webSocketUrl";

    private final Map<WebDriver, BrowserRequestInterceptor> interceptors = new ConcurrentHashMap<>();

    public void register(final WebDriver driver, final BrowserMock mock) {
        interceptors.computeIfAbsent(driver, key -> new BrowserRequestInterceptor(connect(key))).register(mock);
    }

    public void scenarioFinished(final WebDriver driver) {
        BrowserRequestInterceptor interceptor = interceptors.remove(driver);
        if (interceptor != null) {
            interceptor.getMocks().stream()
                    .filter(mock -> mock.getHits() == 0)
                    .forEach(mock -> log.warn("Web mock {} got no requests during the scenario", mock));
        }
    }

    private static Network connect(final WebDriver driver) {
        Capabilities capabilities = driver instanceof HasCapabilities browser
                ? browser.getCapabilities()
                : new ImmutableCapabilities();
        if (!Browser.CHROME.is(capabilities)) {
            throw new DefaultFrameworkException(ExceptionMessage.WEB_MOCK_BROWSER_NOT_SUPPORTED,
                    capabilities.getBrowserName());
        }
        if (!(capabilities.getCapability(BIDI_CAPABILITY) instanceof String)) {
            throw new DefaultFrameworkException(ExceptionMessage.WEB_MOCK_BIDI_DISABLED);
        }
        return new Network(driver instanceof HasBiDi ? driver : new Augmenter().augment(driver));
    }
}
