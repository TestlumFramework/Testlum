package com.testlum.testing.framework.schema;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The IDE warns the user when a check disappears or its expected value changes. It finds them by these marks.
 */
class CheckMarksTest {

    private static final String GUIDE = "See \"Marking Checks\" in CONTRIBUTING.md";
    private static final String TIME_LIMIT = "@threshold";

    private static ScenarioSchema schema;

    @BeforeAll
    static void setUp() {
        schema = new ScenarioSchema();
    }

    @Test
    void schemaHasChecks() {
        assertTrue(schema.types().stream().anyMatch(SchemaType::isCheck));
    }

    @Test
    void everyExpectedFileIsMarked() {
        assertNoMembers("Mark the files with expected results", type ->
                member -> member.isExpectedFile() && !member.isExpectation());
    }

    @Test
    void everyExpectationBelongsToCheck() {
        assertNoMembers("Mark the types of these expected values as checks", type ->
                member -> member.isExpectation() && !TIME_LIMIT.equals(member.name()) && !belongsToCheck(type));
    }

    private static boolean belongsToCheck(final SchemaType type) {
        List<SchemaType> parents = schema.parentsOf(type);
        return type.isCheck() || !parents.isEmpty() && parents.stream().allMatch(SchemaType::isCheck);
    }

    private static void assertNoMembers(final String advice, final MemberProblem problem) {
        List<String> found = schema.types().stream()
                .flatMap(type -> type.members().filter(problem.in(type)).map(member -> type.name() + member.name()))
                .toList();
        assertTrue(found.isEmpty(), () -> advice + ". " + GUIDE + ": " + found);
    }

    /**
     * A rule that a member of a type can break.
     */
    private interface MemberProblem {

        /**
         * Returns the condition that is true for the members of the type that break the rule.
         */
        Predicate<SchemaMember> in(SchemaType type);
    }
}
