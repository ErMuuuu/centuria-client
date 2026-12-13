package dev.freebuff.launcher.util;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Map;
import java.util.function.LongConsumer;

/**
 * Thin, blocking wrapper over {@link HttpClient} with the header policy the
 * Modrinth API mandates and progress-aware binary downloads. Callers invoke
 * from worker threads — never the FX UI thread.
 */
public final class Http {

    /** Modrinth requires a descriptive UA; Mojang APIs are happy with it too. */
    public static final String USER_AGENT =
            "CenturiaLauncher/1.0.0 (github.com/centuria-launcher) java/" + System.getProperty("java.version");

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private Http() {
    }

    /** GET returning the body as text (throws on non-2xx). */
    public static String getString(String url, Map<String, String> headers) throws IOException, InterruptedException {
        HttpResponse<String> response = CLIENT.send(request(url, headers).GET().build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() / 100 != 2) {
            throw new IOException("HTTP " + response.statusCode() + " for " + url
                    + (response.body().isBlank() ? "" : (": " + snippet(response.body()))));
        }
        return response.body();
    }

    /** GET returning the body as text with default headers. */
    public static String getString(String url) throws IOException, InterruptedException {
        return getString(url, Map.of());
    }

    /** GET returning the body as raw bytes (images, small binaries). */
    public static byte[] getBytes(String url) throws IOException, InterruptedException {
        HttpResponse<byte[]> response = CLIENT.send(request(url, Map.of()).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() / 100 != 2) {
            throw new IOException("HTTP " + response.statusCode() + " for " + url);
        }
        return response.body();
    }

    /** Bounded image download; closes rejected and oversized bodies without retaining them. */
    public static byte[] getBytes(String url,int limit) throws IOException,InterruptedException {
        if(limit<1||limit==Integer.MAX_VALUE)throw new IllegalArgumentException("Invalid byte limit");
        var response=CLIENT.send(request(url,Map.of()).timeout(Duration.ofSeconds(20)).GET().build(),HttpResponse.BodyHandlers.ofInputStream());
        try(var input=response.body()){
            if(response.statusCode()/100!=2)throw new IOException("Image HTTP "+response.statusCode());
            if(response.headers().firstValueAsLong("Content-Length").orElse(-1)>limit)throw new IOException("Image exceeds byte limit");
            byte[] bytes=input.readNBytes(limit+1);
            if(bytes.length>limit)throw new IOException("Image exceeds byte limit");
            return bytes;
        }
    }

    /** POST a JSON document, returning the response body as text. */
    public static String postJson(String url, String jsonBody, Map<String, String> headers)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = request(url, headers)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
        HttpResponse<String> response = CLIENT.send(builder.build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() / 100 != 2) {
            throw new IOException("HTTP " + response.statusCode() + " for " + url
                    + (response.body().isBlank() ? "" : (": " + snippet(response.body()))));
        }
        return response.body();
    }

    /** POST a URL-encoded form body, returning the response body as text. */
    public static String postForm(String url, String urlEncodedBody, Map<String, String> headers)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = request(url, headers)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(urlEncodedBody, StandardCharsets.UTF_8));
        HttpResponse<String> response = CLIENT.send(builder.build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() / 100 != 2) {
            throw new IOException("HTTP " + response.statusCode() + " for " + url
                    + (response.body().isBlank() ? "" : (": " + snippet(response.body()))));
        }
        return response.body();
    }

    /**
     * Streams a binary download to {@code target} (atomic via .part rename),
     * reporting received bytes through {@code progress} (cumulative, may be null).
     */
    public static void downloadToFile(String url, Path target, LongConsumer progress)
            throws IOException, InterruptedException {
        if (target.getParent() != null) {
            Files.createDirectories(target.getParent());
        }
        Path part = target.resolveSibling(target.getFileName() + ".part");
        HttpRequest request = request(url, Map.of()).GET().build();
        HttpResponse<InputStream> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() / 100 != 2) {
            throw new IOException("HTTP " + response.statusCode() + " downloading " + url);
        }
        long received = 0;
        try (InputStream in = response.body()) {
            try (OutputStreamCounter out = new OutputStreamCounter(part, progress)) {
                byte[] buffer = new byte[64 * 1024];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                    received += read;
                }
            }
        }
        // Validate before adopting: a truncated stream must not become a jar.
        long expected = response.headers().firstValueAsLong("Content-Length").orElse(-1);
        if (expected >= 0 && received != expected) {
            throw new IOException("Truncated download of " + url + " (" + received + "/" + expected + " bytes)");
        }
        Files.move(part, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    /** @return response headers from a HEAD request (used for size preflight). */
    public static long contentLength(String url) throws IOException, InterruptedException {
        HttpResponse<Void> response = CLIENT.send(request(url, Map.of()).method("HEAD", HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.discarding());
        return response.headers().firstValueAsLong("Content-Length").orElse(-1);
    }

    private static HttpRequest.Builder request(String url, Map<String, String> headers) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMinutes(5))
                .header("User-Agent", USER_AGENT);
        headers.forEach(builder::header);
        return builder;
    }

    private static String snippet(String body) {
        return body.length() > 200 ? body.substring(0, 200) + "…" : body;
    }

    /** File output stream that forwards written byte counts to a consumer. */
    private static final class OutputStreamCounter extends java.io.OutputStream {
        private final java.io.OutputStream delegate;
        private final LongConsumer progress;

        OutputStreamCounter(Path part, LongConsumer progress) throws IOException {
            this.delegate = Files.newOutputStream(part);
            this.progress = progress;
        }

        @Override
        public void write(int b) throws IOException {
            delegate.write(b);
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            delegate.write(b, off, len);
            if (progress != null) {
                progress.accept(len);
            }
        }

        @Override
        public void close() throws IOException {
            delegate.close();
        }
    }
}
