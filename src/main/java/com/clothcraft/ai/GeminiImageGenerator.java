package com.clothcraft.ai;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.List;

/**
 * Generates images with Google's Gemini API ("Nano Banana" image models), using only
 * Java's built-in HTTP client. It sends
 * <pre>POST {endpoint}{model}:generateContent   (header x-goog-api-key)
 * {"contents":[{"parts":[{"text":"..."}]}],"generationConfig":{"responseModalities":["Image"]}}</pre>
 * and reads the base64 picture from candidates[0].content.parts[n].inline_data.data.
 * An API key can be created for free at https://aistudio.google.com/apikey .
 */
public class GeminiImageGenerator implements ImageGenerator {

    public static final String DEFAULT_ENDPOINT = "https://generativelanguage.googleapis.com/v1/models/";
    public static final String DEFAULT_MODEL = "gemini-3.1-flash-image";
    /** Image models of the Gemini API (Nano Banana 2, 2 Lite, Pro, 2.5). */
    public static final List<String> MODELS = List.of(
            "gemini-3.1-flash-image", "gemini-3.1-flash-lite-image", "gemini-3-pro-image", "gemini-2.5-flash-image");

    private final String apiKey;
    private final String model;
    private final String endpoint;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();

    public GeminiImageGenerator(String apiKey, String model, String endpoint) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null || model.isBlank() ? DEFAULT_MODEL : model.trim();
        String e = endpoint == null || endpoint.isBlank() ? DEFAULT_ENDPOINT : endpoint.trim();
        this.endpoint = e.endsWith("/") ? e : e + "/";
    }

    @Override
    public BufferedImage generate(String prompt) throws GenerationException {
        if (apiKey.isEmpty()) {
            throw new GenerationException(GenerationException.Reason.NO_KEY,
                    "No Gemini API key yet. Open AI settings and paste your key, or switch to the free generator.", null);
        }
        String body = "{\"contents\":[{\"parts\":[{\"text\":" + jsonString(prompt) + "}]}],"
                + "\"generationConfig\":{\"responseModalities\":[\"Image\"]}}";
        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint + model + ":generateContent"))
                .timeout(Duration.ofSeconds(150))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response;
        try {
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new GenerationException(GenerationException.Reason.NETWORK,
                    "Could not reach Google. Check your internet connection.", String.valueOf(e.getMessage()), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GenerationException("The request was cancelled.", e);
        }
        if (response.statusCode() != 200) {
            throw explain(response.statusCode(), response.body());
        }
        byte[] png = extractImage(response.body());
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
            if (image == null) {
                throw new GenerationException("The AI service sent data that is not a picture.");
            }
            return image;
        } catch (IOException e) {
            throw new GenerationException("The picture from the AI service could not be read.", e);
        }
    }

    /** Turns an error answer of the Gemini API into a short message the customer understands. */
    static GenerationException explain(int status, String body) {
        String message = extractError(body);
        String details = "HTTP " + status + ": " + (message == null ? body : message);
        String lower = details.toLowerCase();
        if (status == 429 && (lower.contains("limit: 0") || lower.contains("free_tier"))) {
            return new GenerationException(GenerationException.Reason.NO_QUOTA,
                    "Your Gemini key works, but Google gives no free quota for image models (limit 0). "
                            + "Turn on billing in Google AI Studio – or use the free generator.", details);
        }
        if (status == 429) {
            return new GenerationException(GenerationException.Reason.TOO_MANY,
                    "Too many requests right now. Wait a minute and try again.", details);
        }
        if (status == 401 || status == 403 || lower.contains("api key not valid") || lower.contains("api_key_invalid")) {
            return new GenerationException(GenerationException.Reason.BAD_KEY,
                    "Google did not accept the API key. Check it in AI settings.", details);
        }
        if (status == 400 && (lower.contains("safety") || lower.contains("blocked"))) {
            return new GenerationException(GenerationException.Reason.REFUSED,
                    "The AI refused this description. Try different words.", details);
        }
        if (status == 404) {
            return new GenerationException(GenerationException.Reason.OTHER,
                    "This image model is not available for your key. Pick another model in AI settings.", details);
        }
        return new GenerationException(GenerationException.Reason.OTHER,
                "The AI service had a problem (HTTP " + status + "). Try again later.", details);
    }

    // ------------------------------------------------------------------ tiny JSON helpers (no library needed)

    /** The bytes of the first image in a generateContent response. */
    static byte[] extractImage(String json) throws GenerationException {
        int at = json.indexOf("\"inline_data\"");
        if (at < 0) {
            at = json.indexOf("\"inlineData\"");
        }
        if (at >= 0) {
            int key = json.indexOf("\"data\"", at);
            if (key >= 0) {
                int quote = json.indexOf('"', json.indexOf(':', key) + 1);
                String base64 = readJsonString(json, quote);
                try {
                    return Base64.getMimeDecoder().decode(base64);
                } catch (IllegalArgumentException e) {
                    throw new GenerationException("The picture from the AI service is damaged.", e);
                }
            }
        }
        String text = valueOf(json, "\"text\"");
        if (text != null) {
            throw new GenerationException("The AI answered without a picture: " + shorten(text));
        }
        String reason = valueOf(json, "\"finishReason\"");
        throw new GenerationException("The AI did not return a picture" + (reason == null ? "." : " (" + reason + ")."));
    }

    /** The "message" of an error response, or null. */
    static String extractError(String json) {
        return json == null ? null : valueOf(json, "\"message\"");
    }

    private static String valueOf(String json, String key) {
        int k = json.indexOf(key);
        if (k < 0) {
            return null;
        }
        int colon = json.indexOf(':', k + key.length());
        int quote = json.indexOf('"', colon + 1);
        if (colon < 0 || quote < 0) {
            return null;
        }
        return readJsonString(json, quote);
    }

    /** Reads the JSON string that starts with the quote at position {@code quote}. */
    static String readJsonString(String json, int quote) {
        StringBuilder sb = new StringBuilder();
        for (int i = quote + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '"') {
                break;
            }
            if (c == '\\' && i + 1 < json.length()) {
                char n = json.charAt(++i);
                switch (n) {
                    case 'n' -> sb.append('\n');
                    case 't' -> sb.append('\t');
                    case 'r' -> sb.append('\r');
                    case 'u' -> {
                        if (i + 4 < json.length()) {
                            sb.append((char) Integer.parseInt(json.substring(i + 1, i + 5), 16));
                            i += 4;
                        }
                    }
                    default -> sb.append(n); // \" \\ \/
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** A Java string as a JSON string literal (with quotes and escapes). */
    static String jsonString(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }

    private static String shorten(String s) {
        return s.length() > 200 ? s.substring(0, 200) + "…" : s;
    }
}
