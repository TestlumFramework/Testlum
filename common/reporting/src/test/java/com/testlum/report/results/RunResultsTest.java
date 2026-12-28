package com.testlum.report.results;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.testlum.testing.report.results.RunDescriptor;
import com.testlum.testing.report.results.RunResults;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link RunResults} opening the results folder of a run.
 */
class RunResultsTest {

    private static final RunDescriptor RUN = new RunDescriptor("/project", "global-config.xml", null, 1_000L);

    @TempDir
    private Path parent;

    @AfterEach
    void tearDown() {
        RunResults.close();
    }

    @Test
    void isInactiveUntilOpened() {
        assertFalse(RunResults.active().isPresent());
    }

    @Test
    void createsMissingFolderAndMarksRunAsRunning() throws IOException {
        Path folder = parent.resolve("runs").resolve("42");

        RunResults.open(folder.toString(), RUN);

        assertTrue(RunResults.active().isPresent());
        String status = new ObjectMapper().readTree(folder.resolve("run.json").toFile()).get("status").asText();
        assertEquals("running", status);
    }

    @Test
    void staysInactiveWhenFolderCannotBeCreated() throws IOException {
        Path file = Files.createFile(parent.resolve("occupied"));

        RunResults.open(file.resolve("run").toString(), RUN);

        assertFalse(RunResults.active().isPresent());
    }

    @Test
    void staysInactiveWhenFolderNameIsNotAPath() {
        RunResults.open("\u0000", RUN);

        assertFalse(RunResults.active().isPresent());
    }
}
