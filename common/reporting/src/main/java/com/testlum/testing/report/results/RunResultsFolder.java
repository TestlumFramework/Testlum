package com.testlum.testing.report.results;

import com.testlum.reporting.sdk.model.scenario.ScenarioReport;
import lombok.RequiredArgsConstructor;

import java.nio.file.Path;

/**
 * A folder with {@code run.json} and one {@code scenario-<id>.json} per scenario execution.
 */
@RequiredArgsConstructor
public class RunResultsFolder implements RunResultsStore {

    public static final String RUN_FILE = "run.json";
    private static final String SCENARIO_FILE = "scenario-%d.json";

    private final Path folder;
    private final RunDescriptor run;
    private final JsonFileWriter writer;

    @Override
    public void saveRunStarted() {
        writer.write(folder.resolve(RUN_FILE), RunState.running(run));
    }

    @Override
    public void saveScenario(final ScenarioReport report) {
        writer.write(folder.resolve(String.format(SCENARIO_FILE, report.getId())), report);
    }

    @Override
    public void saveRunFinished(final RunCounts counts) {
        writer.write(folder.resolve(RUN_FILE), RunState.finished(run, System.currentTimeMillis(), counts));
    }
}
