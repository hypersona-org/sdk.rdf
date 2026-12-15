package org.hypersona.sdk.rdf.generator.gradle;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/** Clears the generator's own output directories, and nothing else. Kept free of the Gradle API so it is unit-tested. */
final class GeneratedOutputs {

    private GeneratedOutputs() {
    }

    /** Clears each directory that is set; the JSON Schema directory may be unset. */
    static void clearAll(Path buildDir, Path... dirs) throws IOException {
        for (var dir : Stream.of(dirs).filter(Objects::nonNull).distinct().toList()) {
            clearIfGenerated(dir, buildDir);
        }
    }

    /**
     * Empties an output directory before generating, so a shape removed from the ontology leaves no interface,
     * context or schema behind. Only a strict subdirectory of the build directory is cleared, compared by real
     * location so a symbolic link on the way cannot lead outside it: the build directory itself and a directory that
     * points into the sources keep their files.
     */
    static void clearIfGenerated(Path dir, Path buildDir) throws IOException {
        if (!Files.isDirectory(dir) || !Files.isDirectory(buildDir)) {
            return;
        }
        var target = dir.toRealPath();
        var build = buildDir.toRealPath();
        if (target.equals(build) || !target.startsWith(build)) {
            return;
        }
        List<Path> contents;
        try (Stream<Path> walk = Files.walk(target)) {
            contents = walk.filter(path -> !path.equals(target)).sorted(Comparator.reverseOrder()).toList();
        }
        for (var path : contents) {
            Files.delete(path);
        }
    }
}
