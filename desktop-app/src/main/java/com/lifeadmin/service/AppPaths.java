package com.lifeadmin.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Where LifeAdmin keeps its data: {@code <user home>/.lifeadmin} by default,
 * or the folder given with {@code -Dlifeadmin.home=...}.
 */
public record AppPaths(Path home) {

    public static AppPaths fromSystem() {
        String override = System.getProperty("lifeadmin.home");
        Path home = override != null ? Path.of(override) : Path.of(System.getProperty("user.home"), ".lifeadmin");
        AppPaths paths = new AppPaths(home);
        paths.createFolders();
        return paths;
    }

    public Path database() {
        return home.resolve("lifeadmin.db");
    }

    public Path documents() {
        return home.resolve("documents");
    }

    public Path tessdata() {
        return home.resolve("tessdata");
    }

    /** Private identity uploads (photos, ID cards), one sub-folder per student. */
    public Path uploads() {
        return home.resolve("uploads");
    }

    public void createFolders() {
        try {
            Files.createDirectories(documents());
            Files.createDirectories(uploads());
            Files.createDirectories(tessdata());
        } catch (IOException e) {
            throw new UncheckedIOException("Could not create " + home, e);
        }
    }
}
