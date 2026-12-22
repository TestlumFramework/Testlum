package com.testlum.testing.framework.scenario;

import com.testlum.testing.framework.exception.DriverCreationException;
import com.testlum.testing.model.scenario.Overview;
import com.testlum.testing.model.scenario.Scenario;
import com.testlum.testing.model.scenario.Settings;
import com.testlum.testing.report.ScenarioResult;
import org.junit.jupiter.api.Test;

import java.io.File;

import static org.junit.jupiter.api.Assertions.*;

class SkippedScenarioResultsTest {

    @Test
    void filteredOutScenarioIsSkippedWithItsDetailsAndNoRunAxes() {
        final Overview overview = new Overview();
        overview.setName("Login");
        final Settings settings = new Settings();
        settings.setTags("smoke,auth");
        settings.setVariations("users.csv");
        final Scenario scenario = new Scenario();
        scenario.setOverview(overview);
        scenario.setSettings(settings);

        final ScenarioResult result = SkippedScenarioResults.filteredOut(
                new File("/project/scenarios/login/scenario.xml"), scenario, "inactive");

        assertTrue(result.isSkipped());
        assertFalse(result.isSuccess());
        assertEquals("inactive", result.getCause());
        assertEquals("/project/scenarios/login/scenario.xml", result.getPath());
        assertEquals("Login", result.getName());
        assertSame(overview, result.getOverview());
        assertEquals("smoke,auth", result.getTags());
        assertEquals("users.csv", result.getVariationsFile());
        assertNull(result.getEnvironment());
        assertNull(result.getBrowser());
        assertNull(result.getVariation());
    }

    @Test
    void filteredOutScenarioWithoutParsedDetailsIsNamedByItsPath() {
        final ScenarioResult result = SkippedScenarioResults.filteredOut(new File("a.xml"), null, "tags");

        assertTrue(result.isSkipped());
        assertEquals("a.xml", result.getName());
        assertNull(result.getTags());
    }

    @Test
    void failedScenarioCarriesTheFailureAndItsRunAxes() {
        final ScenarioResult result = SkippedScenarioResults.failed(
                arguments(), new IllegalStateException("no device"));

        assertFalse(result.isSkipped());
        assertFalse(result.isSuccess());
        assertEquals("no device", result.getCause());
        assertEquals("Login", result.getName());
        assertEquals("pixel", result.getNativeDevice());
        assertEquals("dev", result.getEnvironment());
    }

    @Test
    void failedScenarioIsExplainedByTheFormattedFailure() {
        final Throwable failure = new RuntimeException("wrapper",
                new DriverCreationException("Cannot start device", false, null));

        assertEquals("Cannot start device", SkippedScenarioResults.failed(arguments(), failure).getCause());
    }

    @Test
    void failureWithoutMessageIsNamedByItsType() {
        assertEquals("IllegalStateException",
                SkippedScenarioResults.failed(arguments(), new IllegalStateException()).getCause());
    }

    private ScenarioArguments arguments() {
        final Overview overview = new Overview();
        overview.setName("Login");
        final Scenario scenario = new Scenario();
        scenario.setOverview(overview);
        scenario.setSettings(new Settings());
        final ScenarioArguments arguments = ScenarioArguments.builder()
                .file(new File("login.xml")).scenario(scenario).nativeDevice("pixel").build();
        arguments.setEnvironment("dev");
        return arguments;
    }
}
