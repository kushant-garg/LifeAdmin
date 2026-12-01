package com.lifeadmin.util;

import com.lifeadmin.service.ValidationException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;

/**
 * Checks an uploaded file before it is stored: allowed type, real contents
 * (the first bytes must match the type, so a renamed .exe is rejected) and
 * size limit.
 */
public final class FileCheck {

    /** File types LifeAdmin accepts for identity uploads. */
    public enum Kind {
        PNG("png", new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A}),
        JPG("jpg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
        PDF("pdf", new byte[]{'%', 'P', 'D', 'F', '-'});

        private final String extension;
        private final byte[] magic;

        Kind(String extension, byte[] magic) {
            this.extension = extension;
            this.magic = magic;
        }

        /** Extension used for the stored copy. */
        public String extension() {
            return extension;
        }

        public boolean isImage() {
            return this != PDF;
        }
    }

    public static final long MAX_BYTES = 5L * 1024 * 1024;

    private FileCheck() {
    }

    /**
     * Returns the file's real type, or throws ValidationException with a
     * message for the user.
     *
     * @param allowed which kinds are allowed here (e.g. photos: PNG and JPG only)
     */
    public static Kind check(Path file, Set<Kind> allowed) {
        if (file == null || !Files.isRegularFile(file)) {
            throw new ValidationException("That file can't be found.");
        }
        String names = allowed.stream().map(k -> k.name()).sorted().reduce((a, b) -> a + ", " + b).orElse("");
        Kind byName = kindFromName(file);
        if (byName == null || !allowed.contains(byName)) {
            throw new ValidationException("Use a " + names + " file.");
        }
        long size;
        try {
            size = Files.size(file);
        } catch (IOException e) {
            throw new ValidationException("That file can't be read.");
        }
        if (size == 0) {
            throw new ValidationException("That file is empty.");
        }
        if (size > MAX_BYTES) {
            throw new ValidationException(String.format("That file is %.1f MB. The limit is 5 MB.", size / 1024.0 / 1024.0));
        }
        Kind byContent = kindFromContent(file);
        if (byContent != byName) {
            throw new ValidationException("That file isn't really a " + byName.name()
                    + ". Upload the original photo or scan.");
        }
        return byContent;
    }

    static Kind kindFromName(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".png")) {
            return Kind.PNG;
        }
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) {
            return Kind.JPG;
        }
        if (name.endsWith(".pdf")) {
            return Kind.PDF;
        }
        return null;
    }

    /** Reads the first bytes ("magic number") to find the real type. */
    static Kind kindFromContent(Path file) {
        byte[] head = new byte[8];
        int n;
        try (InputStream in = Files.newInputStream(file)) {
            n = in.readNBytes(head, 0, head.length);
        } catch (IOException e) {
            return null;
        }
        for (Kind k : Kind.values()) {
            if (n >= k.magic.length && Arrays.equals(Arrays.copyOf(head, k.magic.length), k.magic)) {
                return k;
            }
        }
        return null;
    }
}
