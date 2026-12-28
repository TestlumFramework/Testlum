package com.testlum.testing.report.results;

/**
 * What a run was started with.
 *
 * @param path      test resources folder, as given in {@code -p}
 * @param config    global configuration file name, as given in {@code -c}
 * @param scenarios scenario scope, as given in {@code -s}, or {@code null} when the whole project runs
 * @param startedAt when the run started, epoch milliseconds
 */
public record RunDescriptor(String path, String config, String scenarios, long startedAt) {
}
