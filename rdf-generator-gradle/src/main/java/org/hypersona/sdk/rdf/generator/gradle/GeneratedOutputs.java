package org.hypersona.sdk.rdf.generator.gradle;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

/** Clears the generator's own output directories, and nothing else. Kept free of the Gradle API so it is unit-tested. */
final class GeneratedOutputs {

    private GeneratedOutputs() {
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
        try (Stream<Path> walk = Files.walk(target)) {
            walk.sorted(Comparator.reverseOrder())
                    .filter(path -> !path.equals(target))
                    .forEach(path -> {
                        try {
                            Files.delete(path);
                        } catch (IOException e) {
                            throw new UncheckedIOException(e);
                        }
                    });
        }
    }
}
