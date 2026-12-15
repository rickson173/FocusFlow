package io.github.dcckaue.focusflow;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Properties;

/** Presentation-only dictionary. DEV can reload the source resource on the next view refresh. */
final class UiLanguage {
    private UiLanguage() {}
    private static final String RESOURCE = "/i18n/en_US.properties";
    private static final Path DEV = Path.of("src", "main", "resources", "i18n", "en_US.properties");
    private static final Properties BASE = loadBundled();
    private static Properties current = BASE;
    private static long nextCheck;
    private static byte[] lastBytes;
    private static long revision;
    private static Properties loadBundled() {
        Properties p = new Properties();
        try (InputStream in = UiLanguage.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IOException("Missing " + RESOURCE);
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("FocusFlow dictionary: " + e.getMessage());
        }
        return p;
    }
    private static synchronized Properties dictionary() {
        long now = System.nanoTime();
        if (now - nextCheck < 0) return current;
        nextCheck = now + 1_000_000_000L;
        if (!GitHubUpdates.development()) return BASE;
        try {
            if (!Files.isRegularFile(DEV)) {
                if (lastBytes != null) { current = BASE; lastBytes = null; revision++; }
                return current;
            }
            byte[] bytes = Files.readAllBytes(DEV);
            if (!java.util.Arrays.equals(bytes, lastBytes)) {
                Properties replacement = new Properties(BASE);
                try (Reader reader = new InputStreamReader(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8)) { replacement.load(reader); }
                current = replacement; lastBytes = bytes; revision++;
            }
        } catch (IOException | IllegalArgumentException e) { System.err.println("FocusFlow dictionary reload: " + e.getMessage()); }
        return current;
    }
    static synchronized long developmentRevision() { dictionary(); return revision; }
    static String text(String value, boolean english) {
        return english && value != null ? dictionary().getProperty(value, value) : value;
    }
}
