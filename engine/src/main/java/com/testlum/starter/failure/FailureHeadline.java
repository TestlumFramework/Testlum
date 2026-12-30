package com.testlum.starter.failure;

import org.junit.jupiter.api.extension.ParameterResolutionException;
import org.junit.platform.engine.support.descriptor.ClassSource;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.listeners.TestExecutionSummary;

/**
 * Names a failure in words of the person running the tests. A failure of the test class itself is a run that
 * never started, so it is not named after that class.
 */
public final class FailureHeadline {

    public static final String STARTUP = "Testlum failed to start";
    public static final String CONTEXT_NOT_INITIALIZED = STARTUP + ". Application context was not initialized";

    private FailureHeadline() {
    }

    public static String of(final TestExecutionSummary.Failure failure) {
        TestIdentifier identifier = failure.getTestIdentifier();
        boolean classLevel = identifier.getSource().filter(ClassSource.class::isInstance).isPresent();
        return of(identifier.getDisplayName(), classLevel, failure.getException());
    }

    static String of(final String displayName, final boolean classLevel, final Throwable failure) {
        if (!classLevel) {
            return displayName;
        }
        return failure instanceof ParameterResolutionException ? CONTEXT_NOT_INITIALIZED : STARTUP;
    }
}
