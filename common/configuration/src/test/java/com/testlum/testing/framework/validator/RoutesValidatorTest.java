package com.testlum.testing.framework.validator;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.model.global_config.HttpRoute;
import com.testlum.testing.model.global_config.HttpRoutes;
import com.testlum.testing.model.global_config.Routes;
import com.testlum.testing.model.global_config.WebRoute;
import com.testlum.testing.model.global_config.WebRoutes;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoutesValidatorTest {

    private final RoutesValidator validator = new RoutesValidator();

    @Test
    void environmentsWithoutRoutesAreValid() {
        Map<String, Routes> routes = envs("dev", new Routes(), "stage", null);

        assertDoesNotThrow(() -> validator.validate(routes));
    }

    @Test
    void sameEnabledRoutesInEveryEnvironmentAreValid() {
        Map<String, Routes> routes = envs(
                "dev", routes(route("PAYMENT", true), route("REFUND", true)),
                "stage", routes(route("REFUND", true), route("PAYMENT", true), route("OLD", false)));

        assertDoesNotThrow(() -> validator.validate(routes));
    }

    @Test
    void sameAliasOfDisabledRoutesIsValid() {
        Map<String, Routes> routes = envs("dev", routes(route("PAYMENT", true), route("PAYMENT", false)));

        assertDoesNotThrow(() -> validator.validate(routes));
    }

    @Test
    void sameAliasOfEnabledRoutesIsRejected() {
        Map<String, Routes> routes = envs("dev", routes(route("PAYMENT", true), route("PAYMENT", true)));

        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class, () -> validator.validate(routes));
        assertTrue(e.getMessage().contains("PAYMENT") && e.getMessage().contains("dev"), e.getMessage());
    }

    @Test
    void routeMissingInAnotherEnvironmentIsRejected() {
        Map<String, Routes> routes = envs(
                "dev", routes(route("PAYMENT", true), route("REFUND", true)),
                "stage", routes(route("PAYMENT", true)));

        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class, () -> validator.validate(routes));
        assertTrue(e.getMessage().contains("REFUND") && e.getMessage().contains("stage"), e.getMessage());
    }

    @Test
    void routeDisabledInAnotherEnvironmentIsRejected() {
        Map<String, Routes> routes = envs(
                "dev", routes(route("PAYMENT", true)),
                "stage", routes(route("PAYMENT", false)));

        assertThrows(DefaultFrameworkException.class, () -> validator.validate(routes));
    }

    @Test
    void environmentWithoutRoutesXmlNextToOneWithRoutesIsRejected() {
        Map<String, Routes> routes = envs("dev", routes(route("PAYMENT", true)), "stage", new Routes());

        assertThrows(DefaultFrameworkException.class, () -> validator.validate(routes));
    }

    @Test
    void sameWebRoutesInEveryEnvironmentAreValid() {
        Map<String, Routes> routes = envs(
                "dev", webRoutes(webRoute("PAYMENTS", "/api/payments"), webRoute("ORDER", "/api/orders/{id}")),
                "stage", webRoutes(webRoute("ORDER", "/v2/orders/{id}/info"), webRoute("PAYMENTS", "/")));

        assertDoesNotThrow(() -> validator.validate(routes));
    }

    @Test
    void sameAliasOfHttpAndWebRoutesIsRejected() {
        Routes both = routes(route("PAYMENT", true));
        both.setWeb(webRoutes(webRoute("PAYMENT", "/api/payments")).getWeb());

        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class,
                () -> validator.validate(envs("dev", both)));

        assertTrue(e.getMessage().contains("PAYMENT") && e.getMessage().contains("dev"), e.getMessage());
    }

    @Test
    void aliasOfHttpRouteInOneEnvironmentAndWebRouteInAnotherIsRejected() {
        Map<String, Routes> routes = envs(
                "dev", routes(route("PAYMENT", true)),
                "stage", webRoutes(webRoute("PAYMENT", "/api/payments")));

        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class, () -> validator.validate(routes));

        assertTrue(e.getMessage().contains("<http>") && e.getMessage().contains("stage"), e.getMessage());
    }

    @Test
    void webRouteMissingInAnotherEnvironmentIsRejected() {
        Map<String, Routes> routes = envs(
                "dev", webRoutes(webRoute("PAYMENTS", "/api/payments")), "stage", new Routes());

        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class, () -> validator.validate(routes));

        assertTrue(e.getMessage().contains("<web>") && e.getMessage().contains("PAYMENTS")
                && e.getMessage().contains("stage"), e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "api/payments", "https://shop.com/api", "/api/*", "/api?page=1", "/api#top",
            "/api/{user}/{id}", "/api/{id:\\d+}", "/api/(v1)", "/api/my orders", "/api\\orders"})
    void webRoutePathResolvedToUnsupportedValueIsRejected(final String path) {
        Map<String, Routes> routes = envs("dev", webRoutes(webRoute("PAYMENTS", path)));

        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class, () -> validator.validate(routes));

        assertTrue(e.getMessage().contains("PAYMENTS") && e.getMessage().contains("'" + path + "'"), e.getMessage());
    }

    @Test
    void pathOfDisabledWebRouteIsNotChecked() {
        WebRoute disabled = webRoute("PAYMENTS", "/api/*");
        disabled.setEnabled(false);

        assertDoesNotThrow(() -> validator.validate(envs("dev", webRoutes(disabled))));
    }

    private static Map<String, Routes> envs(final Object... envAndRoutes) {
        Map<String, Routes> map = new LinkedHashMap<>();
        for (int i = 0; i < envAndRoutes.length; i += 2) {
            map.put((String) envAndRoutes[i], (Routes) envAndRoutes[i + 1]);
        }
        return map;
    }

    private static Routes routes(final HttpRoute... httpRoutes) {
        HttpRoutes http = new HttpRoutes();
        http.getRoute().addAll(List.of(httpRoutes));
        Routes routes = new Routes();
        routes.setHttp(http);
        return routes;
    }

    private static Routes webRoutes(final WebRoute... webRoutes) {
        WebRoutes web = new WebRoutes();
        web.getRoute().addAll(List.of(webRoutes));
        Routes routes = new Routes();
        routes.setWeb(web);
        return routes;
    }

    private static WebRoute webRoute(final String alias, final String path) {
        WebRoute route = new WebRoute();
        route.setAlias(alias);
        route.setEnabled(true);
        route.setPath(path);
        return route;
    }

    private static HttpRoute route(final String alias, final boolean enabled) {
        HttpRoute route = new HttpRoute();
        route.setAlias(alias);
        route.setEnabled(enabled);
        route.setPath("/hooks/" + alias.toLowerCase());
        return route;
    }
}
