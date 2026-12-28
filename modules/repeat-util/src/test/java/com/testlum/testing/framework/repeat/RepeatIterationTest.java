package com.testlum.testing.framework.repeat;

import com.testlum.testing.framework.report.CommandResult;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RepeatIterationTest {

    private static CommandResult appendStep(final List<CommandResult> stepResults) {
        CommandResult step = new CommandResult();
        stepResults.add(step);
        return step;
    }

    private static List<Object> values(final List<CommandResult> stepResults, final String key) {
        return stepResults.stream().map(step -> step.getMetadata().get(key)).collect(Collectors.toList());
    }

    @Nested
    class TimesRepeat {

        @Test
        void labelsEveryStepOfEveryIteration() {
            List<CommandResult> stepResults = new LinkedList<>();

            for (int i = 1; i <= 3; i++) {
                RepeatIteration.ofTimes(i, 3).run(stepResults, () -> {
                    appendStep(stepResults);
                    appendStep(stepResults);
                });
            }

            assertEquals(List.of(1, 1, 2, 2, 3, 3), values(stepResults, RepeatIteration.CURRENT_ITERATION));
            assertEquals(List.of(3, 3, 3, 3, 3, 3), values(stepResults, RepeatIteration.TOTAL_ITERATIONS));
        }

        @Test
        void doesNotAddRepeatVariation() {
            List<CommandResult> stepResults = new LinkedList<>();

            RepeatIteration.ofTimes(1, 1).run(stepResults, () -> appendStep(stepResults));

            assertFalse(stepResults.get(0).getMetadata().containsKey(RepeatIteration.REPEAT_VARIATION));
        }

        @Test
        void leavesStepsOfEarlierIterationsUntouched() {
            List<CommandResult> stepResults = new LinkedList<>();
            CommandResult earlier = appendStep(stepResults);

            RepeatIteration.ofTimes(2, 2).run(stepResults, () -> appendStep(stepResults));

            assertTrue(earlier.getMetadata().isEmpty());
        }

        @Test
        void iterationWithoutStepsLabelsNothing() {
            List<CommandResult> stepResults = new LinkedList<>();

            RepeatIteration.ofTimes(1, 1).run(stepResults, () -> { });

            assertTrue(stepResults.isEmpty());
        }
    }

    @Nested
    class VariationRepeat {

        @Test
        void describesRowAsPairsInRowOrder() {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("login", "anna");
            row.put("role", "admin");
            List<CommandResult> stepResults = new LinkedList<>();

            RepeatIteration.ofVariation(2, 5, row).run(stepResults, () -> appendStep(stepResults));

            Map<String, Object> metadata = stepResults.get(0).getMetadata();
            assertEquals(2, metadata.get(RepeatIteration.CURRENT_ITERATION));
            assertEquals(5, metadata.get(RepeatIteration.TOTAL_ITERATIONS));
            assertEquals("login=anna, role=admin", metadata.get(RepeatIteration.REPEAT_VARIATION));
        }

        @Test
        void keepsRowOrderEvenWhenNotAlphabetical() {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("role", "admin");
            row.put("login", "anna");
            List<CommandResult> stepResults = new LinkedList<>();

            RepeatIteration.ofVariation(1, 1, row).run(stepResults, () -> appendStep(stepResults));

            assertEquals("role=admin, login=anna",
                    stepResults.get(0).getMetadata().get(RepeatIteration.REPEAT_VARIATION));
        }
    }

    @Nested
    class FailingIteration {

        @Test
        void labelsStepsAppendedBeforeTheException() {
            List<CommandResult> stepResults = new LinkedList<>();
            RepeatIteration.ofTimes(1, 3).run(stepResults, () -> appendStep(stepResults));
            IllegalStateException failure = new IllegalStateException("stop scenario");

            IllegalStateException thrown = assertThrows(IllegalStateException.class,
                    () -> RepeatIteration.ofTimes(2, 3).run(stepResults, () -> {
                        appendStep(stepResults);
                        appendStep(stepResults);
                        throw failure;
                    }));

            assertSame(failure, thrown);
            assertEquals(List.of(1, 2, 2), values(stepResults, RepeatIteration.CURRENT_ITERATION));
            assertEquals(List.of(3, 3, 3), values(stepResults, RepeatIteration.TOTAL_ITERATIONS));
        }
    }

    @Nested
    class NestedRepeat {

        @Test
        void innerStepsGetInnerLabelAndNestedRepeatGetsOuterLabel() {
            List<CommandResult> outerSteps = new LinkedList<>();
            List<List<CommandResult>> innerStepsPerOuterIteration = new LinkedList<>();

            for (int outer = 1; outer <= 2; outer++) {
                RepeatIteration.ofTimes(outer, 2).run(outerSteps,
                        () -> innerStepsPerOuterIteration.add(runNestedRepeat(appendStep(outerSteps))));
            }

            assertEquals(List.of(1, 2), values(outerSteps, RepeatIteration.CURRENT_ITERATION));
            assertEquals(List.of(2, 2), values(outerSteps, RepeatIteration.TOTAL_ITERATIONS));
            for (List<CommandResult> innerSteps : innerStepsPerOuterIteration) {
                assertEquals(List.of(1, 2, 3), values(innerSteps, RepeatIteration.CURRENT_ITERATION));
                assertEquals(List.of(3, 3, 3), values(innerSteps, RepeatIteration.TOTAL_ITERATIONS));
            }
        }

        private List<CommandResult> runNestedRepeat(final CommandResult nestedRepeatResult) {
            List<CommandResult> innerSteps = new LinkedList<>();
            nestedRepeatResult.setSubCommandsResult(innerSteps);
            for (int inner = 1; inner <= 3; inner++) {
                RepeatIteration.ofTimes(inner, 3).run(innerSteps, () -> appendStep(innerSteps));
            }
            return innerSteps;
        }
    }
}
