package com.testlum.testing.framework.scenario;

import com.testlum.testing.framework.scenario.ScenarioCollector.MappingResult;
import org.apache.commons.lang3.StringUtils;

import java.io.File;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ScenarioStatusRegistry {

    private static final String SCENARIOS_FOLDER_NAME = "scenarios";

    private static final Map<String, String> INVALID = new ConcurrentHashMap<>();
    private static final Map<String, String> SKIPPED = new ConcurrentHashMap<>();
    private static final Map<String, MappingResult> SKIPPED_ENTRIES = new ConcurrentHashMap<>();

    private ScenarioStatusRegistry() {
    }

    public static void registerInvalid(final File scenarioFile, final String reason) {
        INVALID.put(shortenScenarioPath(scenarioFile.getPath()), reason);
    }

    public static void registerSkipped(final MappingResult entry, final String reason) {
        String path = shortenScenarioPath(entry.file.getPath());
        SKIPPED.put(path, reason);
        SKIPPED_ENTRIES.put(path, entry);
    }

    public static Map<String, String> getInvalid() {
        return Collections.unmodifiableMap(INVALID);
    }

    public static Map<String, String> getSkipped() {
        return Collections.unmodifiableMap(SKIPPED);
    }

    public static List<Map.Entry<MappingResult, String>> getSkippedEntries() {
        return SKIPPED_ENTRIES.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.naturalOrder()))
                .map(e -> Map.entry(e.getValue(), SKIPPED.get(e.getKey())))
                .toList();
    }

    public static void clear() {
        INVALID.clear();
        SKIPPED.clear();
        SKIPPED_ENTRIES.clear();
    }

    private static String shortenScenarioPath(final String scenarioPath) {
        String shortened = StringUtils.substringAfter(scenarioPath, SCENARIOS_FOLDER_NAME);
        return StringUtils.defaultIfEmpty(shortened, scenarioPath);
    }
}
