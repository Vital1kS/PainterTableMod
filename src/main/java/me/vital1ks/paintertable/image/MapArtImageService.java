package me.vital1ks.paintertable.image;

import me.vital1ks.paintertable.PainterTable;
import net.neoforged.fml.loading.FMLPaths;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MapArtImageService {
    private static final int MAP_SIZE = 128;
    private static final Path IMAGES_DIR = FMLPaths.GAMEDIR.get().resolve("paintertable").resolve("images");
    private static final Path CACHE_DIR = IMAGES_DIR.resolve("cache");
    private static final int MAX_REMOTE_IMAGE_BYTES = 5 * 1024 * 1024;
    private static final Pattern OG_IMAGE_PATTERN = Pattern.compile(
        "<meta[^>]+(?:property|name)=[\"'](?:og:image|twitter:image)[\"'][^>]+content=[\"']([^\"']+)[\"'][^>]*>",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern IMG_SRC_PATTERN = Pattern.compile(
        "<img[^>]+src=[\"']([^\"']+)[\"'][^>]*>",
        Pattern.CASE_INSENSITIVE
    );
    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build();
    private static final String BROWSER_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36";

    private MapArtImageService() {
    }

    public record UrlLoadResult(BufferedImage image, String normalizedUrl, String error) {
        public static UrlLoadResult success(BufferedImage image, String normalizedUrl) {
            return new UrlLoadResult(image, normalizedUrl, null);
        }

        public static UrlLoadResult failure(String normalizedUrl, String error) {
            return new UrlLoadResult(null, normalizedUrl, error);
        }
    }
    public record CacheStoreResult(String imageId, String normalizedUrl, String error) {
        public static CacheStoreResult success(String imageId, String normalizedUrl) {
            return new CacheStoreResult(imageId, normalizedUrl, null);
        }

        public static CacheStoreResult failure(String normalizedUrl, String error) {
            return new CacheStoreResult(null, normalizedUrl, error);
        }
    }

    public static void initialize() {
        try {
            Files.createDirectories(IMAGES_DIR);
            Files.createDirectories(CACHE_DIR);
        } catch (IOException e) {
            PainterTable.LOGGER.error("Failed to create image directories: {}, {}", IMAGES_DIR, CACHE_DIR, e);
        }
    }

    public static Path getImagesDir() {
        return IMAGES_DIR;
    }

    public static List<String> listPngFiles() {
        if (!Files.isDirectory(IMAGES_DIR)) {
            return List.of();
        }

        var files = new ArrayList<String>();
        try (var stream = Files.list(IMAGES_DIR)) {
            stream
                .filter(Files::isRegularFile)
                .map(path -> path.getFileName().toString())
                .filter(MapArtImageService::isSupportedImage)
                .sorted(Comparator.naturalOrder())
                .forEach(files::add);
        } catch (IOException e) {
            PainterTable.LOGGER.error("Failed to list image files in {}", IMAGES_DIR, e);
        }
        return files;
    }

    public static BufferedImage loadScaledImage(String fileName) {
        return loadScaledImage(fileName, MAP_SIZE, MAP_SIZE);
    }

    public static BufferedImage loadScaledImage(String fileName, int width, int height) {
        Path file = IMAGES_DIR.resolve(fileName).normalize();
        if (!file.startsWith(IMAGES_DIR) || !Files.exists(file)) {
            return null;
        }

        try {
            BufferedImage source = ImageIO.read(file.toFile());
            if (source == null) {
                return null;
            }

            BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = scaled.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(source, 0, 0, width, height, null);
            graphics.dispose();
            return scaled;
        } catch (IOException e) {
            PainterTable.LOGGER.error("Failed to load image: {}", file, e);
            return null;
        }
    }

    private static boolean isSupportedImage(String fileName) {
        String name = fileName.toLowerCase();
        return name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg");
    }

    public static UrlLoadResult loadScaledImageFromUrlDetailed(String url, int width, int height) {
        UrlLoadResult loaded = loadImageFromUrlDetailed(url);
        if (loaded.image() == null) {
            return loaded;
        }
        return UrlLoadResult.success(scaleImage(loaded.image(), width, height), loaded.normalizedUrl());
    }

    public static UrlLoadResult loadImageFromUrlDetailed(String url) {
        return loadImageFromUrlDetailed(url, null);
    }

    public static UrlLoadResult loadImageFromUrlDetailed(String url, IntConsumer progressConsumer) {
        try {
            String normalized = normalizeUrl(url);
            if (normalized == null) {
                return UrlLoadResult.failure(null, "URL is empty or invalid");
            }

            URI uri = URI.create(normalized);
            String scheme = uri.getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
                return UrlLoadResult.failure(normalized, "Only http/https URLs are supported");
            }

            String effectiveUrl = normalized;
            byte[] body;
            try {
                body = downloadWithHttpClient(uri, progressConsumer);
            } catch (Exception e) {
                PainterTable.LOGGER.debug("HttpClient failed for URL {}: {}", normalized, safeMessage(e));
                body = downloadWithUrlConnection(uri, progressConsumer);
            }

            BufferedImage source = ImageIO.read(new ByteArrayInputStream(body));
            if (source == null) {
                String nestedUrl = extractImageUrlFromHtml(body, effectiveUrl);
                if (nestedUrl != null && !nestedUrl.equalsIgnoreCase(effectiveUrl)) {
                    URI nestedUri = URI.create(nestedUrl);
                    byte[] nestedBody;
                    try {
                        nestedBody = downloadWithHttpClient(nestedUri, progressConsumer);
                    } catch (Exception ignored) {
                        nestedBody = downloadWithUrlConnection(nestedUri, progressConsumer);
                    }
                    BufferedImage nested = ImageIO.read(new ByteArrayInputStream(nestedBody));
                    if (nested != null) {
                        source = nested;
                        effectiveUrl = nestedUrl;
                    }
                }
            }

            if (source == null) {
                if (isLikelyHtml(body)) {
                    return UrlLoadResult.failure(normalized, "URL points to an HTML page, not a direct image");
                }
                return UrlLoadResult.failure(normalized, "Downloaded content is not a supported image format (use PNG/JPG)");
            }
            return UrlLoadResult.success(source, effectiveUrl);
        } catch (Exception e) {
            PainterTable.LOGGER.warn("Failed to load remote image from URL {}: {}", url, safeMessage(e));
            PainterTable.LOGGER.debug("Remote image load failure details", e);
            return UrlLoadResult.failure(url, safeMessage(e));
        }
    }

    public static CacheStoreResult cacheImageFromUrl(String url) {
        return cacheImageFromUrl(url, null);
    }

    public static CacheStoreResult cacheImageFromUrl(String url, IntConsumer progressConsumer) {
        emitProgress(progressConsumer, 1);
        UrlLoadResult loaded = loadImageFromUrlDetailed(url, progressConsumer);
        if (loaded.image() == null) {
            return CacheStoreResult.failure(loaded.normalizedUrl(), loaded.error());
        }
        emitProgress(progressConsumer, 96);
        String normalizedUrl = loaded.normalizedUrl() == null ? normalizeUrl(url) : loaded.normalizedUrl();
        if (normalizedUrl == null || normalizedUrl.isBlank()) {
            normalizedUrl = url;
        }
        String imageId = shortSha256(normalizedUrl);
        Path path = cachedImagePath(imageId);
        if (!Files.exists(path)) {
            try {
                Files.createDirectories(CACHE_DIR);
                ImageIO.write(loaded.image(), "png", path.toFile());
            } catch (IOException e) {
                PainterTable.LOGGER.warn("Failed to store cached image {}: {}", path, safeMessage(e));
                return CacheStoreResult.failure(normalizedUrl, "Failed to store cached image");
            }
        }
        emitProgress(progressConsumer, 100);
        return CacheStoreResult.success(imageId, normalizedUrl);
    }

    public static BufferedImage loadScaledCachedImage(String imageId, int width, int height) {
        BufferedImage source = loadCachedImage(imageId);
        if (source == null) {
            return null;
        }
        return scaleImage(source, width, height);
    }

    public static BufferedImage loadCachedImage(String imageId) {
        Path path = cachedImagePath(imageId);
        if (path == null || !Files.exists(path)) {
            return null;
        }
        try {
            return ImageIO.read(path.toFile());
        } catch (IOException e) {
            PainterTable.LOGGER.warn("Failed to read cached image {}: {}", path, safeMessage(e));
            return null;
        }
    }

    private static BufferedImage scaleImage(BufferedImage source, int width, int height) {
        BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = scaled.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(source, 0, 0, width, height, null);
        graphics.dispose();
        return scaled;
    }

    private static Path cachedImagePath(String imageId) {
        if (imageId == null || imageId.isBlank()) {
            return null;
        }
        String trimmed = imageId.trim();
        if (!trimmed.matches("[a-fA-F0-9]{16,64}")) {
            return null;
        }
        Path file = CACHE_DIR.resolve(trimmed + ".png").normalize();
        if (!file.startsWith(CACHE_DIR)) {
            return null;
        }
        return file;
    }

    private static String shortSha256(String value) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest((value == null ? "" : value).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.substring(0, 16);
        } catch (Exception ignored) {
            return Integer.toHexString((value == null ? "" : value).hashCode());
        }
    }

    private static void emitProgress(IntConsumer progressConsumer, int progress) {
        if (progressConsumer == null) {
            return;
        }
        progressConsumer.accept(Math.max(0, Math.min(100, progress)));
    }

    private static String normalizeUrl(String rawUrl) {
        if (rawUrl == null) {
            return null;
        }
        String value = rawUrl.trim();
        if (value.isEmpty()) {
            return null;
        }
        if ((value.startsWith("<") && value.endsWith(">")) || (value.startsWith("\"") && value.endsWith("\""))) {
            value = value.substring(1, value.length() - 1).trim();
        }
        if (value.startsWith("www.")) {
            value = "https://" + value;
        }
        value = value.replace(" ", "%20");
        try {
            URI uri = URI.create(value);
            String path = uri.getRawPath();
            if (path != null && path.contains("//")) {
                path = path.replaceAll("/{2,}", "/");
            }
            URI normalized = new URI(uri.getScheme(), uri.getRawAuthority(), path, uri.getRawQuery(), uri.getRawFragment());
            return normalized.toString();
        } catch (Exception ignored) {
            return value;
        }
    }

    private static byte[] downloadWithHttpClient(URI uri, IntConsumer progressConsumer) throws Exception {
        HttpRequest.Builder requestBuilder = HttpRequest.newBuilder(uri)
            .timeout(Duration.ofSeconds(20))
            .header("User-Agent", BROWSER_UA)
            .header("Accept", "image/*,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
            .GET();
        String referer = buildReferer(uri);
        if (referer != null) {
            requestBuilder.header("Referer", referer);
        }
        HttpResponse<InputStream> response = HTTP.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofInputStream());
        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            throw new IOException("HTTP status " + status);
        }

        String length = response.headers().firstValue("Content-Length").orElse(null);
        if (length != null) {
            try {
                long declared = Long.parseLong(length);
                if (declared > MAX_REMOTE_IMAGE_BYTES) {
                    throw new IOException("Image too large (" + declared + " bytes)");
                }
            } catch (NumberFormatException ignored) {
            }
        }

        try (InputStream stream = response.body()) {
            long declared = -1L;
            try {
                declared = Long.parseLong(response.headers().firstValue("Content-Length").orElse("-1"));
            } catch (Exception ignored) {
            }
            return readLimited(stream, MAX_REMOTE_IMAGE_BYTES, declared, progressConsumer);
        }
    }

    private static byte[] downloadWithUrlConnection(URI uri, IntConsumer progressConsumer) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(uri.toString()).openConnection();
        connection.setRequestMethod("GET");
        connection.setInstanceFollowRedirects(true);
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("User-Agent", BROWSER_UA);
        connection.setRequestProperty("Accept", "image/*,*/*;q=0.8");
        connection.setRequestProperty("Accept-Language", "en-US,en;q=0.9");
        String referer = buildReferer(uri);
        if (referer != null) {
            connection.setRequestProperty("Referer", referer);
        }

        int status = connection.getResponseCode();
        if (status < 200 || status >= 300) {
            throw new IOException("HTTP status " + status);
        }

        int declared = connection.getContentLength();
        if (declared > MAX_REMOTE_IMAGE_BYTES) {
            throw new IOException("Image too large (" + declared + " bytes)");
        }

        try (InputStream stream = connection.getInputStream()) {
            return readLimited(stream, MAX_REMOTE_IMAGE_BYTES, connection.getContentLengthLong(), progressConsumer);
        } finally {
            connection.disconnect();
        }
    }

    private static byte[] readLimited(InputStream input, int maxBytes, long declaredTotal, IntConsumer progressConsumer) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream(Math.min(maxBytes, 256 * 1024));
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        int lastPercent = 1;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) {
                throw new IOException("Image too large (max " + maxBytes + " bytes)");
            }
            output.write(buffer, 0, read);
            int progress;
            if (declaredTotal > 0L) {
                progress = (int) Math.min(95L, Math.max(1L, (total * 95L) / declaredTotal));
            } else {
                progress = (int) Math.min(95L, Math.max(1L, (total * 95L) / maxBytes));
            }
            if (progress > lastPercent) {
                emitProgress(progressConsumer, progress);
                lastPercent = progress;
            }
        }
        if (total <= 0) {
            throw new IOException("Empty response body");
        }
        return output.toByteArray();
    }

    private static String safeMessage(Throwable throwable) {
        UnknownHostException unknownHost = findCause(throwable, UnknownHostException.class);
        if (unknownHost != null) {
            String host = unknownHost.getMessage();
            if (host == null || host.isBlank()) {
                return "DNS could not resolve host";
            }
            return "DNS could not resolve host: " + host;
        }

        String message = throwable.getMessage();
        if (message == null || message.isBlank()) {
            return throwable.getClass().getSimpleName();
        }
        return message;
    }

    private static <T extends Throwable> T findCause(Throwable throwable, Class<T> type) {
        Throwable current = throwable;
        while (current != null) {
            if (type.isInstance(current)) {
                return type.cast(current);
            }
            current = current.getCause();
        }
        return null;
    }

    private static boolean isLikelyHtml(byte[] body) {
        if (body == null || body.length == 0) {
            return false;
        }
        String text = new String(body, 0, Math.min(body.length, 4096), StandardCharsets.UTF_8).toLowerCase();
        return text.contains("<html") || text.contains("<!doctype html") || text.contains("<head") || text.contains("<body");
    }

    private static String extractImageUrlFromHtml(byte[] body, String baseUrl) {
        if (body == null || body.length == 0) {
            return null;
        }
        String html = new String(body, StandardCharsets.UTF_8);

        String candidate = findFirstGroup(OG_IMAGE_PATTERN, html);
        if (candidate == null) {
            candidate = findFirstGroup(IMG_SRC_PATTERN, html);
        }
        if (candidate == null || candidate.isBlank()) {
            return null;
        }

        try {
            URI base = URI.create(baseUrl);
            URI resolved = base.resolve(candidate.trim());
            String normalized = normalizeUrl(resolved.toString());
            if (normalized == null) {
                return null;
            }
            if (normalized.startsWith("http://") || normalized.startsWith("https://")) {
                return normalized;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static String findFirstGroup(Pattern pattern, String input) {
        Matcher matcher = pattern.matcher(input);
        if (!matcher.find()) {
            return null;
        }
        return matcher.group(1);
    }

    private static String buildReferer(URI uri) {
        if (uri == null || uri.getScheme() == null || uri.getHost() == null) {
            return null;
        }
        return uri.getScheme() + "://" + uri.getHost() + "/";
    }
}
