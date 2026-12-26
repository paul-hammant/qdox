package com.thoughtworks.qdox;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import com.thoughtworks.qdox.model.JavaModule;
import com.thoughtworks.qdox.model.JavaPackage;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests for packages referenced by module directives.
 */
public class Issue300Test {

    @Test
    public void exportedPackageExposesClasses(@TempDir Path directory) throws IOException {
        JavaModule module = buildModule(directory, "exports p;");

        JavaPackage pkg = module.getDescriptor().getExports().iterator().next().getSource();

        assertPackageContainsClass(pkg);
    }

    @Test
    public void openedPackageExposesClasses(@TempDir Path directory) throws IOException {
        JavaModule module = buildModule(directory, "opens p;");

        JavaPackage pkg = module.getDescriptor().getOpens().iterator().next().getSource();

        assertPackageContainsClass(pkg);
    }

    private static JavaModule buildModule(Path directory, String directive) throws IOException {
        Files.writeString(directory.resolve("module-info.java"), "module m { " + directive + " }",
                StandardCharsets.UTF_8);
        Path packageDirectory = Files.createDirectory(directory.resolve("p"));
        Files.writeString(packageDirectory.resolve("C.java"), "package p; public class C {}",
                StandardCharsets.UTF_8);

        return new JavaProjectBuilder().addSourceFolder(directory.toFile());
    }

    private static void assertPackageContainsClass(JavaPackage pkg) {
        Assertions.assertEquals("p", pkg.getName());
        Assertions.assertEquals(1, pkg.getClasses().size());
        Assertions.assertEquals("p.C", pkg.getClasses().iterator().next().getFullyQualifiedName());
    }
}