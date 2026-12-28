package com.testlum.testing.framework.webmock;

import com.testlum.testing.model.global_config.AbstractBrowser;
import com.testlum.testing.model.global_config.Firefox;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

@EnabledIfSystemProperty(named = "webMock.firefox", matches = "true")
class WebMockFirefoxTest extends AbstractWebMockBrowserTest {

    @Override
    AbstractBrowser headlessBrowser() {
        Firefox firefox = new Firefox();
        firefox.setHeadlessMode(true);
        return firefox;
    }
}
