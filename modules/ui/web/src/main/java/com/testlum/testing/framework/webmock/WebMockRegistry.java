package com.testlum.testing.framework.webmock;

import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.openqa.selenium.Capabilities;
import org.openqa.selenium.HasCapabilities;
import org.openqa.selenium.ImmutableCapabilities;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.bidi.HasBiDi;
import org.openqa.selenium.bidi.module.Network;
import org.openqa.selenium.remote.Augmenter;
import org.openqa.selenium.remote.Browser;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Web mocks of the running scenarios. Every scenario has its own browser, so mocks of parallel scenarios don't mix.
 */
@Slf4j
@Component
public class WebMockRegistry {

    private static final String BIDI_CAPABILITY = "webSocketUrl";
    /**
     * Safari is not supported, because it can't intercept requests over BiDi
     */
    private static final List<Browser> SUPPORTED_BROWSERS = List.of(Browser.CHROME, Browser.EDGE, Browser.FIREFOX);
    /**
     * Older Firefox versions crash on a mocked cross-origin request
     */
    private static final int MIN_FIREFOX_VERSION = 144;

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
        checkBrowser(capabilities);
        if (!(capabilities.getCapability(BIDI_CAPABILITY) instanceof String)) {
            throw new DefaultFrameworkException(ExceptionMessage.WEB_MOCK_BIDI_DISABLED);
        }
        return new Network(driver instanceof HasBiDi ? driver : new Augmenter().augment(driver));
    }

    private static void checkBrowser(final Capabilities capabilities) {
        if (SUPPORTED_BROWSERS.stream().noneMatch(browser -> browser.is(capabilities))) {
            throw new DefaultFrameworkException(ExceptionMessage.WEB_MOCK_BROWSER_NOT_SUPPORTED,
                    capabilities.getBrowserName());
        }
        String version = capabilities.getBrowserVersion();
        if (Browser.FIREFOX.is(capabilities) && majorOf(version) < MIN_FIREFOX_VERSION) {
            throw new DefaultFrameworkException(ExceptionMessage.WEB_MOCK_FIREFOX_OUTDATED,
                    MIN_FIREFOX_VERSION, version);
        }
    }

    private static int majorOf(final String version) {
        String major = StringUtils.substringBefore(version, ".");
        return StringUtils.isNumeric(major) ? Integer.parseInt(major) : Integer.MAX_VALUE;
    }
}
