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
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Infrastructure adapter managing isolated temporary workspaces, SWI-Prolog CLI subprocess
 * execution, JSON output parsing, and legacy file-based pathway generation.
 */
@Slf4j
@ApplicationScoped
public class PrologExecutionAdapter implements PrologExecutionPort {

    private static final ObjectMapper JSON_MAPPER = JsonMapper.builder()
            .enable(JsonReadFeature.ALLOW_UNESCAPED_CONTROL_CHARS)
            .build();

    private final String outputDirName;
    private final int timeoutSeconds;
    private final Semaphore prologConcurrencyLimit;

    @Inject
    public PrologExecutionAdapter(
            @ConfigProperty(name = "inference.output.dir", defaultValue = "output") String outputDirName,
            @ConfigProperty(name = "inference.prolog.max-concurrent", defaultValue = "4") int maxConcurrent,
            @ConfigProperty(name = "inference.prolog.timeout-seconds", defaultValue = "30") int timeoutSeconds) {
        this.outputDirName = outputDirName;
        this.timeoutSeconds = timeoutSeconds;
        this.prologConcurrencyLimit = new Semaphore(Math.max(1, maxConcurrent));
    }

    public PrologExecutionAdapter() {
        this("output", 4, 30);
    }

    @Override
    public PrologExtractedEvents executeDynamicProlog(
            DynamicInferenceInput input,
            String objectsPrologContent,
            String kbPrologContent,
            boolean hasClosingFilter,
            int timeoutSeconds) {
        String pipelineId = input.getPipelineId() != null ? input.getPipelineId() : "anon";
        int effectiveTimeout = timeoutSeconds > 0 ? timeoutSeconds : this.timeoutSeconds;
        boolean acquired = false;
        Path ramDir = null;

        try {
            acquired = prologConcurrencyLimit.tryAcquire(effectiveTimeout, TimeUnit.SECONDS);
            if (!acquired) {
                throw new IllegalStateException("Server is busy processing other pathway inferences. Please retry.");
            }

            ramDir = Files.createTempDirectory("biopatterns_infer_" + pipelineId + "_");
            Path objFile = ramDir.resolve("pathwaysObjects.pl");
            Files.writeString(objFile, objectsPrologContent);

            Path kbFile = ramDir.resolve("kBase_optimized.pl");
            Files.writeString(kbFile, kbPrologContent);

            Path iniciosFile = ramDir.resolve("inicios.json");
            Path finalesFile = ramDir.resolve("finales.json");
            Path intermediosFile = ramDir.resolve("intermedios.json");
            Path evEspFile = ramDir.resolve("evento_especial.json");
            Path finEspFile = ramDir.resolve("final_especial.json");

            String closingFilter = hasClosingFilter ? "    closing_obj(B),\n" : "";
            String runnerContent = buildDynamicRunnerScript(
                    objFile, kbFile, iniciosFile, finalesFile, intermediosFile, evEspFile, finEspFile,
                    closingFilter, input);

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

    @Override
    public Map<String, Object> generatePathwaysFromFiles() {
        log.info("Executing pathway generation from physical files purely with Java and SWI-Prolog");
        long startTime = System.currentTimeMillis();
        Path legacyDir = getLegacyDir();
        Path outputDir = Paths.get(outputDirName).toAbsolutePath();

        try {
            Files.createDirectories(outputDir);
            runPrologEventExtraction(legacyDir, outputDir);

            List<String> listaInicio = loadEventsJson(outputDir, "inicios.json");
            List<String> listaFin = loadEventsJson(outputDir, "finales.json");
            List<String> intermediosAll = loadEventsJson(outputDir, "intermedios.json");
            List<String> eventoEspecialAll = loadEventsJson(outputDir, "evento_especial.json");
            List<String> finalEspecialAll = loadEventsJson(outputDir, "final_especial.json");

            Map<String, List<String>> intermediosMap = new LinkedHashMap<>();
            for (String ev : intermediosAll) {
                intermediosMap.computeIfAbsent(ev.split(",")[0], k -> new ArrayList<>()).add(ev);
            }

            Map<String, List<String>> eventoEspecialMap = indexSpecialEvents(eventoEspecialAll);
            Map<String, List<String>> finalEspecialMap = indexSpecialEvents(finalEspecialAll);

            List<String> objEnlace = new ArrayList<>();
            for (String ev : listaInicio) {
                String dest = ev.split(",")[2];
                if (!objEnlace.contains(dest)) {
                    objEnlace.add(dest);
                }
            }

            List<String> objCierre = new ArrayList<>();
            List<String> ftList = new ArrayList<>();
            for (String ev : listaFin) {
                String[] parts = ev.split(",");
                if (!ftList.contains(parts[0])) {
                    ftList.add(parts[0]);
                }
                if (!objCierre.contains(parts[2])) {
                    objCierre.add(parts[2]);
                }
            }

            List<String> generatedPathways = new ArrayList<>();
            List<List<String>> generatedObjects = new ArrayList<>();
            collectShortLegacyPathways(objEnlace, objCierre, eventoEspecialMap, finalEspecialMap,
                    listaInicio, generatedPathways, generatedObjects);

            List<String> objC = new ArrayList<>(objCierre);
            for (String enlace : objEnlace) {
                intermediosDFSLegacy(new ArrayList<>(), enlace, "", 0, objCierre,
                        intermediosMap, ftList, listaInicio, listaFin, objC,
                        generatedPathways, generatedObjects);
            }

            Set<String> seen = new HashSet<>();
            List<String> uniquePathways = new ArrayList<>();
            List<List<String>> uniqueObjects = new ArrayList<>();
            for (int i = 0; i < generatedPathways.size(); i++) {
                if (seen.add(generatedPathways.get(i))) {
                    uniquePathways.add(generatedPathways.get(i));
                    uniqueObjects.add(generatedObjects.get(i));
                }
            }

            long durationMs = System.currentTimeMillis() - startTime;
            Path outFile = outputDir.resolve("pathways_generated.txt");
            writeLegacyOutputFile(outFile, uniquePathways, uniqueObjects);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("status", "SUCCESS");
            result.put("dataset", "COVID-19 Legacy Dataset");
            result.put("executionTimeMs", durationMs);
            result.put("generatedPathwaysCount", uniquePathways.size());
            result.put("inputDirectory", legacyDir.toString().replace('\\', '/'));
            result.put("outputDirectory", outputDir.toString().replace('\\', '/'));
            result.put("generatedFilePath", outFile.toString().replace('\\', '/'));
            result.put("sampleGeneratedPathways", uniquePathways.subList(0, Math.min(5, uniquePathways.size())));

            log.info("Pathway generation from files completed in {} ms with {} unique pathways (saved to {})",
                    durationMs, uniquePathways.size(), LogSanitizer.sanitize(outFile));
            return result;
        } catch (Exception e) {
            log.error("Failed to generate pathways natively from files", e);
        }

        Map<String, Object> fallback = new LinkedHashMap<>();
        fallback.put("status", "ERROR");
        fallback.put("message", "Pathway generation from files failed");
        return fallback;
    }

    private String buildDynamicRunnerScript(
            Path objFile,
            Path kbFile,
            Path iniciosFile,
            Path finalesFile,
            Path intermediosFile,
            Path evEspFile,
            Path finEspFile,
            String closingFilter,
            DynamicInferenceInput input) {
        String runnerTemplate = """
:- style_check(-discontiguous).
:- use_module(library(http/json)).
:- consult('{obj_file}').
:- consult('{kb_file}').

restrictions_start_ligand(A, B) :-
    {start_first_roles},
    {start_second_roles},
    A \\= B.

inicio_rule(A, E, B) :-
    event(A, E, B),
    member(E, [association, bind]),
    restricted_obj(A),
    restricted_obj(B),
    restrictions_start_ligand(A, B).

final_rule(A, E, B) :-
    event(A, E, B),
{closing_filter}    member(E, [association, negative_correlation, inhibit, inhibition, positive_correlation, bind, cause, stimulate, stimulation, prevent, prevention]),
    restricted_obj(A),
    restricted_obj(B),
    {end_first_roles},
    {end_second_roles},
    A \\= B.

intermedios_rule(A, E, B) :-
    event(A, E, B),
    member(E, [association]),
    restricted_obj(A),
    restricted_obj(B),
    {intermediate_first_roles},
    {intermediate_second_roles},
    A \\= B.

evento_especial_rule(A, E, B) :-
    event(A, E, B),
    restricted_obj(A),
    restricted_obj(B),
    member(E, [association, negative_correlation, inhibit, inhibition, positive_correlation, bind, cause, stimulate, stimulation, prevent, prevention]).

final_especial_rule(A, E, B) :-
    event(A, E, B),
    restricted_obj(A),
    restricted_obj(B),
    member(E, [association, negative_correlation, inhibit, inhibition, positive_correlation, bind, cause, stimulate, stimulation, prevent, prevention]).

dump_list(File, List) :-
    open(File, write, S, [encoding(utf8)]),
    json_write(S, List, [width(0)]),
    close(S).

run :-
    findall([A, E, B], inicio_rule(A, E, B), Inicios),
    dump_list('{inicios_file}', Inicios),
    findall([A, E, B], final_rule(A, E, B), Finales),
    dump_list('{finales_file}', Finales),
    findall([A, E, B], intermedios_rule(A, E, B), Intermedios),
    dump_list('{intermedios_file}', Intermedios),
    findall([A, E, B], evento_especial_rule(A, E, B), EvEsp),
    dump_list('{ev_esp_file}', EvEsp),
    findall([A, E, B], final_especial_rule(A, E, B), FinEsp),
    dump_list('{fin_esp_file}', FinEsp),
    halt.

:- initialization(run, main).
""";

        return runnerTemplate
                .replace("{obj_file}", normalizePath(objFile.toString()))
                .replace("{kb_file}", normalizePath(kbFile.toString()))
                .replace("{start_first_roles}", buildStartRoleDisjunction(input.getStartFirstRoles(), "A", "ligand"))
                .replace("{start_second_roles}", buildStartRoleDisjunction(input.getStartSecondRoles(), "B", "protein"))
                .replace("{intermediate_first_roles}", buildStartRoleDisjunction(input.getIntermediateFirstRoles(), "A", "protein"))
                .replace("{intermediate_second_roles}", buildStartRoleDisjunction(input.getIntermediateSecondRoles(), "B", "protein"))
                .replace("{end_first_roles}", buildStartRoleDisjunction(input.getEndFirstRoles(), "A", "protein"))
                .replace("{end_second_roles}", buildStartRoleDisjunction(input.getEndSecondRoles(), "B", "protein"))
                .replace("{closing_filter}", closingFilter)
                .replace("{inicios_file}", normalizePath(iniciosFile.toString()))
                .replace("{finales_file}", normalizePath(finalesFile.toString()))
                .replace("{intermedios_file}", normalizePath(intermediosFile.toString()))
                .replace("{ev_esp_file}", normalizePath(evEspFile.toString()))
                .replace("{fin_esp_file}", normalizePath(finEspFile.toString()));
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

    private void runPrologEventExtraction(Path legacyDir, Path outputDir) throws Exception {
        Path objFile = legacyDir.resolve("pathwaysObjects.pl");
        Path kbFile = legacyDir.resolve("kBase_optimized.pl");

        String runnerTemplate = """
:- style_check(-discontiguous).
:- use_module(library(http/json)).
:- consult('{obj_file}').
:- consult('{kb_file}').

restrictions_start_ligand(A, B) :-
    ligand(A),
    protein(B),
    A \\= B.

inicio_rule(A, E, B, L) :-
    member(A, L),
    member(B, L),
    event(A, E, B),
    member(E, [association, bind]),
    restrictions_start_ligand(A, B).

final_rule(A, E, B, L) :-
    member(A, L),
    member(B, L),
    event(A, E, B),
    member(E, [association, negative_correlation, inhibit, inhibition, positive_correlation, bind, cause, stimulate, stimulation, prevent, prevention]),
    protein(A),
    protein(B),
    A \\= B.

intermedios_rule(A, E, B, L) :-
    member(A, L),
    member(B, L),
    event(A, E, B),
    member(E, [association]),
    protein(A),
    protein(B),
    A \\= B.

evento_especial_rule(A, E, B, L) :-
    member(A, L),
    member(B, L),
    event(A, E, B),
    member(E, [association, negative_correlation, inhibit, inhibition, positive_correlation, bind, cause, stimulate, stimulation, prevent, prevention]).

final_especial_rule(A, E, B, L) :-
    member(A, L),
    member(B, L),
    event(A, E, B),
    member(E, [association, negative_correlation, inhibit, inhibition, positive_correlation, bind, cause, stimulate, stimulation, prevent, prevention]).

dump_list(File, List) :-
    open(File, write, S, [encoding(utf8)]),
    json_write(S, List, [width(0)]),
    close(S).

run :-
    L = ['IFNA1', 'IRF1', 'IRF3', 'IRF7', 'IRF9', 'N', 'S', 'TLR2', 'TLR3', 'TLR4', 'TLR5', 'TLR7', 'TLR8', 'TLR9'],
    findall([A, E, B], inicio_rule(A, E, B, L), Inicios),
    dump_list('{inicios_file}', Inicios),
    findall([A, E, B], final_rule(A, E, B, L), Finales),
    dump_list('{finales_file}', Finales),
    findall([A, E, B], intermedios_rule(A, E, B, L), Intermedios),
    dump_list('{intermedios_file}', Intermedios),
    findall([A, E, B], evento_especial_rule(A, E, B, L), EvEsp),
    dump_list('{ev_esp_file}', EvEsp),
    findall([A, E, B], final_especial_rule(A, E, B, L), FinEsp),
    dump_list('{fin_esp_file}', FinEsp),
    halt.

:- initialization(run, main).
""";

        String runnerContent = runnerTemplate
                .replace("{obj_file}", normalizePath(objFile.toString()))
                .replace("{kb_file}", normalizePath(kbFile.toString()))
                .replace("{inicios_file}", normalizePath(outputDir.resolve("inicios.json").toString()))
                .replace("{finales_file}", normalizePath(outputDir.resolve("finales.json").toString()))
                .replace("{intermedios_file}", normalizePath(outputDir.resolve("intermedios.json").toString()))
                .replace("{ev_esp_file}", normalizePath(outputDir.resolve("evento_especial.json").toString()))
                .replace("{fin_esp_file}", normalizePath(outputDir.resolve("final_especial.json").toString()));

        Path runnerFile = outputDir.resolve("dump_runner.pl");
        Files.writeString(runnerFile, runnerContent);
        runProcess(timeoutSeconds, "swipl", "-q", "-s", normalizePath(runnerFile.toString()));
    }

    private static Map<String, List<String>> indexSpecialEvents(List<String> events) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (String ev : events) {
            String[] parts = ev.split(",");
            map.computeIfAbsent(parts[0] + "->" + parts[2], k -> new ArrayList<>()).add(parts[1]);
        }
        return map;
    }

    private void collectShortLegacyPathways(
            List<String> objEnlace,
            List<String> objCierre,
            Map<String, List<String>> eventoEspecialMap,
            Map<String, List<String>> finalEspecialMap,
            List<String> listaInicio,
            List<String> generatedPathways,
            List<List<String>> generatedObjects) {
        for (String e : objEnlace) {
            for (String f : objCierre) {
                for (String evento : eventoEspecialMap.getOrDefault(e + "->" + f, Collections.emptyList())) {
                    String fin = e + "," + evento + "," + f;
                    String[] sep = fin.split(",");
                    String classified = classifyEvent(sep[1]);
                    if ("interact".equals(sep[1]) || "bind".equals(sep[1]) || "regulate".equals(classified) || "inhibit".equals(classified)) {
                        for (String i : listaInicio) {
                            String[] sep1 = i.split(",");
                            if (e.equals(sep1[2]) && !f.equals(sep1[0])) {
                                String patron = i + ";" + fin;
                                generatedPathways.add(patron);
                                generatedObjects.add(listObjectsPatron(patron));
                            }
                        }
                    }
                    for (String inEv : listaInicio) {
                        String[] sep1 = inEv.split(",");
                        for (String c : objCierre) {
                            for (String fe : finalEspecialMap.getOrDefault(sep1[0] + "->" + c, Collections.emptyList())) {
                                String feClassified = classifyEvent(fe);
                                if (e.equals(sep1[2]) && sep[2].equals(c) && ("regulate".equals(feClassified) || "inhibit".equals(feClassified))) {
                                    String eFin = sep1[0] + "," + fe + "," + c;
                                    String patron = inEv + ";" + fin;
                                    List<String> objs = new ArrayList<>(listObjectsPatron(patron));
                                    patron += ";" + eFin;
                                    objs.addAll(listObjectsPatron(eFin));
                                    generatedPathways.add(patron);
                                    generatedObjects.add(objs);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private void writeLegacyOutputFile(Path outFile, List<String> uniquePathways, List<List<String>> uniqueObjects) throws IOException {
        StringBuilder sb = new StringBuilder(uniquePathways.size() * 128);
        for (int i = 0; i < uniquePathways.size(); i++) {
            sb.append("\n\n").append(uniquePathways.get(i)).append("\n[");
            List<String> objs = uniqueObjects.get(i);
            for (int j = 0; j < objs.size(); j++) {
                if (j > 0) sb.append(", ");
                sb.append(objs.get(j));
            }
            sb.append("]\n");
        }
        Files.writeString(outFile, sb.toString());
    }

    private void intermediosDFSLegacy(
            List<String> enlista,
            String objini,
            String patron,
            int maxDepth,
            List<String> cierreList,
            Map<String, List<String>> intermediosMap,
            List<String> ftList,
            List<String> listaInicio,
            List<String> listaFin,
            List<String> objC,
            List<String> generatedPathways,
            List<List<String>> generatedObjects) {
        List<String> lista = new ArrayList<>(enlista);
        lista.add(objini);

        for (String even : intermediosMap.getOrDefault(objini, Collections.emptyList())) {
            String dest = even.split(",")[2];
            List<String> cierre = new ArrayList<>();
            for (String x : cierreList) {
                if (!x.equals(dest)) {
                    cierre.add(x);
                }
            }
            for (String factorT : ftList) {
                if (dest.equals(factorT) && !lista.contains(dest) && !cierre.isEmpty()) {
                    List<String> listaAux = new ArrayList<>(lista);
                    listaAux.add(dest);
                    encadenarPatronLegacy(patron + ";" + even, listaAux, listaInicio, listaFin, objC, generatedPathways, generatedObjects);
                }
            }
            if (!lista.contains(dest) && !cierre.isEmpty() && maxDepth < 10) {
                intermediosDFSLegacy(lista, dest, patron + ";" + even, maxDepth + 1, cierre,
                        intermediosMap, ftList, listaInicio, listaFin, objC, generatedPathways, generatedObjects);
            }
        }
    }

    private void encadenarPatronLegacy(
            String patron,
            List<String> enlista,
            List<String> listaInicio,
            List<String> listaFin,
            List<String> objC,
            List<String> generatedPathways,
            List<List<String>> generatedObjects) {
        String[] sep = patron.split(",");
        String primero = sep[0].replace(";", "");
        String ultimo = sep[sep.length - 1];

        List<String> patrones = new ArrayList<>();
        for (String objin : listaInicio) {
            String[] sep1 = objin.split(",");
            if (primero.equals(sep1[2]) && !enlista.contains(sep1[0])) {
                String pataux = objin + patron;
                if (!patrones.contains(pataux)) {
                    patrones.add(pataux);
                }
            }
        }
        for (String p : patrones) {
            for (String fin : listaFin) {
                if (ultimo.equals(fin.split(",")[0])) {
                    String patronF = p + ";" + fin;
                    List<String> objs = listObjectsPatron(patronF);
                    String lastObj = objs.get(objs.size() - 1);
                    if (objC.contains(lastObj)) {
                        generatedPathways.add(patronF);
                        generatedObjects.add(objs);
                    }
                }
            }
        }
    }

    private static String classifyEvent(String rel) {
        if ("cause".equals(rel) || "positive_correlation".equals(rel)) return "positive_correlation";
        if ("inhibition".equals(rel) || "negative_correlation".equals(rel)) return "negative_correlation";
        return rel;
    }

    private static List<String> listObjectsPatron(String patron) {
        List<String> res = new ArrayList<>();
        for (String ev : patron.split(";")) {
            if (ev.isBlank()) continue;
            String first = eventSource(ev);
            String second = eventDest(ev);
            if (!res.contains(first)) res.add(first);
            if (!res.contains(second)) res.add(second);
        }
        return res;
    }

    private static String eventSource(String ev) {
        int idx = ev.indexOf("',");
        return idx >= 0 ? ev.substring(0, idx + 1) : ev.split(",")[0];
    }

    private static String eventDest(String ev) {
        int idx = ev.lastIndexOf(",'");
        return idx >= 0 ? ev.substring(idx + 1) : ev.split(",")[2];
    }

    private Path getLegacyDir() {
        Path legacyDir = Paths.get("src/main/resources/legacy").toAbsolutePath();
        if (!Files.exists(legacyDir)) {
            legacyDir = Paths.get("target/classes/legacy").toAbsolutePath();
        }
        return legacyDir;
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
