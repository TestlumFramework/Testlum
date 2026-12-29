package com.testlum.testing.framework.webmock;

import com.testlum.testing.model.global_config.AbstractBrowser;
import com.testlum.testing.model.global_config.Chrome;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

@EnabledIfSystemProperty(named = "webMock.chrome", matches = "true")
class WebMockChromeTest extends AbstractWebMockBrowserTest {

    @Override
    AbstractBrowser headlessBrowser() {
        Chrome chrome = new Chrome();
        chrome.setHeadlessMode(true);
        return chrome;
    }
}
