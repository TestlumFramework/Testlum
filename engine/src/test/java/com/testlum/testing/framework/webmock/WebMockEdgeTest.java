package com.testlum.testing.framework.webmock;

import com.testlum.testing.model.global_config.AbstractBrowser;
import com.testlum.testing.model.global_config.Edge;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

@EnabledIfSystemProperty(named = "webMock.edge", matches = "true")
class WebMockEdgeTest extends AbstractWebMockBrowserTest {

    @Override
    AbstractBrowser headlessBrowser() {
        Edge edge = new Edge();
        edge.setHeadlessMode(true);
        return edge;
    }
}
