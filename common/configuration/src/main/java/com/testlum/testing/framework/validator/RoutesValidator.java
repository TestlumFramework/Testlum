package com.testlum.testing.framework.validator;

import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.model.global_config.HttpRoutes;
import com.testlum.testing.model.global_config.Route;
import com.testlum.testing.model.global_config.Routes;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

@Component
public class RoutesValidator implements ConfigurationValidator<Map<String, Routes>> {

    @Override
    public void validate(final Map<String, Routes> routesMap) {
        Map<String, Set<String>> aliasesByEnv = new LinkedHashMap<>();
        routesMap.forEach((env, routes) -> aliasesByEnv.put(env, uniqueAliases(env, routes)));
        checkSameAliasesInAllEnvs(aliasesByEnv);
    }

    private Set<String> uniqueAliases(final String env, final Routes routes) {
        Set<String> aliases = new HashSet<>();
        enabledRoutes(routes).forEach(route -> {
            if (!aliases.add(route.getAlias())) {
                throw new DefaultFrameworkException(ExceptionMessage.SAME_ROUTE_ALIAS, route.getAlias(), env);
            }
        });
        return aliases;
    }

    private void checkSameAliasesInAllEnvs(final Map<String, Set<String>> aliasesByEnv) {
        Set<String> allAliases = new TreeSet<>();
        aliasesByEnv.values().forEach(allAliases::addAll);
        aliasesByEnv.forEach((env, aliases) -> allAliases.stream()
                .filter(alias -> !aliases.contains(alias))
                .findFirst()
                .ifPresent(alias -> {
                    throw new DefaultFrameworkException(ExceptionMessage.ROUTE_ALIAS_NOT_MATCH, alias, env);
                }));
    }

    private static Stream<? extends Route> enabledRoutes(final Routes routes) {
        if (Objects.isNull(routes)) {
            return Stream.empty();
        }
        List<? extends Route> httpRoutes = Optional.ofNullable(routes.getHttp())
                .map(HttpRoutes::getRoute)
                .orElseGet(List::of);
        return httpRoutes.stream().filter(Route::isEnabled);
    }
}
