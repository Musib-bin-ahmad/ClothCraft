package com.clothcraft.ai;

import com.clothcraft.persistence.AppSettings;

/** Creates the image generator the user chose in AI settings. */
public final class ImageGenerators {

    private ImageGenerators() {
    }

    public static AiProvider provider(AppSettings settings) {
        return AiProvider.parse(settings.getProvider());
    }

    public static ImageGenerator create(AppSettings settings) {
        return switch (provider(settings)) {
            case GEMINI -> new GeminiImageGenerator(settings.getApiKey(), settings.getModel(), settings.getEndpoint());
            case FREE -> new PollinationsImageGenerator(settings.getFreeApiKey(), settings.getFreeModel(),
                    settings.getFreeEndpoint());
        };
    }
}
