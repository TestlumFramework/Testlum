package com.testlum.testing.report.results;

import lombok.extern.slf4j.Slf4j;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * The results store of the current run, when the run was started with a results folder. It is opened before the
 * application context exists, so a run that fails to start still leaves a record of having started.
 */
@Slf4j
public final class RunResults {

    private static final String UNAVAILABLE =
            "Results folder {} cannot be written, the run continues without structured results";

    private static volatile RunResultsStore active;

    private RunResults() {
    }

    public static void open(final String folder, final RunDescriptor run) {
        try {
            active = started(Files.createDirectories(Path.of(folder).toAbsolutePath()), run);
        } catch (Exception e) {
            active = null;
            log.warn(UNAVAILABLE, folder, e);
        }
    }

    public static Optional<RunResultsStore> active() {
        return Optional.ofNullable(active);
    }

    public static void close() {
        active = null;
    }

    private static RunResultsStore started(final Path folder, final RunDescriptor run) {
        RunResultsStore store = new RunResultsFolder(folder, run, new JsonFileWriter());
        store.saveRunStarted();
        return store;
    }
}
