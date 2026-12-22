package com.testlum.testing.framework.scenario;

import com.testlum.testing.framework.exception.FormattedFailure;
import com.testlum.testing.model.scenario.Scenario;
import com.testlum.testing.report.ScenarioResult;
import org.apache.commons.lang3.StringUtils;

import java.io.File;

/**
 * Builds results for scenarios that were not executed, so reporting can show them with the reason: as skipped
 * when the scenario was deliberately left out, as failed when it was expected to run but could not.
 */
public final class SkippedScenarioResults {

    private SkippedScenarioResults() {
    }

    /**
     * @param args  arguments of a scenario that was not run (e.g. one of its integrations is disabled)
     * @param cause why the scenario was not run
     * @return a skipped result carrying the scenario's identity and run axes
     */
    public static ScenarioResult of(final ScenarioArguments args, final String cause) {
        return withRunDetails(args, skipped(args.getFile().getPath(), cause));
    }

    /**
     * @param args    arguments of a scenario that broke before producing a result (e.g. its device did not start)
     * @param failure what broke it
     * @return a failed result carrying the scenario's identity and run axes
     */
    public static ScenarioResult failed(final ScenarioArguments args, final Throwable failure) {
        return withRunDetails(args, notRun(args.getFile().getPath(), causeOf(failure), false));
    }

    private static String causeOf(final Throwable failure) {
        FormattedFailure formatted = FormattedFailure.findIn(failure);
        String cause = formatted == null ? failure.getMessage() : formatted.describe();
        return StringUtils.isBlank(cause) ? failure.getClass().getSimpleName() : cause;
    }

    private static ScenarioResult withRunDetails(final ScenarioArguments args, final ScenarioResult result) {
        setScenarioDetails(args.getScenario(), result);
        result.setBrowser(args.getBrowser());
        result.setMobilebrowserDevice(args.getMobileBrowserDevice());
        result.setNativeDevice(args.getNativeDevice());
        result.setEnvironment(args.getEnvironment());
        result.setVariation(args.getVariations());
        return result;
    }

    /**
     * @param file     a scenario file filtered out before the run (inactive, another one is onlyThis, tags)
     * @param scenario the parsed scenario, or {@code null} when it was not parsed
     * @param cause    why the scenario was filtered out
     * @return a skipped result with no run axes: a filtered-out scenario is reported once per file
     */
    public static ScenarioResult filteredOut(final File file, final Scenario scenario, final String cause) {
        ScenarioResult result = skipped(file.getPath(), cause);
        setScenarioDetails(scenario, result);
        return result;
    }

    /**
     * An invalid scenario is a misconfiguration (e.g. it names an integration that does not exist), not a
     * deliberate exclusion, so it is reported as failed: hiding it among the skipped would let the launch pass.
     *
     * @param path  path of a scenario file that was expected to run but could not (e.g. it failed validation)
     * @param cause why the scenario could not run
     * @return a failed result identified by the scenario path only
     */
    public static ScenarioResult invalid(final String path, final String cause) {
        return notRun(path, cause, false);
    }

    private static ScenarioResult skipped(final String path, final String cause) {
        return notRun(path, cause, true);
    }

    private static ScenarioResult notRun(final String path, final String cause, final boolean skipped) {
        ScenarioResult result = new ScenarioResult();
        result.setId(ScenarioRunner.nextScenarioId());
        result.setPath(path);
        result.setName(path);
        result.setSkipped(skipped);
        result.setCause(cause);
        result.setStartedAt(System.currentTimeMillis());
        return result;
    }

    private static void setScenarioDetails(final Scenario scenario, final ScenarioResult result) {
        if (scenario != null) {
            result.setOverview(scenario.getOverview());
            result.setName(scenario.getOverview() == null ? result.getName() : scenario.getOverview().getName());
            result.setTags(scenario.getSettings() == null ? null : scenario.getSettings().getTags());
            result.setVariationsFile(scenario.getSettings() == null ? null : scenario.getSettings().getVariations());
        }
    }
}
