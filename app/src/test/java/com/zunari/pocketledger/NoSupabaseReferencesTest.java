package com.zunari.pocketledger;

import static org.junit.Assert.assertFalse;

import org.junit.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Verifies the repository contains no Supabase dependencies or references and no
 * obsolete {@code com.pocketledger} package identifiers in code, build scripts,
 * workflows, or documentation.
 *
 * <p>{@code README.md} is intentionally excluded: it documents the package transition
 * (previous {@code com.pocketledger} installs do not transfer data automatically) and
 * states that Supabase is not used. The historical release audit under
 * {@code documentation/releases/} is also excluded because it records the prior v1.0.0
 * release as it was.
 */
public class NoSupabaseReferencesTest {

    // Unit tests run with the app module as the working directory.
    private static final List<Path> ROOT_FILES = List.of(
            new java.io.File("build.gradle").toPath().toAbsolutePath().normalize(),
            new java.io.File("../BUILD_INSTRUCTIONS.md").toPath().toAbsolutePath().normalize()
    );

    private static final List<Path> DIRECTORIES = List.of(
            java.nio.file.Paths.get("../.github/workflows"),
            java.nio.file.Paths.get("../scripts"),
            java.nio.file.Paths.get("src/main"),
            java.nio.file.Paths.get("src/test"),
            java.nio.file.Paths.get("src/androidTest"),
            java.nio.file.Paths.get("../docs")
    );

    @Test
    public void noSupabaseReferencesInCodeConfigurationOrDocs() throws IOException {
        assertNoMatches(ROOT_FILES, "(?i)supabase");
        for (Path directory : DIRECTORIES) {
            assertNoMatches(directory, "(?i)supabase");
        }
    }

    @Test
    public void noObsoletePackageReferences() throws IOException {
        assertNoMatches(ROOT_FILES, "com\\.pocketledger");
        for (Path directory : DIRECTORIES) {
            assertNoMatches(directory, "com\\.pocketledger");
        }
    }

    private void assertNoMatches(List<Path> files, String pattern) throws IOException {
        java.util.regex.Pattern regex = java.util.regex.Pattern.compile(pattern);
        for (Path file : files) {
            if (Files.isRegularFile(file)) {
                assertNoMatchesInFile(file, regex);
            }
        }
    }

    private void assertNoMatches(Path directory, String pattern) throws IOException {
        if (!Files.isDirectory(directory)) {
            return;
        }
        java.util.regex.Pattern regex = java.util.regex.Pattern.compile(pattern);
        try (Stream<Path> walk = Files.walk(directory)) {
            walk.filter(Files::isRegularFile)
                    .filter(file -> !file.getFileName().toString().endsWith("Test.java"))
                    // The historical audit report under documentation/research/
                    // legitimately discusses the prior Supabase integration.
                    .filter(file -> !file.toString().contains("documentation/research/"))
                    .forEach(file -> assertNoMatchesInFile(file, regex));
        }
    }

    private void assertNoMatchesInFile(Path file, java.util.regex.Pattern regex) {
        try {
            List<String> lines = Files.readAllLines(file);
            for (String line : lines) {
                assertFalse("Unexpected match in " + file + ": " + line,
                        regex.matcher(line).find());
            }
        } catch (IOException ignored) {
            // Binary or unreadable files are not source references.
        }
    }
}
