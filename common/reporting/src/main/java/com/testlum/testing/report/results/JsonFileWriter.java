package com.testlum.testing.report.results;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Writes a value as JSON so that a reader never sees a half-written file: the content goes to a temporary
 * file next to the target and is then moved over it.
 */
public class JsonFileWriter {

    private static final String TEMPORARY_SUFFIX = ".tmp";

    private final ObjectMapper objectMapper = new ObjectMapper();

    public void write(final Path target, final Object value) {
        Path temporary = target.resolveSibling(target.getFileName() + TEMPORARY_SUFFIX);
        try {
            objectMapper.writeValue(temporary.toFile(), value);
            moveOver(temporary, target);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write " + target, e);
        }
    }

    private void moveOver(final Path temporary, final Path target) throws IOException {
        try {
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
