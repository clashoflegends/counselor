package gui.services;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Offline help content, packaged directly from the release's committed player changelog. */
public final class WhatsNewText {
    private WhatsNewText() { }
    public static String read() {
        try (var stream = WhatsNewText.class.getResourceAsStream("/docs/CHANGELOG.md")) {
            if (stream == null) throw new IllegalStateException("Bundled player changelog is missing");
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot read bundled player changelog", ex);
        }
    }
}
