package com.testlum.testing.report.results;

/**
 * Scenario executions of a run by outcome: one execution is a scenario on one environment, variation row and
 * browser or device.
 *
 * @param passed  executions that finished successfully
 * @param failed  executions that failed, including scenarios that were expected to run but could not
 * @param skipped executions deliberately left out
 */
public record RunCounts(int passed, int failed, int skipped) {
}
