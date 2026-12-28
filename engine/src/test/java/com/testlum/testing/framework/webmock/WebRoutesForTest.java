package com.testlum.testing.framework.webmock;

import com.testlum.testing.model.global_config.HttpMethod;
import com.testlum.testing.model.global_config.Routes;
import com.testlum.testing.model.global_config.WebRoute;
import com.testlum.testing.model.global_config.WebRoutes;

import java.util.List;

public final class WebRoutesForTest {

    private WebRoutesForTest() {
    }

    public static WebRoute webRoute(final String alias, final HttpMethod method, final String path) {
        WebRoute route = new WebRoute();
        route.setAlias(alias);
        route.setMethod(method);
        route.setPath(path);
        route.setEnabled(true);
        return route;
    }

    public static Routes routes(final WebRoute... webRoutes) {
        WebRoutes web = new WebRoutes();
        web.getRoute().addAll(List.of(webRoutes));
        Routes routes = new Routes();
        routes.setWeb(web);
        return routes;
    }
}
