package com.testlum.testing.framework.schema;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.xml.sax.SAXException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandDocumentationTest {

    private static final String UNDOCUMENTED_TYPES = "/schema-documentation/undocumented-types.txt";

    private static ScenarioSchema schema;
    private static CommandHandlers handlers;
    private static Set<String> undocumentedTypes;

    @BeforeAll
    static void setUp() throws IOException {
        schema = new ScenarioSchema();
        handlers = new CommandHandlers(schema);
        undocumentedTypes = readUndocumentedTypes();
    }

    @Test
    void schemaHasCommands() {
        assertFalse(schema.commands().isEmpty());
    }

    @Test
    void everyTypeIsDocumented() {
        List<String> problems = schema.types().stream()
                .filter(type -> !undocumentedTypes.contains(type.name()))
                .flatMap(type -> problemsOf(type).stream())
                .toList();
        assertNoProblems("Add the missing documentation to the schema", problems);
    }

    @Test
    void undocumentedTypesListHasNoExtraTypes() {
        Set<String> extraTypes = new TreeSet<>(undocumentedTypes);
        schema.types().stream()
                .filter(type -> !problemsOf(type).isEmpty())
                .forEach(type -> extraTypes.remove(type.name()));
        assertNoProblems("Remove documented or missing types from " + UNDOCUMENTED_TYPES, extraTypes);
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
        assertTrue(details.isEmpty(), () -> advice + ":" + System.lineSeparator() + details);
    }

    private static Set<String> readUndocumentedTypes() throws IOException {
        try (InputStream stream = CommandDocumentationTest.class.getResourceAsStream(UNDOCUMENTED_TYPES)) {
            String content = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            return Stream.of(content.split("\\R")).filter(line -> !line.isBlank()).collect(Collectors.toSet());
        }
    }
}
