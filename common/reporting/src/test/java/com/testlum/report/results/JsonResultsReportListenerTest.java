package com.testlum.report.results;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.report.GlobalScenarioStatCollector;
import com.testlum.testing.report.ScenarioResult;
import com.testlum.testing.report.results.JsonFileWriter;
import com.testlum.testing.report.results.JsonResultsReportListener;
import com.testlum.testing.report.results.RunDescriptor;
import com.testlum.testing.report.results.RunResultsFolder;
import com.testlum.testing.report.server.ScenarioReportMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link JsonResultsReportListener} writing into a real {@link RunResultsFolder}.
 */
class JsonResultsReportListenerTest {

    private static final long STARTED_AT = 1_000L;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @TempDir
    private Path folder;
    private RunResultsFolder store;
    private JsonResultsReportListener listener;

    private static ScenarioResult result(final int id, final boolean success, final boolean skipped) {
        ScenarioResult result = new ScenarioResult();
        result.setId(id);
        result.setPath("/project/scenarios/login/scenario.xml");
        result.setSuccess(success);
        result.setSkipped(skipped);
        return result;
    }

    private static CommandResult failedCommand() {
        CommandResult command = new CommandResult();
        command.setCommandKey("http");
        command.setExpected("{\"status\":200}");
        command.setActual("{\"status\":500}");
        command.setException(new IllegalStateException("status mismatch"));
        command.put("Current Iteration", 3);
        return command;
    }

    @BeforeEach
    void setUp() {
        RunDescriptor run = new RunDescriptor("/project", "global-config.xml", "login", STARTED_AT);
        store = new RunResultsFolder(folder, run, new JsonFileWriter());
        listener = new JsonResultsReportListener(store, new ScenarioReportMapper());
    }

    private JsonNode read(final String file) throws IOException {
        return objectMapper.readTree(folder.resolve(file).toFile());
    }

    private List<String> files() throws IOException {
        try (Stream<Path> paths = Files.list(folder)) {
            return paths.map(path -> path.getFileName().toString()).sorted().toList();
        }
    }

    @Test
    void writesRunningStateWithRunArguments() throws IOException {
        store.saveRunStarted();

        JsonNode run = read("run.json");
        assertEquals(1, run.get("schemaVersion").asInt());
        assertEquals("running", run.get("status").asText());
        assertEquals(STARTED_AT, run.get("startedAt").asLong());
        assertEquals("/project", run.get("path").asText());
        assertEquals("global-config.xml", run.get("config").asText());
        assertEquals("login", run.get("scenarios").asText());
        assertFalse(run.has("finishedAt"));
        assertFalse(run.has("counts"));
    }

    @Test
    void omitsScenarioScopeWhenWholeProjectRuns() throws IOException {
        RunDescriptor run = new RunDescriptor("/project", "global-config.xml", null, STARTED_AT);
        new RunResultsFolder(folder, run, new JsonFileWriter()).saveRunStarted();

        assertFalse(read("run.json").has("scenarios"));
    }

    @Test
    void writesOneFilePerExecutionWithRunAxesAndFailedStep() throws IOException {
        ScenarioResult failed = result(7, false, false);
        failed.setEnvironment("qa");
        failed.setVariation(Map.of("login", "anna"));
        failed.setCause("step 1 failed");
        failed.setCommands(List.of(failedCommand()));

        listener.onScenarioFinished(failed);

        JsonNode scenario = read("scenario-7.json");
        assertEquals("qa", scenario.get("environment").asText());
        assertEquals("anna", scenario.get("variation").get("login").asText());
        assertEquals("step 1 failed", scenario.get("cause").asText());
        JsonNode command = scenario.get("commands").get(0);
        assertEquals("{\"status\":500}", command.get("actual").asText());
        assertEquals("status mismatch", command.get("error").get("message").asText());
        assertEquals(3, command.get("metadata").get("Current Iteration").asInt());
    }

    @Test
    void writesSkippedExecutionsToo() throws IOException {
        listener.onScenarioFinished(result(2, false, true));

        assertTrue(read("scenario-2.json").get("skipped").asBoolean());
    }

    @Test
    void replacesRunningStateWithCountsByOutcome() throws IOException {
        store.saveRunStarted();
        listener.onScenarioFinished(result(1, true, false));
        listener.onScenarioFinished(result(2, true, false));
        listener.onScenarioFinished(result(3, false, false));
        listener.onScenarioFinished(result(4, false, true));

        listener.onRunFinished(new GlobalScenarioStatCollector());

        JsonNode run = read("run.json");
        assertEquals("finished", run.get("status").asText());
        assertTrue(run.get("finishedAt").asLong() >= STARTED_AT);
        assertEquals(2, run.get("counts").get("passed").asInt());
        assertEquals(1, run.get("counts").get("failed").asInt());
        assertEquals(1, run.get("counts").get("skipped").asInt());
    }

    @Test
    void leavesNoTemporaryFilesBehind() throws IOException {
        store.saveRunStarted();
        listener.onScenarioFinished(result(1, true, false));
        listener.onRunFinished(new GlobalScenarioStatCollector());

        assertEquals(List.of("run.json", "scenario-1.json"), files());
    }

    @Test
    void losesNoFileWhenScenariosFinishOnManyThreads() throws Exception {
        int executions = 200;
        ExecutorService workers = Executors.newFixedThreadPool(8);
        IntStream.rangeClosed(1, executions)
                .forEach(id -> workers.submit(() -> listener.onScenarioFinished(result(id, id % 2 == 0, false))));
        workers.shutdown();
        assertTrue(workers.awaitTermination(30, TimeUnit.SECONDS));

        listener.onRunFinished(new GlobalScenarioStatCollector());

        assertEquals(executions + 1, files().size());
        assertEquals(executions / 2, read("run.json").get("counts").get("passed").asInt());
        assertEquals(executions / 2, read("run.json").get("counts").get("failed").asInt());
    }
}
