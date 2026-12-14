package com.clothcraft.ai;

/** The image services ClothCraft can use. */
public enum AiProvider {
    FREE("Pollinations (Flux) – free account key"),
    GEMINI("Google Gemini (Nano Banana) – needs a paid key");

    private final String label;

    AiProvider(String label) {
        this.label = label;
    }

    public static AiProvider parse(String name) {
        for (AiProvider p : values()) {
            if (p.name().equalsIgnoreCase(name == null ? "" : name.trim())) {
                return p;
            }
        }
        return FREE;
    }

    @Override
    public String toString() {
        return label;
    }
}
