package com.testlum.testing.logger;

import com.testlum.log.table.DynamicTableBuilder;
import com.testlum.log.table.TableBuilder;
import com.testlum.testing.framework.constant.LogMessage;
import com.testlum.testing.model.global_config.HttpMethod;
import com.testlum.testing.model.global_config.HttpRoute;
import com.testlum.testing.model.global_config.HttpRoutes;
import com.testlum.testing.model.global_config.Routes;
import com.testlum.testing.model.global_config.WebRoute;
import com.testlum.testing.model.global_config.WebRoutes;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class RoutesConfigurationLoggerTest {

    private final RoutesConfigurationLogger logger = new RoutesConfigurationLogger();
    private final DynamicTableBuilder table = TableBuilder.grid(LogMessage.ROUTES_CONFIG_TABLE_TITLE)
            .columnCount(RoutesConfigurationLogger.COLUMN_COUNT);

    @Test
    void rendersHttpAndWebRoutes() {
        Routes routes = new Routes();
        routes.setHttp(httpRoutes());
        routes.setWeb(webRoutes());

        logger.appendEnvironmentSections(table, "dev", routes);
        String rendered = table.build();

        assertTrue(rendered.contains("dev"), rendered);
        assertTrue(hasRow(rendered, "http", "STRIPE", "/hooks/stripe"), rendered);
        assertTrue(hasRow(rendered, "web", "PAYMENTS", "POST /api/payments"), rendered);
    }

    @Test
    void rendersWebRoutesWithoutHttpRoutes() {
        Routes routes = new Routes();
        routes.setWeb(webRoutes());

        logger.appendEnvironmentSections(table, "dev", routes);

        assertTrue(hasRow(table.build(), "web", "PAYMENTS", "POST /api/payments"));
    }

    @Test
    void environmentWithoutRoutesIsNotRendered() {
        logger.appendEnvironmentSections(table, "dev", new Routes());
        logger.appendEnvironmentSections(table, "stage", null);

        assertTrue(table.getRows().isEmpty());
    }

    private static boolean hasRow(final String rendered, final String... cells) {
        return rendered.lines().anyMatch(line -> {
            for (String cell : cells) {
                if (!line.contains(cell)) {
                    return false;
                }
            }
            return true;
        });
    }

    private static HttpRoutes httpRoutes() {
        HttpRoute route = new HttpRoute();
        route.setAlias("STRIPE");
        route.setPath("/hooks/stripe");
        route.setEnabled(true);
        HttpRoutes http = new HttpRoutes();
        http.getRoute().add(route);
        return http;
    }

    private static WebRoutes webRoutes() {
        WebRoute route = new WebRoute();
        route.setAlias("PAYMENTS");
        route.setMethod(HttpMethod.POST);
        route.setPath("/api/payments");
        route.setEnabled(true);
        WebRoutes web = new WebRoutes();
        web.getRoute().add(route);
        return web;
    }
}
