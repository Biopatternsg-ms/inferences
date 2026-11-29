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
package archtest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentationGovernanceTest {

    private static final Path USE_CASE_SRC_DIR = Paths.get("src/main/java/com/biopatternsg/application/usecase");
    private static final Path USE_CASE_DOCS_DIR = Paths.get(".agents/use_cases");
    private static final Path USE_CASE_README = USE_CASE_DOCS_DIR.resolve("README.md");
    private static final Path ARCHITECTURE_DOC = Paths.get(".agents/architecture.md");

    @Test
    @DisplayName("Every concrete UseCase must have a matching English doc and no orphaned docs may exist")
    void useCaseDocumentationParityTest() throws IOException {
        Set<String> useCaseNames = listFileStems(USE_CASE_SRC_DIR, "UseCase.java");
        assertFalse(useCaseNames.isEmpty(), "Expected at least one concrete *UseCase.java");

        Set<String> documentedNames = listDocumentedUseCases(USE_CASE_DOCS_DIR);

        for (String useCaseName : useCaseNames) {
            Path docFile = USE_CASE_DOCS_DIR.resolve(useCaseName + ".md");
            assertTrue(Files.exists(docFile), "Missing documentation file: " + docFile);
            assertFalse(Files.readString(docFile).isBlank(), "Documentation file is blank: " + docFile);
        }

        for (String docName : documentedNames) {
            assertTrue(useCaseNames.contains(docName),
                    "Orphaned documentation file without matching *UseCase.java: " + docName + ".md");
        }
    }

    @Test
    @DisplayName("Every documented UseCase must be linked in .agents/use_cases/README.md and .agents/architecture.md")
    void useCaseIndexAndArchitectureReferencesTest() throws IOException {
        assertTrue(Files.exists(USE_CASE_README), "Missing .agents/use_cases/README.md");
        assertTrue(Files.exists(ARCHITECTURE_DOC), "Missing .agents/architecture.md");

        String readmeContent = Files.readString(USE_CASE_README);
        String architectureContent = Files.readString(ARCHITECTURE_DOC);
        Set<String> useCaseNames = listFileStems(USE_CASE_SRC_DIR, "UseCase.java");

        for (String useCaseName : useCaseNames) {
            String docFileName = useCaseName + ".md";
            assertTrue(readmeContent.contains(docFileName),
                    ".agents/use_cases/README.md must reference " + docFileName);
            assertTrue(architectureContent.contains(docFileName),
                    ".agents/architecture.md must reference " + docFileName);
        }
    }

    private static Set<String> listFileStems(Path dir, String requiredSuffix) throws IOException {
        try (Stream<Path> stream = Files.list(dir)) {
            return stream
                    .filter(Files::isRegularFile)
                    .map(p -> p.getFileName().toString())
                    .filter(name -> name.endsWith(requiredSuffix))
                    .map(name -> name.substring(0, name.length() - ".java".length()))
                    .collect(Collectors.toSet());
        }
    }

    private static Set<String> listDocumentedUseCases(Path dir) throws IOException {
        try (Stream<Path> stream = Files.list(dir)) {
            return stream
                    .filter(Files::isRegularFile)
                    .map(p -> p.getFileName().toString())
                    .filter(name -> name.endsWith(".md") && !"README.md".equals(name))
                    .map(name -> name.substring(0, name.length() - ".md".length()))
                    .collect(Collectors.toSet());
        }
    }
}
