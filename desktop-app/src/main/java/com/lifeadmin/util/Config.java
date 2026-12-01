package com.lifeadmin.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Settings read from {@code config.properties}. That file holds private
 * values (SMTP app password, starting passwords for authority accounts), so
 * it is git-ignored; {@code config.example.properties} shows every key.
 *
 * <p>The file is looked for in this order: the path given with
 * {@code -Dlifeadmin.config=...}, the current folder, then the data folder
 * ({@code ~/.lifeadmin}). If none exists, safe defaults are used.
 */
public final class Config {

    public static final String FILE_NAME = "config.properties";

    private final Properties props;
    private final Path dataHome;
    private final Path source;

    private Config(Properties props, Path dataHome, Path source) {
        this.props = props;
        this.dataHome = dataHome;
        this.source = source;
    }

    /** Loads the config file from the usual places, or defaults if there is none. */
    public static Config load(Path dataHome) {
        List<Path> candidates = new ArrayList<>();
        String explicit = System.getProperty("lifeadmin.config");
        if (explicit != null) {
            candidates.add(Path.of(explicit));
        }
        candidates.add(Path.of(FILE_NAME));
        candidates.add(dataHome.resolve(FILE_NAME));
        for (Path p : candidates) {
            if (Files.isRegularFile(p)) {
                return fromFile(p, dataHome);
            }
        }
        return new Config(new Properties(), dataHome, null);
    }

    public static Config fromFile(Path file, Path dataHome) {
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            p.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + file, e);
        }
        return new Config(p, dataHome, file);
    }

    /** Config built in code, for tests. */
    public static Config of(Properties props, Path dataHome) {
        return new Config(props, dataHome, null);
    }

    /** The file the settings came from, or null when running on defaults. */
    public Path source() {
        return source;
    }

    public String get(String key, String defaultValue) {
        String v = props.getProperty(key);
        return (v == null || v.isBlank()) ? defaultValue : v.trim();
    }

    public int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(get(key, String.valueOf(defaultValue)));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    // ------------------------------------------------------------ typed settings

    /** JDBC URL. Defaults to a SQLite file in the data folder. */
    public String dbUrl() {
        return get("db.url", "jdbc:sqlite:" + dataHome.resolve("lifeadmin.db").toAbsolutePath());
    }

    /** Only needed for a database server; SQLite has no user or password. */
    public String dbUser() {
        return get("db.user", "");
    }

    public String dbPassword() {
        return get("db.password", "");
    }

    /** Students must sign up with an email on this domain, e.g. "thapar.edu". */
    public String collegeDomain() {
        return get("college.email.domain", "thapar.edu").toLowerCase().replaceFirst("^@", "");
    }

    /** Authority accounts to create on first run: authority.1.email / .password / .name, authority.2..., */
    public List<SeedAccount> authoritySeeds() {
        List<SeedAccount> seeds = new ArrayList<>();
        for (int i = 1; i <= 20; i++) {
            String email = get("authority." + i + ".email", null);
            String password = get("authority." + i + ".password", null);
            if (email == null || password == null) {
                continue;
            }
            seeds.add(new SeedAccount(email, password, get("authority." + i + ".name", email)));
        }
        return seeds;
    }

    /** An account to create on first run. */
    public record SeedAccount(String email, String password, String name) {
        @Override
        public String toString() {
            return "SeedAccount[" + email + "]"; // never print the password
        }
    }
}
