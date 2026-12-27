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
        DynamicInferenceInput input = request.input();
        String pipelineId = input.getPipelineId() != null ? input.getPipelineId() : "anon";
        int effectiveTimeout = request.timeoutSeconds() > 0 ? request.timeoutSeconds() : this.timeoutSeconds;
        boolean acquired = false;
        Path ramDir = null;

        try {
            acquired = prologConcurrencyLimit.tryAcquire(effectiveTimeout, TimeUnit.SECONDS);
            if (!acquired) {
                throw new IllegalStateException("Server is busy processing other pathway inferences. Please retry.");
            }

            ramDir = Files.createTempDirectory("biopatterns_infer_" + pipelineId + "_");
            Path objFile = ramDir.resolve("pathwaysObjects.pl");
            Files.writeString(objFile, request.objectsPrologContent());

            Path kbFile = ramDir.resolve("kBase_optimized.pl");
            Files.writeString(kbFile, request.kbPrologContent());

            Path iniciosFile = ramDir.resolve("inicios.json");
            Path finalesFile = ramDir.resolve("finales.json");
            Path intermediosFile = ramDir.resolve("intermedios.json");
            Path evEspFile = ramDir.resolve("evento_especial.json");
            Path finEspFile = ramDir.resolve("final_especial.json");

            String closingFilter = request.hasClosingFilter() ? "    closing_obj(B),\n" : "";
            String runnerContent = buildDynamicRunnerScript(new DynamicRunnerContext(
                    objFile, kbFile, iniciosFile, finalesFile, intermediosFile, evEspFile, finEspFile,
                    closingFilter, input));

            Path runnerFile = ramDir.resolve("dump_runner.pl");
            Files.writeString(runnerFile, runnerContent);

            log.info("[STEP 3/7 - SWI-PROLOG EXEC] [pipelineId={}] Launching swipl process...",
                    LogSanitizer.sanitize(pipelineId));
            long prologStart = System.currentTimeMillis();
            runProcess(effectiveTimeout, "swipl", "-q", "-s", normalizePath(runnerFile.toString()));
            long prologElapsed = System.currentTimeMillis() - prologStart;
            log.info("[STEP 3/7 - SWI-PROLOG EXEC] [pipelineId={}] swipl completed in {} ms",
                    LogSanitizer.sanitize(pipelineId), prologElapsed);

            return new PrologExtractedEvents(
                    loadEventsJson(ramDir, "inicios.json"),
                    loadEventsJson(ramDir, "finales.json"),
                    loadEventsJson(ramDir, "intermedios.json"),
                    loadEventsJson(ramDir, "evento_especial.json"),
                    loadEventsJson(ramDir, "final_especial.json"),
                    prologElapsed
            );
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Dynamic inference interrupted", e);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Dynamic inference error: " + e.getMessage(), e);
        } finally {
            if (acquired) {
                prologConcurrencyLimit.release();
            }
            deleteDirectoryRecursively(ramDir);
        }
    }

    private String buildDynamicRunnerScript(DynamicRunnerContext ctx) throws IOException {
        DynamicInferenceInput input = ctx.input();
        String runnerTemplate = loadPrologTemplate(DYNAMIC_RUNNER_TEMPLATE_PATH);

        return runnerTemplate
                .replace("{obj_file}", normalizePath(ctx.objFile().toString()))
                .replace("{kb_file}", normalizePath(ctx.kbFile().toString()))
                .replace("{start_first_roles}", buildStartRoleDisjunction(input.getStartFirstRoles(), "A", "ligand"))
                .replace("{start_second_roles}", buildStartRoleDisjunction(input.getStartSecondRoles(), "B", "protein"))
                .replace("{intermediate_first_roles}", buildStartRoleDisjunction(input.getIntermediateFirstRoles(), "A", "protein"))
                .replace("{intermediate_second_roles}", buildStartRoleDisjunction(input.getIntermediateSecondRoles(), "B", "protein"))
                .replace("{end_first_roles}", buildStartRoleDisjunction(input.getEndFirstRoles(), "A", "protein"))
                .replace("{end_second_roles}", buildStartRoleDisjunction(input.getEndSecondRoles(), "B", "protein"))
                .replace("{closing_filter}", ctx.closingFilter())
                .replace("{inicios_file}", normalizePath(ctx.iniciosFile().toString()))
                .replace("{finales_file}", normalizePath(ctx.finalesFile().toString()))
                .replace("{intermedios_file}", normalizePath(ctx.intermediosFile().toString()))
                .replace("{ev_esp_file}", normalizePath(ctx.evEspFile().toString()))
                .replace("{fin_esp_file}", normalizePath(ctx.finEspFile().toString()));
    }

    private static String loadPrologTemplate(String resourcePath) throws IOException {
        try (InputStream is = PrologExecutionAdapter.class.getResourceAsStream(resourcePath)) {
            if (is == null) {
                throw new IllegalStateException("Prolog template resource not found on classpath: " + resourcePath);
            }
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    public static String buildStartRoleDisjunction(List<String> roles, String variableName, String defaultPredicate) {
        if (roles == null || roles.isEmpty()) {
            return defaultPredicate + "(" + variableName + ")";
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String role : roles) {
            if (role != null && !role.isBlank()) {
                String clean = role.trim().toLowerCase().replace("-", "_").replace(" ", "_");
                if ("tf".equals(clean)) {
                    clean = "transcription_factor";
                }
                if (clean.matches("[a-z][a-z0-9_]*")) {
                    normalized.add(clean + "(" + variableName + ")");
                }
            }
        }
        if (normalized.isEmpty()) {
            return defaultPredicate + "(" + variableName + ")";
        }
        if (normalized.size() == 1) {
            return normalized.iterator().next();
        }
        return "(" + String.join(" ; ", normalized) + ")";
    }

    private void runProcess(int effectiveTimeout, String executable, String... args) throws Exception {
        boolean isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");
        List<String> commandList = new ArrayList<>();
        if (isWindows) {
            commandList.add("wsl");
        }
        commandList.add(executable);
        commandList.addAll(Arrays.asList(args));

        log.debug("Executing CLI process: {}", LogSanitizer.sanitize(commandList));
        ProcessBuilder pb = new ProcessBuilder(commandList);
        pb.redirectErrorStream(true);
        Process p = pb.start();

        List<String> outputLines = new ArrayList<>();
        try (var reader = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                outputLines.add(line);
                log.debug("[CLI] {}", LogSanitizer.sanitize(line));
            }
        }
        boolean completed = p.waitFor(effectiveTimeout, TimeUnit.SECONDS);
        if (!completed) {
            p.destroyForcibly();
            throw new TimeoutException("CLI process timed out after " + effectiveTimeout + "s");
        }
        if (p.exitValue() != 0) {
            String err = String.join("\n", outputLines);
            log.error("CLI process failed with exit code {}: {}", p.exitValue(), LogSanitizer.sanitize(err));
            throw new IllegalStateException("CLI error (exit code " + p.exitValue() + "): " + err);
        }
    }

    private List<String> loadEventsJson(Path folder, String name) throws IOException {
        Path p = folder.resolve(name);
        if (!Files.exists(p)) {
            return Collections.emptyList();
        }
        String[][] list = JSON_MAPPER.readValue(Files.readString(p), String[][].class);
        List<String> result = new ArrayList<>(list.length);
        for (String[] trip : list) {
            result.add(String.format("'%s',%s,'%s'", trip[0], trip[1], trip[2]));
        }
        return result;
    }

    private static String normalizePath(String pathStr) {
        if (pathStr == null) return "";
        String formatted = Paths.get(pathStr).toAbsolutePath().toString().replace("\\", "/");
        boolean isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");
        if (isWindows && formatted.matches("^[A-Za-z]:/.*")) {
            formatted = formatted.toLowerCase().startsWith("z:/")
                    ? formatted.substring(2)
                    : "/mnt/" + Character.toLowerCase(formatted.charAt(0)) + formatted.substring(2);
        }
        return formatted;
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
}
