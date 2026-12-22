package com.testlum.testing.framework.interpreter;

import com.testlum.log.LogFormat;
import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.auth.AuthFactory;
import com.testlum.testing.framework.auth.AuthenticationStrategy;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.interpreter.lib.AbstractInterpreter;
import com.testlum.testing.framework.interpreter.lib.CommandRunner;
import com.testlum.testing.framework.interpreter.lib.InterpreterDependencies;
import com.testlum.testing.framework.interpreter.lib.InterpreterForClass;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.model.scenario.Auth;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Map;

@Slf4j
@InterpreterForClass(Auth.class)
public class AuthInterpreter extends AbstractInterpreter<Auth> {

    private static final String STRATEGY_ALIAS = "Auth strategy alias";
    private static final String CREDENTIALS_FILE = "Credentials file";
    private static final String AUTO_LOGOUT = "Auto logout";

    private final AuthFactory authFactory;
    private final CommandRunner commandRunner;

    public AuthInterpreter(final InterpreterDependencies dependencies) {
        super(dependencies);
        this.authFactory = dependencies.getContext().getBean(AuthFactory.class);
        this.commandRunner = dependencies.getContext().getBean(CommandRunner.class);
    }

    @Override
    protected void acceptImpl(final Auth command, final CommandResult result) {
        Auth auth = prepareAuthCommand(command);
        validateTokenVariable(auth);
        boolean nested = dependencies.isAuthBlockActive();
        InterpreterDependencies.Authorization previous = dependencies.getAuthorization();
        Map<String, String> variables = dependencies.getScenarioContext().replaceAuthVariables(Map.of());
        dependencies.setAuthBlockActive(true);
        try {
            executeAuthBlock(command, result, auth);
        } finally {
            restoreAuthContext(nested, previous, variables);
        }
    }

    private void restoreAuthContext(final boolean nested, final InterpreterDependencies.Authorization previous,
                                    final Map<String, String> variables) {
        dependencies.getScenarioContext().replaceAuthVariables(nested ? variables : Map.of());
        if (nested) {
            dependencies.setAuthorization(previous);
        }
        dependencies.setAuthBlockActive(nested);
    }

    private void executeAuthBlock(final Auth command, final CommandResult result, final Auth auth) {
        addAuthMetaData(auth, result);
        result.setSubCommandsResult(new ArrayList<>());
        dependencies.clearAuthorization();
        AuthenticationStrategy strategy = authFactory.create(dependencies, auth.getStrategyAlias());
        executeAuth(command, result, strategy, auth);
    }

    private void executeAuth(final Auth command, final CommandResult result,
                             final AuthenticationStrategy strategy, final Auth auth) {
        Throwable failure = null;
        try {
            authenticate(strategy, auth, result);
            commandRunner.runCommands(command.getCommands(), dependencies, result, result.getSubCommandsResult());
        } catch (RuntimeException | Error exception) {
            failure = exception;
            throw exception;
        } finally {
            cleanupAuth(strategy, auth, failure);
        }
    }

    private void cleanupAuth(final AuthenticationStrategy strategy, final Auth auth, final Throwable failure) {
        if (!auth.isAutoLogout()) {
            return;
        }
        logAutoLogoutStep();
        logout(strategy, failure);
    }

    private void logAutoLogoutStep() {
        int stepNumber = dependencies.getPosition().incrementAndGet();
        log.info(LogFormat.withYellow("--------- Scenario step #{} - Auto logout ---------"), stepNumber);
    }

    private Auth prepareAuthCommand(final Auth command) {
        Auth auth = new Auth();
        auth.setStrategyAlias(inject(command.getStrategyAlias()));
        auth.setCredentials(inject(command.getCredentials()));
        auth.setTokenVariable(inject(command.getTokenVariable()));
        auth.setAutoLogout(command.isAutoLogout());
        ensureAlias(auth::getStrategyAlias, auth::setStrategyAlias);
        return auth;
    }

    private void validateTokenVariable(final Auth auth) {
        String name = auth.getTokenVariable();
        if (name != null && (name.isBlank() || dependencies.getScenarioContext().containsNonAuthKey(name))) {
            throw new DefaultFrameworkException(ExceptionMessage.AUTH_TOKEN_VARIABLE_INVALID);
        }
    }

    private void publishTokenVariable(final AuthenticationStrategy strategy, final Auth auth) {
        if (auth.getTokenVariable() == null) {
            return;
        }
        String token = strategy.getAccessToken().filter(value -> !value.isBlank())
                .orElseThrow(() -> new DefaultFrameworkException(ExceptionMessage.AUTH_ACCESS_TOKEN_NOT_EXPOSED));
        dependencies.getScenarioContext().setAuthToken(auth.getTokenVariable(), token);
    }

    private void authenticate(final AuthenticationStrategy strategy,
                              final Auth auth,
                              final CommandResult result) {
        try {
            strategy.authenticate(auth, result);
            publishTokenVariable(strategy, auth);
        } catch (RuntimeException | Error exception) {
            dependencies.clearAuthorization();
            throw exception;
        }
    }

    private void addAuthMetaData(final Auth auth, final CommandResult result) {
        result.put(STRATEGY_ALIAS, auth.getStrategyAlias());
        result.put(CREDENTIALS_FILE, auth.getCredentials());
        result.put(AUTO_LOGOUT, auth.isAutoLogout());
    }

    private void logout(final AuthenticationStrategy strategy, final Throwable failure) {
        try {
            strategy.logout();
        } catch (RuntimeException | Error exception) {
            if (failure == null) {
                throw exception;
            }
            if (failure != exception) {
                failure.addSuppressed(exception);
            }
        } finally {
            dependencies.clearAuthorization();
        }
    }
}
