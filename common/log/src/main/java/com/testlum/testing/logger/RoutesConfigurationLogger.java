package com.testlum.testing.logger;

import com.testlum.log.Color;
import com.testlum.log.table.DynamicTableBuilder;
import com.testlum.testing.framework.constant.LogMessage;
import com.testlum.testing.model.global_config.HttpRoute;
import com.testlum.testing.model.global_config.Matcher;
import com.testlum.testing.model.global_config.Routes;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

@Component
public class RoutesConfigurationLogger {

    public static final int COLUMN_COUNT = 5;
    private static final String HTTP_GROUP = "http";
    private static final String NO_MATCHER = "-";
    private static final String BY_HEADER_MATCHER_NAME = "byHeader";
    private static final String BY_QUERY_PARAM_MATCHER_NAME = "byQueryParam";
    private static final String BY_BODY_KEY_MATCHER_NAME = "byBodyKey";
    private static final String BY_PATH_VAR_MATCHER_NAME = "byPathVar";

    public void appendEnvironmentSections(final DynamicTableBuilder table,
                                          final String environment,
                                          final Routes routes) {
        List<HttpRoute> httpRoutes = httpRoutes(routes);
        if (httpRoutes.isEmpty()) {
            return;
        }
        table.span(String.format(LogMessage.ROUTES_CONFIG_TABLE_ENV_ROW, environment));
        table.row(LogMessage.ROUTES_CONFIG_TABLE_GROUP_HEADER,
                LogMessage.ROUTES_CONFIG_TABLE_ALIAS_HEADER,
                LogMessage.ROUTES_CONFIG_TABLE_ROUTE_HEADER,
                LogMessage.ROUTES_CONFIG_TABLE_MATCHER_HEADER,
                LogMessage.ROUTES_CONFIG_TABLE_ENABLED_HEADER);
        httpRoutes.forEach(route -> table.row(route.isEnabled() ? Color.GREEN : Color.RED,
                HTTP_GROUP, route.getAlias(), describe(route), describe(route.getMatcher()), route.isEnabled()));
    }

    private static List<HttpRoute> httpRoutes(final Routes routes) {
        if (Objects.isNull(routes) || Objects.isNull(routes.getHttp())) {
            return List.of();
        }
        return routes.getHttp().getRoute();
    }

    private static String describe(final HttpRoute route) {
        return Objects.isNull(route.getMethod())
                ? route.getPath()
                : route.getMethod().value() + " " + route.getPath();
    }

    private static String describe(final Matcher matcher) {
        if (Objects.isNull(matcher)) {
            return NO_MATCHER;
        }
        return Stream.of(
                        describe(BY_HEADER_MATCHER_NAME, matcher.getByHeader()),
                        describe(BY_QUERY_PARAM_MATCHER_NAME, matcher.getByQueryParam()),
                        describe(BY_BODY_KEY_MATCHER_NAME, matcher.getByBodyKey()),
                        describe(BY_PATH_VAR_MATCHER_NAME, matcher.getByPathVar()))
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(NO_MATCHER);
    }

    private static String describe(final String matcherName, final String key) {
        return Objects.isNull(key) ? null : matcherName + " " + key;
    }
}
