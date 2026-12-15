package org.hypersona.sdk.rdf.generator.gradle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GeneratedOutputsTest {

    @TempDir
    Path project;

    Path build;

    @BeforeEach
    void setUp() throws IOException {
        build = Files.createDirectories(project.resolve("build"));
    }

    @Test
    void emptiesARealSubdirectoryAndKeepsIt() throws IOException {
        var out = Files.createDirectories(build.resolve("generated/sources/rdf"));
        var stale = Files.createDirectories(out.resolve("org/example")).resolve("Old.java");
        Files.writeString(stale, "stale");

        GeneratedOutputs.clearIfGenerated(out, build);

        assertThat(out).isEmptyDirectory();
    }

    @Test
    void keepsADirectoryOutsideTheBuildDirectory() throws IOException {
        var src = Files.createDirectories(project.resolve("src/main/java"));
        var file = Files.writeString(src.resolve("Keep.java"), "keep");

        GeneratedOutputs.clearIfGenerated(src, build);

        assertThat(file).exists();
    }

    @Test
    void keepsTheBuildDirectoryItself() throws IOException {
        var file = Files.writeString(build.resolve("other-task-output.txt"), "keep");

        GeneratedOutputs.clearIfGenerated(build, build);
        GeneratedOutputs.clearIfGenerated(build.resolve("generated/.."), build);

        assertThat(file).exists();
    }

    @Test
    void keepsADirectoryThatClimbsOutWithDotDot() throws IOException {
        var src = Files.createDirectories(project.resolve("src"));
        var file = Files.writeString(src.resolve("Keep.java"), "keep");

        GeneratedOutputs.clearIfGenerated(build.resolve("../src"), build);

        assertThat(file).exists();
    }

    @Test
    void keepsADirectoryReachedThroughASymlinkedParent() throws IOException {
        var outside = Files.createDirectories(project.resolve("outside/sources/rdf"));
        var file = Files.writeString(outside.resolve("Keep.java"), "keep");
        var link = build.resolve("generated");
        try {
            Files.createSymbolicLink(link, project.resolve("outside"));
        } catch (UnsupportedOperationException | IOException _) {
            assumeTrue(false, "symbolic links are not allowed here");
        }

        GeneratedOutputs.clearIfGenerated(link.resolve("sources/rdf"), build);

        assertThat(file).exists();
    }

    @Test
    void comparesRealLocationsWhenTheBuildDirectoryIsALink() throws IOException {
        var real = Files.createDirectories(project.resolve("real-build/generated/rdf"));
        var file = Files.writeString(real.resolve("Old.java"), "stale");
        var linkedBuild = project.resolve("linked-build");
        try {
            Files.createSymbolicLink(linkedBuild, project.resolve("real-build"));
        } catch (UnsupportedOperationException | IOException _) {
            assumeTrue(false, "symbolic links are not allowed here");
        }

        GeneratedOutputs.clearIfGenerated(real, linkedBuild);

        assertThat(file).doesNotExist();
        assertThat(real).isEmptyDirectory();
    }

    @Test
    void keepsEverythingWhenTheBuildDirectoryIsMissing() throws IOException {
        var out = Files.createDirectories(project.resolve("elsewhere/generated"));
        var file = Files.writeString(out.resolve("Keep.java"), "keep");

        GeneratedOutputs.clearIfGenerated(out, project.resolve("no-build"));

        assertThat(file).exists();
    }

    @Test
    void clearAllSkipsAnUnsetDirectory() throws IOException {
        var out = Files.createDirectories(build.resolve("generated/sources/rdf"));
        Files.writeString(out.resolve("Old.java"), "stale");

        GeneratedOutputs.clearAll(build, out, out, null);

        assertThat(out).isEmptyDirectory();
    }

    @Test
    void ignoresAMissingDirectory() throws IOException {
        GeneratedOutputs.clearIfGenerated(build.resolve("not-yet"), build);

        assertThat(build.resolve("not-yet")).doesNotExist();
    }
}
