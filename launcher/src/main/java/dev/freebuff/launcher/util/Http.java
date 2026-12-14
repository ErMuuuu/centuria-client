package dev.freebuff.launcher.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongConsumer;

/** Bounded worker-thread HTTP transfers. Existing files are adopted only after a complete response. */
public final class Http {
    public static final String USER_AGENT =
            "CenturiaLauncher/1.0.1 (https://github.com/ErMuuuu/centuria-client) java/"
                    + System.getProperty("java.version");
    private static final int MAX_TEXT_BYTES = 16 * 1024 * 1024;
    private static final int MAX_IMAGE_BYTES = 4 * 1024 * 1024;
    private static final long MAX_DOWNLOAD_BYTES = 4L * 1024 * 1024 * 1024;
    private static final Duration METADATA_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration DOWNLOAD_TIMEOUT = Duration.ofMinutes(5);
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NEVER).build();
    private Http() { }

    public static String getString(String url, Map<String, String> headers)
            throws IOException, InterruptedException {
        return text(request(url, headers).GET().build());
    }
    public static String getString(String url) throws IOException, InterruptedException {
        return getString(url, Map.of());
    }
    public static byte[] getBytes(String url) throws IOException, InterruptedException {
        return getBytes(url, MAX_IMAGE_BYTES);
    }
    public static byte[] getBytes(String url, int limit) throws IOException, InterruptedException {
        if (limit < 1 || limit > MAX_TEXT_BYTES) throw new IllegalArgumentException("Invalid byte limit");
        return receive(request(url, Map.of()).GET().build(), null, limit, null,
                Duration.ofSeconds(20)).body().bytes();
    }
    public static String postJson(String url, String json, Map<String, String> headers)
            throws IOException, InterruptedException {
        return text(request(url, headers).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8)).build());
    }
    public static String postForm(String url, String form, Map<String, String> headers)
            throws IOException, InterruptedException {
        return text(request(url, headers).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form, StandardCharsets.UTF_8)).build());
    }
    private static String text(HttpRequest request) throws IOException, InterruptedException {
        return new String(receive(request, null, MAX_TEXT_BYTES, null, METADATA_TIMEOUT).body().bytes(),
                StandardCharsets.UTF_8);
    }

    /** Progress reports byte increments, preserving the existing callers' aggregation contract. */
    public static void downloadToFile(String url, Path target, LongConsumer progress)
            throws IOException, InterruptedException {
        downloadToFile(url, target, progress, MAX_DOWNLOAD_BYTES);
    }
    public static void downloadToFile(String url, Path target, LongConsumer progress, long limit)
            throws IOException, InterruptedException {
        if (limit < 1 || limit > MAX_DOWNLOAD_BYTES) throw new IllegalArgumentException("Invalid download limit");
        HttpRequest request = request(url, Map.of()).GET().build();
        Path destination = target.toAbsolutePath().normalize();
        Files.createDirectories(destination.getParent());
        // A unique owned file avoids collisions, stale .part files and pre-existing .part symlinks.
        Path temporary = Files.createTempFile(destination.getParent(), ".centuria-download-", ".part");
        try {
            receive(request, temporary, limit, progress, DOWNLOAD_TIMEOUT);
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException("Download interrupted");
            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
    public static long contentLength(String url) throws IOException, InterruptedException {
        var response = receive(request(url, Map.of()).method("HEAD", HttpRequest.BodyPublishers.noBody()).build(),
                null, 64 * 1024, null, METADATA_TIMEOUT);
        try { return response.headers().firstValueAsLong("Content-Length").orElse(-1); }
        catch (NumberFormatException malformed) { throw new IOException("Invalid HTTP content length"); }
    }

    private record Body(byte[] bytes, long received) { }

    private static HttpResponse<Body> receive(HttpRequest initial, Path target, long limit,
                                              LongConsumer progress, Duration timeout)
            throws IOException, InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        HttpRequest request = initial;
        for (int redirects = 0; ; redirects++) {
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) throw new HttpTimeoutException("HTTP transfer timed out");
            var current = new AtomicReference<LimitedBody>();
            boolean head = request.method().equals("HEAD");
            var pending = CLIENT.sendAsync(request, info -> {
                boolean success = info.statusCode() / 100 == 2;
                LimitedBody subscriber = new LimitedBody(success ? target : null,
                        success ? limit : Math.min(limit, 64 * 1024), success ? progress : null,
                        head ? -1 : length(info));
                current.set(subscriber);
                return subscriber;
            });
            HttpResponse<Body> response;
            try {
                response = pending.get(remaining, TimeUnit.NANOSECONDS);
            } catch (InterruptedException interrupted) {
                abort(current, pending, new IOException("HTTP transfer interrupted"));
                throw interrupted;
            } catch (TimeoutException timedOut) {
                abort(current, pending, new IOException("HTTP transfer timed out"));
                throw new HttpTimeoutException("HTTP transfer timed out");
            } catch (ExecutionException failed) {
                abort(current, pending, new IOException("HTTP transfer failed"));
                Throwable cause = failed.getCause();
                if (cause instanceof CancellationException) throw new CancellationException("HTTP transfer cancelled");
                if (cause instanceof HttpTimeoutException) throw new HttpTimeoutException("HTTP transfer timed out");
                // Never echo response text, query parameters or bearer-bearing request details into logs.
                throw new IOException("HTTP transfer failed or exceeded its size limit");
            }
            int status = response.statusCode();
            if (status / 100 == 2) return response;
            if (status != 301 && status != 302 && status != 303 && status != 307 && status != 308)
                throw new IOException("HTTP " + status);
            if (redirects >= 5) throw new IOException("Too many HTTP redirects");
            if (!request.method().equals("GET") && !request.method().equals("HEAD"))
                throw new IOException("Redirect refused for HTTP mutation");
            String location = response.headers().firstValue("Location")
                    .orElseThrow(() -> new IOException("Missing HTTP redirect location"));
            URI next;
            try { next = validated(request.uri().resolve(location).toString()); }
            catch (IllegalArgumentException malformed) { throw new IOException("Invalid HTTP redirect"); }
            if (request.uri().getScheme().equalsIgnoreCase("https") && !next.getScheme().equalsIgnoreCase("https"))
                throw new IOException("Insecure HTTP redirect refused");
            boolean sameOrigin = sameOrigin(request.uri(), next);
            // Custom headers can contain credentials, even under a nonstandard header name.
            boolean customHeaders = request.headers().map().keySet().stream()
                    .anyMatch(name -> !name.equalsIgnoreCase("User-Agent"));
            if (!sameOrigin && customHeaders) throw new IOException("Cross-origin credential redirect refused");
            var builder = HttpRequest.newBuilder(next).timeout(timeout).method(request.method(),
                    HttpRequest.BodyPublishers.noBody());
            request.headers().map().forEach((key, values) -> values.forEach(value -> builder.header(key, value)));
            request = builder.build();
        }
    }
    private static void abort(AtomicReference<LimitedBody> current, CompletableFuture<?> pending, IOException error) {
        LimitedBody subscriber = current.get();
        if (subscriber != null) subscriber.fail(error);
        pending.cancel(true);
    }
    private static long length(HttpResponse.ResponseInfo info) {
        try { return info.headers().firstValueAsLong("Content-Length").orElse(-1); }
        catch (NumberFormatException invalid) { return Long.MAX_VALUE; }
    }
    private static boolean sameOrigin(URI first, URI second) {
        return first.getScheme().equalsIgnoreCase(second.getScheme())
                && first.getHost().equalsIgnoreCase(second.getHost()) && port(first) == port(second);
    }
    private static int port(URI uri) { return uri.getPort() >= 0 ? uri.getPort() :
            (uri.getScheme().equalsIgnoreCase("https") ? 443 : 80); }
    private static URI validated(String url) throws IOException {
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if ((!scheme.equals("https") && !scheme.equals("http")) || uri.getHost() == null
                    || uri.getUserInfo() != null || uri.getFragment() != null) throw new IllegalArgumentException();
            return uri;
        } catch (IllegalArgumentException invalid) { throw new IOException("Invalid HTTP endpoint"); }
    }
    private static HttpRequest.Builder request(String url, Map<String, String> headers) throws IOException {
        var builder = HttpRequest.newBuilder(validated(url)).timeout(DOWNLOAD_TIMEOUT).header("User-Agent", USER_AGENT);
        headers.forEach(builder::header);
        return builder;
    }

    /** Requests one chunk at a time and completes only after the entire bounded body is consumed. */
    private static final class LimitedBody implements HttpResponse.BodySubscriber<Body> {
        private final CompletableFuture<Body> result = new CompletableFuture<>();
        private final Path file;
        private final long limit, expected;
        private final LongConsumer progress;
        private final ByteArrayOutputStream bytes;
        private Flow.Subscription subscription;
        private OutputStream output;
        private long received;
        private byte[] buffer;
        LimitedBody(Path file, long limit, LongConsumer progress, long expected) {
            this.file = file; this.limit = limit; this.progress = progress; this.expected = expected;
            this.bytes = file == null ? new ByteArrayOutputStream() : null;
        }
        public CompletionStage<Body> getBody() { return result; }
        public synchronized void onSubscribe(Flow.Subscription incoming) {
            if (subscription != null || result.isDone()) { incoming.cancel(); return; }
            subscription = incoming;
            if (expected > limit) { fail(new IOException("HTTP body exceeds byte limit")); return; }
            try {
                if (file != null) output = Files.newOutputStream(file, StandardOpenOption.WRITE,
                        StandardOpenOption.TRUNCATE_EXISTING, LinkOption.NOFOLLOW_LINKS);
                incoming.request(1);
            } catch (IOException error) { fail(error); }
        }
        public synchronized void onNext(List<ByteBuffer> chunks) {
            if (result.isDone()) return;
            try {
                for (ByteBuffer chunk : chunks) {
                    int count = chunk.remaining();
                    if (count > limit - received) throw new IOException("HTTP body exceeds byte limit");
                    if (buffer == null) buffer = new byte[64 * 1024];
                    while (chunk.hasRemaining()) {
                        int part = Math.min(chunk.remaining(), buffer.length); chunk.get(buffer, 0, part);
                        if (output != null) output.write(buffer, 0, part); else bytes.write(buffer, 0, part);
                    }
                    received += count;
                    if (progress != null) progress.accept(count);
                }
                subscription.request(1);
            } catch (IOException | RuntimeException failed) { fail(failed); }
        }
        public synchronized void onError(Throwable error) { fail(error); }
        public synchronized void onComplete() {
            if (result.isDone()) return;
            if (expected >= 0 && received != expected) { fail(new IOException("Truncated HTTP body")); return; }
            try {
                if (output != null) { output.close(); output = null; }
                result.complete(new Body(bytes == null ? null : bytes.toByteArray(), received));
            } catch (IOException failed) { fail(failed); }
        }
        synchronized void fail(Throwable error) {
            if (subscription != null) subscription.cancel();
            if (output != null) { try { output.close(); } catch (IOException ignored) { } output = null; }
            result.completeExceptionally(error);
        }
    }
}
