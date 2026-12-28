package com.testlum.testing.framework.interpreter.lib.ui.executor;

import com.testlum.log.LogFormat;
import com.testlum.testing.framework.EnvToRoutesMap;
import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.interpreter.lib.ui.AbstractUiExecutor;
import com.testlum.testing.framework.interpreter.lib.ui.ExecutorDependencies;
import com.testlum.testing.framework.interpreter.lib.ui.ExecutorForClass;
import com.testlum.testing.framework.mock.MockedResponse;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.report.CommandResultHelper;
import com.testlum.testing.framework.util.ResultUtil;
import com.testlum.testing.framework.webmock.BrowserMock;
import com.testlum.testing.framework.webmock.WebMockRegistry;
import com.testlum.testing.model.global_config.Routes;
import com.testlum.testing.model.global_config.WebRoute;
import com.testlum.testing.model.global_config.WebRoutes;
import com.testlum.testing.model.scenario.WebMock;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.util.List;
import java.util.Optional;

@Slf4j
@ExecutorForClass(WebMock.class)
public class WebMockExecutor extends AbstractUiExecutor<WebMock> {

    private static final String METHOD = "Method";
    private static final String PATH = "Path";
    private static final String RESPONSE_STATUS = "Response status";
    private static final String RESPONSE_HEADERS = "Response headers";
    private static final String RESPONSE_FILE = "Response file";
    private static final String RESPONSE_BODY = "Response body";

    private final EnvToRoutesMap envToRoutes;
    private final WebMockRegistry webMocks;

    public WebMockExecutor(final ExecutorDependencies dependencies) {
        super(dependencies);
        this.envToRoutes = dependencies.getContext().getBean(EnvToRoutesMap.class);
        this.webMocks = dependencies.getContext().getBean(WebMockRegistry.class);
    }

    @Override
    public void execute(final WebMock webMock, final CommandResult result) {
        MockedResponse response = MockedResponse.of(webMock.getResponse(), this::getContentIfFile);
        BrowserMock mock = new BrowserMock(findRoute(webMock.getAlias()), webMock.getMatchValue(), response);
        reportRequest(mock, result);
        reportResponse(response, webMock.getResponse().getFile(), result);
        webMocks.register(dependencies.getDriver(), mock);
    }

    private WebRoute findRoute(final String alias) {
        return Optional.ofNullable(envToRoutes.get(dependencies.getEnvironment()))
                .map(Routes::getWeb)
                .map(WebRoutes::getRoute)
                .orElseGet(List::of)
                .stream()
                .filter(route -> route.isEnabled() && route.getAlias().equals(alias))
                .findFirst()
                .orElseThrow(() -> new DefaultFrameworkException(ExceptionMessage.WEB_ROUTE_NOT_FOUND, alias));
    }

    private void reportRequest(final BrowserMock mock, final CommandResult result) {
        report(ResultUtil.ALIAS, mock.getAlias(), result);
        if (!mock.matchesAnyMethod()) {
            report(METHOD, mock.getMethod(), result);
        }
        report(PATH, mock.getPath(), result);
    }

    private void reportResponse(final MockedResponse response, final String file, final CommandResult result) {
        report(RESPONSE_STATUS, response.status(), result);
        if (!response.headers().isEmpty()) {
            result.put(RESPONSE_HEADERS, response.headers().entrySet().stream()
                    .map(header -> String.format(CommandResultHelper.HEADER_TEMPLATE,
                            header.getKey(), String.join(", ", header.getValue())))
                    .toList());
        }
        if (StringUtils.isNotBlank(file)) {
            report(RESPONSE_FILE, file, result);
        } else if (StringUtils.isNotEmpty(response.body())) {
            report(RESPONSE_BODY, response.body(), result);
        }
    }

    private static void report(final String name, final Object value, final CommandResult result) {
        log.info(LogFormat.table(name), value);
        result.put(name, value);
    }
}
