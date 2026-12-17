package com.testlum.testing.framework.schema;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.xml.sax.SAXException;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandDocumentationTest {

    private static final String GUIDE = "See \"Documenting Commands\" in CONTRIBUTING.md";

    private static ScenarioSchema schema;
    private static CommandHandlers handlers;

    @BeforeAll
    static void setUp() {
        schema = new ScenarioSchema();
        handlers = new CommandHandlers(schema);
    }

    @Test
    void schemaHasCommands() {
        assertFalse(schema.commands().isEmpty());
    }

    @Test
    void everyTypeIsDocumented() {
        List<String> problems = schema.types().stream()
                .flatMap(type -> problemsOf(type).stream())
                .toList();
        assertNoProblems("Add the missing documentation to the schema", problems);
    }

    @Test
    void everyExampleMatchesSchema() throws SAXException {
        ExampleValidator validator = new ExampleValidator(schema);
        List<String> problems = schema.commands().stream()
                .flatMap(type -> type.examples().stream().flatMap(example ->
                        validator.findError(type, example).map(error -> type.name() + ": " + error).stream()))
                .toList();
        assertNoProblems("Fix the examples in the schema", problems);
    }

    @Test
    void everyCommandCanBeRun() {
        List<String> problems = schema.commands().stream()
                .filter(command -> !handlers.canRun(command))
                .map(SchemaType::name)
                .toList();
        assertNoProblems("Add an interpreter or an executor for the commands", problems);
    }

    private static List<String> problemsOf(final SchemaType type) {
        List<String> problems = new ArrayList<>();
        if (!type.isDescribed()) {
            problems.add(type.name() + ": no description");
        }
        if (handlers.hasOwnHandler(type) && type.examples().isEmpty()) {
            problems.add(type.name() + ": no example");
        }
        type.undescribedAttributes().forEach(name -> problems.add(type.name() + "@" + name + ": no description"));
        type.undescribedElements().forEach(name -> problems.add(type.name() + "/" + name + ": no description"));
        return problems;
    }

    private static void assertNoProblems(final String advice, final Iterable<String> problems) {
        String details = String.join(System.lineSeparator(), problems);
        assertTrue(details.isEmpty(), () -> advice + ". " + GUIDE + ":" + System.lineSeparator() + details);
    }
}
