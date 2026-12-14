package com.clothcraft.ai;

import com.clothcraft.persistence.AppSettings;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PollinationsImageGeneratorTest {

    @TempDir
    java.nio.file.Path dir;

    @Test
    void urlEncodesThePromptAndAsksForASquareImage() {
        String url = new PollinationsImageGenerator("", null, null).urlFor("a cat & a \"dog\"", 42);
        assertTrue(url.startsWith(PollinationsImageGenerator.FREE_ENDPOINT + "a%20cat%20%26%20a%20%22dog%22?"));
        assertTrue(url.contains("width=1024&height=1024"));
        assertTrue(url.contains("model=flux"));
        assertTrue(url.endsWith("seed=42"));
    }

    @Test
    void withAKeyTheNewEndpointIsUsed() {
        assertTrue(new PollinationsImageGenerator("sk_x", null, null).urlFor("x", 1)
                .startsWith(PollinationsImageGenerator.KEY_ENDPOINT));
    }

    @Test
    void veryLongPromptsAreCut() {
        String url = new PollinationsImageGenerator("", null, "http://h/").urlFor("a".repeat(5000), 1);
        assertTrue(url.length() < PollinationsImageGenerator.MAX_PROMPT + 200);
    }

    @Test
    void downloadsThePictureFromTheService() throws Exception {
        BufferedImage img = new BufferedImage(8, 6, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream jpg = new ByteArrayOutputStream();
        ImageIO.write(img, "jpg", jpg);
        AtomicReference<String> auth = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", ex -> {
            auth.set(ex.getRequestHeaders().getFirst("Authorization"));
            path.set(ex.getRequestURI().getRawPath());
            ex.getResponseHeaders().add("Content-Type", "image/jpeg");
            ex.sendResponseHeaders(200, jpg.size());
            try (OutputStream os = ex.getResponseBody()) {
                os.write(jpg.toByteArray());
            }
        });
        server.start();
        try {
            String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/prompt/";
            BufferedImage got = new PollinationsImageGenerator("", null, endpoint).generate("red fox");
            assertEquals(8, got.getWidth());
            assertNull(auth.get());
            assertEquals("/prompt/red%20fox", path.get());
            new PollinationsImageGenerator("sk_1", null, endpoint).generate("x");
            assertEquals("Bearer sk_1", auth.get());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void errorsAreShortAndHelpful() {
        assertEquals(GenerationException.Reason.TOO_MANY, PollinationsImageGenerator.explain(429, "slow down").getReason());
        GenerationException e = PollinationsImageGenerator.explain(403, "{\"error\":\"INVALID_API_KEY\"}");
        assertEquals(GenerationException.Reason.BAD_KEY, e.getReason());
        assertTrue(e.getDetails().contains("INVALID_API_KEY"));
    }

    @Test
    void notAPictureGivesAnError() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", ex -> {
            byte[] html = "<html>oops</html>".getBytes();
            ex.sendResponseHeaders(200, html.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(html);
            }
        });
        server.start();
        try {
            String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
            assertThrows(GenerationException.class, () -> new PollinationsImageGenerator("", null, endpoint).generate("x"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void settingsChooseTheService() {
        AppSettings s = new AppSettings(dir.resolve("s.properties").toFile());
        assertTrue(ImageGenerators.create(s) instanceof PollinationsImageGenerator, "free service by default");
        s.setProvider("GEMINI");
        assertTrue(ImageGenerators.create(s) instanceof GeminiImageGenerator);
        assertEquals(AiProvider.FREE, AiProvider.parse("nonsense"));
        assertFalse(new GenerationException("x").suggestsOtherProvider());
    }
}
