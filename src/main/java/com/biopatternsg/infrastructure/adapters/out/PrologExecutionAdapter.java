/*
 * Copyright © 2026 biopatternsg (biopatternsg@gmail.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.biopatternsg.infrastructure.adapters.out;

import com.biopatternsg.domain.model.DynamicInferenceInput;
import com.biopatternsg.domain.model.DynamicRunnerContext;
import com.biopatternsg.domain.model.PrologDynamicExecutionRequest;
import com.biopatternsg.domain.model.PrologExtractedEvents;
import com.biopatternsg.domain.port.out.PrologExecutionPort;
import com.biopatternsg.domain.util.LogSanitizer;
import com.fasterxml.jackson.core.json.JsonReadFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Infrastructure adapter managing isolated temporary workspaces, SWI-Prolog CLI subprocess
 * execution, and JSON output parsing.
 */
@Slf4j
@ApplicationScoped
public class PrologExecutionAdapter implements PrologExecutionPort {

    private static final String DYNAMIC_RUNNER_TEMPLATE_PATH = "/prolog/dynamic_runner.pl";
    private static final String RUNNER_FILE_NAME = "dump_runner.pl";
    private static final String START_EVENTS_JSON = "start_events.json";
    private static final String END_EVENTS_JSON = "end_events.json";
    private static final String INTERMEDIATE_EVENTS_JSON = "intermediate_events.json";
    private static final String SPECIAL_EVENTS_JSON = "special_events.json";
    private static final String SPECIAL_END_EVENTS_JSON = "special_end_events.json";
    private static final ObjectMapper JSON_MAPPER = JsonMapper.builder()
            .enable(JsonReadFeature.ALLOW_UNESCAPED_CONTROL_CHARS)
            .build();

    private final int timeoutSeconds;
    private final Semaphore prologConcurrencyLimit;

    @Inject
    public PrologExecutionAdapter(
            @ConfigProperty(name = "inference.prolog.max-concurrent", defaultValue = "4") int maxConcurrent,
            @ConfigProperty(name = "inference.prolog.timeout-seconds", defaultValue = "30") int timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
        this.prologConcurrencyLimit = new Semaphore(Math.max(1, maxConcurrent));
    }

    public PrologExecutionAdapter() {
        this(4, 30);
    }

    @Override
    public PrologExtractedEvents executeDynamicProlog(PrologDynamicExecutionRequest request) {
        String pipelineId = resolvePipelineId(request.input());
        int effectiveTimeout = resolveEffectiveTimeout(request);
        boolean acquired = false;
        Path workspaceDir = null;

        try {
            acquired = acquireConcurrencySlot(effectiveTimeout);
            workspaceDir = prepareWorkspace(pipelineId, request);
            long prologElapsed = executeSwiProlog(pipelineId, workspaceDir.resolve(RUNNER_FILE_NAME), effectiveTimeout);
            return loadExtractedEvents(workspaceDir, prologElapsed);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Dynamic inference interrupted", e);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Dynamic inference error: " + e.getMessage(), e);
        } finally {
            releaseConcurrencySlot(acquired);
            deleteDirectoryRecursively(workspaceDir);
        }
    }

    // -------------------------------------------------------------------------
    // Concurrency & Workspace Preparation
    // -------------------------------------------------------------------------

    private boolean acquireConcurrencySlot(int effectiveTimeout) throws InterruptedException {
        boolean acquired = prologConcurrencyLimit.tryAcquire(effectiveTimeout, TimeUnit.SECONDS);
        if (!acquired) {
            throw new IllegalStateException("Server is busy processing other pathway inferences. Please retry.");
        }
        return true;
    }

    private void releaseConcurrencySlot(boolean acquired) {
        if (acquired) {
            prologConcurrencyLimit.release();
        }
    }

    private Path prepareWorkspace(String pipelineId, PrologDynamicExecutionRequest request) throws IOException {
        Path workspaceDir = Files.createTempDirectory("biopatterns_infer_" + pipelineId + "_");
        Path objectsFile = writeFile(workspaceDir, "pathwaysObjects.pl", request.objectsPrologContent());
        Path knowledgeBaseFile = writeFile(workspaceDir, "kBase_optimized.pl", request.kbPrologContent());

        DynamicRunnerContext runnerCtx = new DynamicRunnerContext(
                objectsFile,
                knowledgeBaseFile,
                workspaceDir.resolve(START_EVENTS_JSON),
                workspaceDir.resolve(END_EVENTS_JSON),
                workspaceDir.resolve(INTERMEDIATE_EVENTS_JSON),
                workspaceDir.resolve(SPECIAL_EVENTS_JSON),
                workspaceDir.resolve(SPECIAL_END_EVENTS_JSON),
                request.hasClosingFilter() ? "    closing_obj(Target),\n" : "",
                request.input()
        );

        String runnerContent = buildDynamicRunnerScript(runnerCtx);
        writeFile(workspaceDir, RUNNER_FILE_NAME, runnerContent);
        return workspaceDir;
    }

    private static Path writeFile(Path directory, String fileName, String content) throws IOException {
        Path file = directory.resolve(fileName);
        Files.writeString(file, content);
        return file;
    }

    private String buildDynamicRunnerScript(DynamicRunnerContext ctx) throws IOException {
        DynamicInferenceInput input = ctx.input();
        String runnerTemplate = loadPrologTemplate(DYNAMIC_RUNNER_TEMPLATE_PATH);

        return runnerTemplate
                .replace("{objects_file}", normalizePath(ctx.objectsFile().toString()))
                .replace("{knowledge_base_file}", normalizePath(ctx.knowledgeBaseFile().toString()))
                .replace("{start_first_roles}", buildStartRoleDisjunction(input.getStartFirstRoles(), "Source", "ligand"))
                .replace("{start_second_roles}", buildStartRoleDisjunction(input.getStartSecondRoles(), "Target", "protein"))
                .replace("{intermediate_first_roles}", buildStartRoleDisjunction(input.getIntermediateFirstRoles(), "Source", "protein"))
                .replace("{intermediate_second_roles}", buildStartRoleDisjunction(input.getIntermediateSecondRoles(), "Target", "protein"))
                .replace("{end_first_roles}", buildStartRoleDisjunction(input.getEndFirstRoles(), "Source", "protein"))
                .replace("{end_second_roles}", buildStartRoleDisjunction(input.getEndSecondRoles(), "Target", "protein"))
                .replace("{closing_filter}", ctx.closingFilter())
                .replace("{start_events_file}", normalizePath(ctx.startEventsFile().toString()))
                .replace("{end_events_file}", normalizePath(ctx.endEventsFile().toString()))
                .replace("{intermediate_events_file}", normalizePath(ctx.intermediateEventsFile().toString()))
                .replace("{special_events_file}", normalizePath(ctx.specialEventsFile().toString()))
                .replace("{special_end_events_file}", normalizePath(ctx.specialEndEventsFile().toString()));
    }

    private static String loadPrologTemplate(String resourcePath) throws IOException {
        try (InputStream is = PrologExecutionAdapter.class.getResourceAsStream(resourcePath)) {
            if (is == null) {
                throw new IllegalStateException("Prolog template resource not found on classpath: " + resourcePath);
            }
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    // -------------------------------------------------------------------------
    // SWI-Prolog Process Execution
    // -------------------------------------------------------------------------

    private long executeSwiProlog(String pipelineId, Path runnerFile, int effectiveTimeout) throws Exception {
        log.info("[STEP 3/7 - SWI-PROLOG EXEC] [pipelineId={}] Launching swipl process...",
                LogSanitizer.sanitize(pipelineId));
        long prologStart = System.currentTimeMillis();
        runProcess(effectiveTimeout, "swipl", "-q", "-s", normalizePath(runnerFile.toString()));
        long prologElapsed = System.currentTimeMillis() - prologStart;
        log.info("[STEP 3/7 - SWI-PROLOG EXEC] [pipelineId={}] swipl completed in {} ms",
                LogSanitizer.sanitize(pipelineId), prologElapsed);
        return prologElapsed;
    }

    private void runProcess(int effectiveTimeout, String executable, String... args) throws Exception {
        List<String> commandList = buildCliCommand(executable, args);
        log.debug("Executing CLI process: {}", LogSanitizer.sanitize(commandList));

        ProcessBuilder pb = new ProcessBuilder(commandList);
        pb.redirectErrorStream(true);
        Process process = pb.start();

        List<String> outputLines = readProcessOutput(process);
        awaitProcessCompletion(process, effectiveTimeout, outputLines);
    }

    private static List<String> buildCliCommand(String executable, String... args) {
        List<String> commandList = new ArrayList<>();
        if (isWindowsOs()) {
            commandList.add("wsl");
        }
        commandList.add(executable);
        commandList.addAll(Arrays.asList(args));
        return commandList;
    }

    private List<String> readProcessOutput(Process process) throws IOException {
        List<String> outputLines = new ArrayList<>();
        try (var reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                outputLines.add(line);
                log.debug("[CLI] {}", LogSanitizer.sanitize(line));
            }
        }
        return outputLines;
    }

    private void awaitProcessCompletion(Process process, int effectiveTimeout, List<String> outputLines) throws Exception {
        boolean completed = process.waitFor(effectiveTimeout, TimeUnit.SECONDS);
        if (!completed) {
            process.destroyForcibly();
            throw new TimeoutException("CLI process timed out after " + effectiveTimeout + "s");
        }
        if (process.exitValue() != 0) {
            String err = String.join("\n", outputLines);
            log.error("CLI process failed with exit code {}: {}", process.exitValue(), LogSanitizer.sanitize(err));
            throw new IllegalStateException("CLI error (exit code " + process.exitValue() + "): " + err);
        }
    }

    // -------------------------------------------------------------------------
    // JSON Parsing & Cleanup
    // -------------------------------------------------------------------------

    private PrologExtractedEvents loadExtractedEvents(Path workspaceDir, long prologElapsed) throws IOException {
        return new PrologExtractedEvents(
                loadEventsJson(workspaceDir, START_EVENTS_JSON),
                loadEventsJson(workspaceDir, END_EVENTS_JSON),
                loadEventsJson(workspaceDir, INTERMEDIATE_EVENTS_JSON),
                loadEventsJson(workspaceDir, SPECIAL_EVENTS_JSON),
                loadEventsJson(workspaceDir, SPECIAL_END_EVENTS_JSON),
                prologElapsed
        );
    }

    private List<String> loadEventsJson(Path folder, String name) throws IOException {
        Path file = folder.resolve(name);
        if (!Files.exists(file)) {
            return Collections.emptyList();
        }
        String[][] list = JSON_MAPPER.readValue(Files.readString(file), String[][].class);
        List<String> result = new ArrayList<>(list.length);
        for (String[] trip : list) {
            result.add(String.format("'%s',%s,'%s'", trip[0], trip[1], trip[2]));
        }
        return result;
    }

    private void deleteDirectoryRecursively(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (var stream = Files.walk(dir)) {
            List<Path> paths = stream.sorted(Comparator.reverseOrder()).toList();
            for (Path p : paths) {
                Files.deleteIfExists(p);
            }
        } catch (Exception e) {
            log.warn("Could not cleanly delete directory {}: {}",
                    LogSanitizer.sanitize(dir), LogSanitizer.sanitize(e.getMessage()));
        }
    }

    // -------------------------------------------------------------------------
    // Pure Helpers
    // -------------------------------------------------------------------------

    public static String buildStartRoleDisjunction(List<String> roles, String variableName, String defaultPredicate) {
        if (roles == null || roles.isEmpty()) {
            return defaultPredicate + "(" + variableName + ")";
        }
        Set<String> normalized = normalizeRolePredicates(roles, variableName);
        if (normalized.isEmpty()) {
            return defaultPredicate + "(" + variableName + ")";
        }
        if (normalized.size() == 1) {
            return normalized.iterator().next();
        }
        return "(" + String.join(" ; ", normalized) + ")";
    }

    private static Set<String> normalizeRolePredicates(List<String> roles, String variableName) {
        Set<String> normalized = new LinkedHashSet<>();
        for (String role : roles) {
            if (role == null || role.isBlank()) {
                continue;
            }
            String clean = role.trim().toLowerCase().replace("-", "_").replace(" ", "_");
            if ("tf".equals(clean)) {
                clean = "transcription_factor";
            }
            if (clean.matches("[a-z][a-z0-9_]*")) {
                normalized.add(clean + "(" + variableName + ")");
            }
        }
        return normalized;
    }

    private int resolveEffectiveTimeout(PrologDynamicExecutionRequest request) {
        return request.timeoutSeconds() > 0 ? request.timeoutSeconds() : this.timeoutSeconds;
    }

    private static String resolvePipelineId(DynamicInferenceInput input) {
        return input.getPipelineId() != null ? input.getPipelineId() : "anon";
    }

    private static boolean isWindowsOs() {
        return System.getProperty("os.name", "").toLowerCase().contains("win");
    }

    private static String normalizePath(String pathStr) {
        if (pathStr == null) return "";
        String formatted = Paths.get(pathStr).toAbsolutePath().toString().replace("\\", "/");
        if (isWindowsOs() && formatted.matches("^[A-Za-z]:/.*")) {
            formatted = formatted.toLowerCase().startsWith("z:/")
                    ? formatted.substring(2)
                    : "/mnt/" + Character.toLowerCase(formatted.charAt(0)) + formatted.substring(2);
        }
        return formatted;
    }
}
