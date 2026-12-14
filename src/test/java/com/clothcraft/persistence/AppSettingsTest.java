package com.clothcraft.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AppSettingsTest {

    @TempDir
    Path tempDir;

    @Test
    void settingsAreSavedAndLoaded() throws IOException {
        File file = tempDir.resolve("sub/settings.properties").toFile();
        AppSettings s = new AppSettings(file);
        s.setApiKey("  abc123  ");
        s.setModel("gemini-3-pro-image");
        s.save();

        AppSettings loaded = new AppSettings(file);
        assertEquals("abc123", loaded.getApiKey());
        assertEquals("gemini-3-pro-image", loaded.getModel());
        assertEquals("", loaded.getEndpoint());
    }
}
