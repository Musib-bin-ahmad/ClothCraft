package com.clothcraft.ai;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Free image generation with Pollinations.ai (open-source, runs the Flux model).
 * Without a key it uses the public endpoint
 * <pre>GET https://image.pollinations.ai/prompt/{prompt}?width=1024&amp;height=1024&amp;model=flux&amp;nologo=true&amp;seed=n</pre>
 * which needs no sign-up (about one picture every 15 seconds). With a free key from
 * enter.pollinations.ai it uses gen.pollinations.ai with an "Authorization: Bearer" header.
 */
public class PollinationsImageGenerator implements ImageGenerator {

    public static final String FREE_ENDPOINT = "https://image.pollinations.ai/prompt/";
    public static final String KEY_ENDPOINT = "https://gen.pollinations.ai/image/";
    public static final String KEY_PAGE = "https://enter.pollinations.ai";
    public static final String DEFAULT_MODEL = "flux";
    public static final List<String> MODELS = List.of("flux", "turbo", "gptimage", "kontext");
    /** Long prompts make very long web addresses; the service cuts them anyway. */
    static final int MAX_PROMPT = 900;

    private final String apiKey;
    private final String model;
    private final String endpoint;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    /**
     * @param apiKey   optional (empty = anonymous free use)
     * @param model    null for flux
     * @param endpoint null for the default address (depends on whether a key is given)
     */
    public PollinationsImageGenerator(String apiKey, String model, String endpoint) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null || model.isBlank() ? DEFAULT_MODEL : model.trim();
        String e = endpoint == null || endpoint.isBlank()
                ? (this.apiKey.isEmpty() ? FREE_ENDPOINT : KEY_ENDPOINT) : endpoint.trim();
        this.endpoint = e.endsWith("/") ? e : e + "/";
    }

    /** The full address that is requested for a prompt. */
    String urlFor(String prompt, long seed) {
        String p = prompt.replaceAll("\\s+", " ").trim();
        if (p.length() > MAX_PROMPT) {
            p = p.substring(0, MAX_PROMPT);
        }
        String encoded = URLEncoder.encode(p, StandardCharsets.UTF_8).replace("+", "%20");
        return endpoint + encoded + "?width=1024&height=1024&model=" + URLEncoder.encode(model, StandardCharsets.UTF_8)
                + "&nologo=true&enhance=false&safe=true&seed=" + seed;
    }

    @Override
    public BufferedImage generate(String prompt) throws GenerationException {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(urlFor(prompt, ThreadLocalRandom.current().nextInt(1, 1_000_000))))
                .timeout(Duration.ofSeconds(150))
                .header("Accept", "image/*")
                .GET();
        if (!apiKey.isEmpty()) {
            b.header("Authorization", "Bearer " + apiKey);
        }
        HttpResponse<byte[]> response;
        try {
            response = client.send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new GenerationException(GenerationException.Reason.NETWORK,
                    "Could not reach the free image service. Check your internet connection.", String.valueOf(e.getMessage()), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GenerationException("The request was cancelled.", e);
        }
        int status = response.statusCode();
        String text = new String(response.body(), StandardCharsets.UTF_8);
        if (status != 200) {
            throw explain(status, text);
        }
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(response.body()));
            if (image == null) {
                throw new GenerationException(GenerationException.Reason.OTHER,
                        "The free image service sent something that is not a picture. Try again.", shorten(text));
            }
            return image;
        } catch (IOException e) {
            throw new GenerationException("The picture could not be read.", e);
        }
    }

    static GenerationException explain(int status, String body) {
        String details = "HTTP " + status + ": " + shorten(body);
        if (status == 429) {
            return new GenerationException(GenerationException.Reason.TOO_MANY,
                    "The free service allows about one picture every 15 seconds. Wait a moment and try again.", details);
        }
        if (status == 401 || status == 402 || status == 403) {
            return new GenerationException(GenerationException.Reason.BAD_KEY,
                    "The free service wants a key now. Get one free at enter.pollinations.ai and paste it in AI settings.",
                    details);
        }
        if (status == 400 && body.toLowerCase().contains("safe")) {
            return new GenerationException(GenerationException.Reason.REFUSED,
                    "The AI refused this description. Try different words.", details);
        }
        return new GenerationException(GenerationException.Reason.OTHER,
                "The free image service is busy (HTTP " + status + "). Try again in a minute.", details);
    }

    private static String shorten(String s) {
        return s == null ? "" : s.length() > 300 ? s.substring(0, 300) + "…" : s;
    }
}
