package com.testlum.testing.report.results;

import com.testlum.reporting.sdk.model.scenario.ScenarioReport;

/**
 * Keeps the structured results of one run where a tool outside the engine can read them while the run is
 * still going and after it has ended, however it ended.
 */
public interface RunResultsStore {

    /**
     * Records that the run has started and is not finished yet.
     */
    void saveRunStarted();

    /**
     * Records one scenario execution. May be called from several threads at once.
     *
     * @param report the finished, skipped or invalid scenario execution
     */
    void saveScenario(ScenarioReport report);

    /**
     * Replaces the record of a running run with its summary.
     *
     * @param counts scenario executions of the run by outcome
     */
    void saveRunFinished(RunCounts counts);
}
