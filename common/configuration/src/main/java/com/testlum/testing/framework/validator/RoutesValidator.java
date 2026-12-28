package com.testlum.testing.framework.validator;

import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.model.global_config.HttpRoutes;
import com.testlum.testing.model.global_config.Route;
import com.testlum.testing.model.global_config.Routes;
import com.testlum.testing.model.global_config.WebRoute;
import com.testlum.testing.model.global_config.WebRoutes;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Component
public class RoutesValidator implements ConfigurationValidator<Map<String, Routes>> {

    private static final String HTTP_GROUP = "http";
    private static final String WEB_GROUP = "web";

    private static final Pattern WEB_ROUTE_PATH = Pattern.compile(
            "/[^?#*(){}\\\\\\s]*(\\{[a-zA-Z_][a-zA-Z_\\d]*}[^?#*(){}\\\\\\s]*)?");

    @Override
    public void validate(final Map<String, Routes> routesMap) {
        routesMap.forEach((env, routes) -> {
            checkUniqueAliases(env, routes);
            checkWebRoutePaths(env, routes);
        });
        checkSameAliasesInAllEnvs(HTTP_GROUP, routesMap, RoutesValidator::enabledHttpRoutes);
        checkSameAliasesInAllEnvs(WEB_GROUP, routesMap, RoutesValidator::enabledWebRoutes);
    }

    private void checkUniqueAliases(final String env, final Routes routes) {
        Set<String> aliases = new HashSet<>();
        Stream.concat(enabledHttpRoutes(routes), enabledWebRoutes(routes)).forEach(route -> {
            if (!aliases.add(route.getAlias())) {
                throw new DefaultFrameworkException(ExceptionMessage.SAME_ROUTE_ALIAS, route.getAlias(), env);
            }
        });
    }

    private void checkWebRoutePaths(final String env, final Routes routes) {
        enabledWebRoutes(routes)
                .filter(route -> !WEB_ROUTE_PATH.matcher(route.getPath()).matches())
                .findFirst()
                .ifPresent(route -> {
                    throw new DefaultFrameworkException(ExceptionMessage.WEB_ROUTE_PATH_INVALID,
                            route.getAlias(), env, route.getPath());
                });
    }

    private void checkSameAliasesInAllEnvs(final String group,
                                           final Map<String, Routes> routesMap,
                                           final Function<Routes, Stream<? extends Route>> enabledRoutes) {
        Map<String, Set<String>> aliasesByEnv = new LinkedHashMap<>();
        routesMap.forEach((env, routes) -> aliasesByEnv.put(env,
                enabledRoutes.apply(routes).map(Route::getAlias).collect(Collectors.toSet())));
        Set<String> allAliases = new TreeSet<>();
        aliasesByEnv.values().forEach(allAliases::addAll);
        aliasesByEnv.forEach((env, aliases) -> allAliases.stream()
                .filter(alias -> !aliases.contains(alias))
                .findFirst()
                .ifPresent(alias -> {
                    throw new DefaultFrameworkException(ExceptionMessage.ROUTE_ALIAS_NOT_MATCH, group, alias, env);
                }));
    }

    private static Stream<? extends Route> enabledHttpRoutes(final Routes routes) {
        return Optional.ofNullable(routes)
                .map(Routes::getHttp)
                .map(HttpRoutes::getRoute)
                .orElseGet(List::of)
                .stream()
                .filter(Route::isEnabled);
    }

    private static Stream<WebRoute> enabledWebRoutes(final Routes routes) {
        return Optional.ofNullable(routes)
                .map(Routes::getWeb)
                .map(WebRoutes::getRoute)
                .orElseGet(List::of)
                .stream()
                .filter(Route::isEnabled);
    }
}
