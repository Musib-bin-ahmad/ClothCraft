package com.clothcraft.persistence;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.util.Properties;

/**
 * Small user settings, kept in ~/.clothcraft/settings.properties (a plain text file):
 * which AI image service to use (free Pollinations by default, or Gemini), the keys,
 * models and API addresses. If no key is saved, the
 * environment variable GEMINI_API_KEY is used.
 * <p>
 * Note: the key is stored as plain text in the user's own home folder.
 */
public class AppSettings {

    private static final String KEY = "gemini.apiKey";
    private static final String MODEL = "gemini.model";
    private static final String ENDPOINT = "gemini.endpoint";
    private static final String PROVIDER = "ai.provider";
    private static final String FREE_KEY = "pollinations.apiKey";
    private static final String FREE_MODEL = "pollinations.model";
    private static final String FREE_ENDPOINT = "pollinations.endpoint";

    private final File file;
    private final Properties props = new Properties();

    public AppSettings(File file) {
        this.file = file;
        if (file.isFile()) {
            try (Reader r = new FileReader(file)) {
                props.load(r);
            } catch (IOException e) {
                // unreadable settings: start with defaults
            }
        }
    }

    public static AppSettings inUserHome() {
        return new AppSettings(new File(System.getProperty("user.home"),
                ".clothcraft" + File.separator + "settings.properties"));
    }

    public String getApiKey() {
        String key = props.getProperty(KEY, "").trim();
        if (key.isEmpty()) {
            String env = System.getenv("GEMINI_API_KEY");
            return env == null ? "" : env.trim();
        }
        return key;
    }

    public void setApiKey(String key) {
        props.setProperty(KEY, key == null ? "" : key.trim());
    }

    public String getModel() {
        return props.getProperty(MODEL, "");
    }

    public void setModel(String model) {
        props.setProperty(MODEL, model == null ? "" : model.trim());
    }

    public String getEndpoint() {
        return props.getProperty(ENDPOINT, "");
    }

    public void setEndpoint(String endpoint) {
        props.setProperty(ENDPOINT, endpoint == null ? "" : endpoint.trim());
    }

    /** "FREE" (Pollinations) unless Gemini was chosen. */
    public String getProvider() {
        return props.getProperty(PROVIDER, "FREE");
    }

    public void setProvider(String provider) {
        props.setProperty(PROVIDER, provider == null ? "FREE" : provider.trim());
    }

    public String getFreeApiKey() {
        return props.getProperty(FREE_KEY, "").trim();
    }

    public void setFreeApiKey(String key) {
        props.setProperty(FREE_KEY, key == null ? "" : key.trim());
    }

    public String getFreeModel() {
        return props.getProperty(FREE_MODEL, "");
    }

    public void setFreeModel(String model) {
        props.setProperty(FREE_MODEL, model == null ? "" : model.trim());
    }

    public String getFreeEndpoint() {
        return props.getProperty(FREE_ENDPOINT, "");
    }

    public void setFreeEndpoint(String endpoint) {
        props.setProperty(FREE_ENDPOINT, endpoint == null ? "" : endpoint.trim());
    }

    public void save() throws IOException {
        File parent = file.getAbsoluteFile().getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Cannot create " + parent);
        }
        try (Writer w = new FileWriter(file)) {
            props.store(w, "ClothCraft settings");
        }
    }
}
