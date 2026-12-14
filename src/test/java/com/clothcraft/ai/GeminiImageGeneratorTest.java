package com.clothcraft.ai;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class GeminiImageGeneratorTest {

    private static String png64() throws IOException {
        BufferedImage img = new BufferedImage(4, 3, BufferedImage.TYPE_INT_RGB);
        img.setRGB(1, 1, Color.RED.getRGB());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return Base64.getEncoder().encodeToString(out.toByteArray());
    }

    @Test
    void readsTheImageFromARestResponse() throws Exception {
        String b64 = png64();
        String json = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Here you go\"},"
                + "{\"inline_data\":{\"mime_type\":\"image/png\",\"data\":\"" + b64 + "\"}}]}}]}";
        assertArrayEquals(Base64.getDecoder().decode(b64), GeminiImageGenerator.extractImage(json));
    }

    @Test
    void alsoReadsCamelCase() throws Exception {
        String b64 = png64();
        String json = "{\"candidates\":[{\"content\":{\"parts\":[{\"inlineData\":{\"mimeType\":\"image/png\",\"data\":\"" + b64 + "\"}}]}}]}";
        assertEquals(Base64.getDecoder().decode(b64).length, GeminiImageGenerator.extractImage(json).length);
    }

    @Test
    void answerWithoutImageGivesAReadableError() {
        String json = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"I can't draw that.\"}]}}]}";
        GenerationException e = assertThrows(GenerationException.class, () -> GeminiImageGenerator.extractImage(json));
        assertTrue(e.getMessage().contains("I can't draw that."));
    }

    @Test
    void errorMessageIsFound() {
        assertEquals("API key not valid. Please pass a valid API key.",
                GeminiImageGenerator.extractError("{\"error\":{\"code\":400,\"message\":\"API key not valid. Please pass a valid API key.\",\"status\":\"INVALID_ARGUMENT\"}}"));
    }

    @Test
    void jsonStringsAreEscaped() {
        assertEquals("\"a \\\"b\\\" \\\\ c\\nd\"", GeminiImageGenerator.jsonString("a \"b\" \\ c\nd"));
        assertEquals("x\"y", GeminiImageGenerator.readJsonString("\"x\\\"y\"", 0));
    }

    @Test
    void missingKeyIsReportedWithoutCallingTheServer() {
        GenerationException e = assertThrows(GenerationException.class,
                () -> new GeminiImageGenerator("", null, null).generate("a cat"));
        assertTrue(e.getMessage().contains("API key"));
    }

    /** End to end against a small fake Gemini server on this computer. */
    @Test
    void talksToTheServer() throws Exception {
        String b64 = png64();
        AtomicReference<String> seenKey = new AtomicReference<>();
        AtomicReference<String> seenBody = new AtomicReference<>();
        AtomicReference<String> seenPath = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/models/", ex -> {
            seenKey.set(ex.getRequestHeaders().getFirst("x-goog-api-key"));
            seenPath.set(ex.getRequestURI().getPath());
            seenBody.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] answer = ("{\"candidates\":[{\"content\":{\"parts\":[{\"inline_data\":{\"mime_type\":\"image/png\",\"data\":\""
                    + b64 + "\"}}]}}]}").getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, answer.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(answer);
            }
        });
        server.start();
        try {
            String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/models/";
            BufferedImage img = new GeminiImageGenerator("test-key", "gemini-3.1-flash-image", endpoint).generate("a \"cool\" cat");
            assertEquals(4, img.getWidth());
            assertEquals(Color.RED.getRGB(), img.getRGB(1, 1));
            assertEquals("test-key", seenKey.get());
            assertEquals("/v1/models/gemini-3.1-flash-image:generateContent", seenPath.get());
            assertTrue(seenBody.get().contains("\"text\":\"a \\\"cool\\\" cat\""));
            assertTrue(seenBody.get().contains("\"responseModalities\":[\"Image\"]"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void serverErrorsAreShown() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", ex -> {
            byte[] answer = "{\"error\":{\"code\":403,\"message\":\"Permission denied\"}}".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(403, answer.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(answer);
            }
        });
        server.start();
        try {
            String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/models/";
            GenerationException e = assertThrows(GenerationException.class,
                    () -> new GeminiImageGenerator("k", null, endpoint).generate("x"));
            assertEquals(GenerationException.Reason.BAD_KEY, e.getReason());
            assertTrue(e.getDetails().contains("403"));
            assertTrue(e.getDetails().contains("Permission denied"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void freeTierQuotaOfZeroIsExplainedSimply() {
        String body = "{\"error\":{\"code\":429,\"message\":\"You exceeded your current quota. * Quota exceeded for metric: "
                + "generativelanguage.googleapis.com/generate_content_free_tier_requests, limit: 0, model: gemini-3.1-flash-image\","
                + "\"status\":\"RESOURCE_EXHAUSTED\"}}";
        GenerationException e = GeminiImageGenerator.explain(429, body);
        assertEquals(GenerationException.Reason.NO_QUOTA, e.getReason());
        assertTrue(e.suggestsOtherProvider());
        assertTrue(e.getMessage().length() < 200, "short message for the user");
        assertTrue(e.getDetails().contains("free_tier"));
    }

    @Test
    void ordinaryRateLimitAsksToWait() {
        GenerationException e = GeminiImageGenerator.explain(429, "{\"error\":{\"message\":\"Resource exhausted\"}}");
        assertEquals(GenerationException.Reason.TOO_MANY, e.getReason());
        assertFalse(e.suggestsOtherProvider());
    }
}
