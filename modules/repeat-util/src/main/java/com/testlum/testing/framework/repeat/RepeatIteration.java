package com.testlum.testing.framework.repeat;

import com.testlum.testing.framework.report.CommandResult;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * One iteration of a repeat command. Runs the steps of the iteration and marks every step result
 * appended by them with the iteration it belongs to, even when the steps stop with an exception.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class RepeatIteration {

    public static final String CURRENT_ITERATION = "Current Iteration";
    public static final String TOTAL_ITERATIONS = "Total Iterations";
    public static final String REPEAT_VARIATION = "Repeat Variation";

    private static final String PAIR_DELIMITER = ", ";
    private static final String KEY_VALUE_DELIMITER = "=";

    private final int current;
    private final int total;
    private final String variation;

    public static RepeatIteration ofTimes(final int current, final int total) {
        return new RepeatIteration(current, total, null);
    }

    public static RepeatIteration ofVariation(final int current,
                                              final int total,
                                              final Map<String, String> variation) {
        return new RepeatIteration(current, total, describe(variation));
    }

    public void run(final List<CommandResult> stepResults, final Runnable steps) {
        int alreadyRecorded = stepResults.size();
        try {
            steps.run();
        } finally {
            stepResults.subList(alreadyRecorded, stepResults.size()).forEach(this::label);
        }
    }

    private void label(final CommandResult stepResult) {
        stepResult.put(CURRENT_ITERATION, current);
        stepResult.put(TOTAL_ITERATIONS, total);
        if (variation != null) {
            stepResult.put(REPEAT_VARIATION, variation);
        }
    }

    private static String describe(final Map<String, String> variation) {
        return variation.entrySet().stream()
                .map(entry -> entry.getKey() + KEY_VALUE_DELIMITER + entry.getValue())
                .collect(Collectors.joining(PAIR_DELIMITER));
    }
}
