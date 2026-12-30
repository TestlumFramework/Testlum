package com.testlum.starter.failure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ParameterResolutionException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FailureHeadlineTest {

    private static final String SCENARIO = "[1] path -- /demo/scenario.xml";

    @Test
    void aScenarioFailureIsNamedAfterTheScenario() {
        assertEquals(SCENARIO, FailureHeadline.of(SCENARIO, false, new AssertionError("boom")));
    }

    /**
     * The test class receives the application context through its constructor, so a parameter that could not
     * be resolved there means the context never came up.
     */
    @Test
    void aTestClassThatCouldNotGetItsContextIsAContextThatWasNotInitialized() {
        Throwable failure = new ParameterResolutionException("Failed to resolve parameter");
        assertEquals(FailureHeadline.CONTEXT_NOT_INITIALIZED, FailureHeadline.of("RootTest", true, failure));
    }

    @Test
    void anyOtherFailureOfTheTestClassIsAFailedStart() {
        Throwable failure = new IllegalStateException("boom");
        assertEquals(FailureHeadline.STARTUP, FailureHeadline.of("RootTest", true, failure));
    }
}
