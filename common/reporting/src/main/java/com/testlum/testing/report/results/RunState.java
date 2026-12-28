package com.testlum.testing.report.results;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Content of {@code run.json}: a run that is still going, or its summary once it has finished.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RunState(int schemaVersion, String status, long startedAt, Long finishedAt,
                       String path, String config, String scenarios, RunCounts counts) {

    public static final int SCHEMA_VERSION = 1;
    public static final String RUNNING = "running";
    public static final String FINISHED = "finished";

    public static RunState running(final RunDescriptor run) {
        return of(RUNNING, run, null, null);
    }

    public static RunState finished(final RunDescriptor run, final long finishedAt, final RunCounts counts) {
        return of(FINISHED, run, finishedAt, counts);
    }

    private static RunState of(final String status, final RunDescriptor run,
                               final Long finishedAt, final RunCounts counts) {
        return new RunState(SCHEMA_VERSION, status, run.startedAt(), finishedAt,
                run.path(), run.config(), run.scenarios(), counts);
    }
}
