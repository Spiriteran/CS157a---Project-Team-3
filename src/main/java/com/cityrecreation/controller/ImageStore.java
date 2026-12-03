package com.cityrecreation.controller;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * File handling for event and comment images. Contains no SQL: the IMAGE rows themselves
 * wait on human-written statements (handoff H-14), so ImageServlet refuses uploads until then.
 *
 * Rules: JPEG or PNG only, recognised from the file's own bytes (not its name or the
 * browser's Content-Type) and then fully decoded with javax.imageio, so a renamed or truncated
 * file is refused; at most 5 MB and at most MAX_PIXELS pixels (checked from the header before
 * decoding). WebP is recognised but refused: the JDK has no WebP decoder (decision D-14), so it
 * cannot be validated; stored under a random name in a directory outside the
 * deployed WAR (env IMAGE_DIR, default ~/cs157a-images); names are checked so no path can
 * leave that directory.
 */
final class ImageStore {

    static final long MAX_BYTES = 5L * 1024 * 1024;
    static final int MAX_PER_EVENT = 5;
    static final int MAX_PER_COMMENT = 3;
    /** Header-declared size limit, so a small file cannot expand into a huge bitmap. */
    static final long MAX_PIXELS = 40_000_000L;

    private ImageStore() { }

    static Path root() throws IOException {
        String configured = System.getenv("IMAGE_DIR");
        Path dir = configured == null || configured.isBlank()
                ? Paths.get(System.getProperty("user.home"), "cs157a-images")
                : Paths.get(configured);
        dir = dir.toAbsolutePath().normalize();
        Files.createDirectories(dir);
        return dir;
    }

    /** "jpg", "png" or "webp" from the first bytes of the file, or null for anything else. */
    static String sniff(byte[] head) {
        if (head.length >= 3 && (head[0] & 0xFF) == 0xFF && (head[1] & 0xFF) == 0xD8 && (head[2] & 0xFF) == 0xFF) return "jpg";
        if (head.length >= 8 && (head[0] & 0xFF) == 0x89 && head[1] == 'P' && head[2] == 'N' && head[3] == 'G'
                && head[4] == 0x0D && head[5] == 0x0A && head[6] == 0x1A && head[7] == 0x0A) return "png";
        if (head.length >= 12 && head[0] == 'R' && head[1] == 'I' && head[2] == 'F' && head[3] == 'F'
                && head[8] == 'W' && head[9] == 'E' && head[10] == 'B' && head[11] == 'P') return "webp";
        return null;
    }

    /**
     * Copies the upload to a temporary file, checks its size and type, then moves it to a new
     * random name. Returns that name. On any refusal nothing is left on disk.
     */
    static String save(InputStream in) throws IOException, ReservationServlet.Refusal {
        Path dir = root();
        Path tmp = Files.createTempFile(dir, "upload-", ".part");
        try {
            long size = copyLimited(in, tmp);
            if (size == 0) throw new ReservationServlet.Refusal(400, "The file is empty.");
            byte[] head = new byte[12];
            int n;
            try (InputStream check = Files.newInputStream(tmp)) {
                n = check.readNBytes(head, 0, head.length);
            }
            String ext = sniff(n == head.length ? head : java.util.Arrays.copyOf(head, n));
            if (ext == null || "webp".equals(ext)) {
                throw new ReservationServlet.Refusal(415, "Only JPEG and PNG images are accepted.");
            }
            requireDecodes(tmp);
            String name = UUID.randomUUID() + "." + ext;
            Files.move(tmp, resolve(name), StandardCopyOption.ATOMIC_MOVE);
            return name;
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    /** Decodes the whole file; refuses files whose header or pixel data is not a valid image. */
    static void requireDecodes(Path file) throws IOException, ReservationServlet.Refusal {
        try (javax.imageio.stream.ImageInputStream iis = javax.imageio.ImageIO.createImageInputStream(file.toFile())) {
            if (iis == null) throw new ReservationServlet.Refusal(415, "The file is not a readable image.");
            var readers = javax.imageio.ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) {
                throw new ReservationServlet.Refusal(415, "The file is not a readable image.");
            }
            javax.imageio.ImageReader reader = readers.next();
            try {
                reader.setInput(iis, true, true);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels <= 0 || pixels > MAX_PIXELS) {
                    throw new ReservationServlet.Refusal(413, "The image dimensions are too large.");
                }
                if (reader.read(0) == null) throw new ReservationServlet.Refusal(415, "The file is not a readable image.");
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            throw new ReservationServlet.Refusal(415, "The file is not a readable image.");
        }
    }

    private static long copyLimited(InputStream in, Path target) throws IOException, ReservationServlet.Refusal {
        byte[] buf = new byte[8192];
        long total = 0;
        try (var out = Files.newOutputStream(target)) {
            int r;
            while ((r = in.read(buf)) != -1) {
                total += r;
                if (total > MAX_BYTES) throw new ReservationServlet.Refusal(413, "Images must be 5 MB or smaller.");
                out.write(buf, 0, r);
            }
        }
        return total;
    }

    /** The stored file for a name this class generated; refuses anything that could escape the directory. */
    static Path resolve(String name) throws IOException {
        if (name == null || !name.matches("[0-9a-f\\-]{36}\\.(jpg|png)")) {
            throw new IOException("Not a stored image name.");
        }
        Path dir = root();
        Path p = dir.resolve(name).normalize();
        if (!p.startsWith(dir)) throw new IOException("Not a stored image name.");
        return p;
    }

    /** Removes a stored file, e.g. after its IMAGE row was deleted or the row insert failed. */
    static void delete(String name) {
        try {
            Files.deleteIfExists(resolve(name));
        } catch (IOException ignored) {
            // Name was not one of ours or is already gone; nothing to clean up.
        }
    }

    static String contentType(String name) {
        if (name.endsWith(".png")) return "image/png";
        return "image/jpeg";
    }
}
