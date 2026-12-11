package com.cityrecreation.controller;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import javax.imageio.ImageIO;

/**
 * File-level checks for ImageStore (FR27-c). No database, no SQL, no test framework:
 * run with IMAGE_DIR set to a scratch directory (see e2e/run_image_checks.sh).
 * Exits non-zero on the first failed check.
 */
public final class ImageStoreCheck {

    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        if (System.getenv("IMAGE_DIR") == null) throw new IllegalStateException("set IMAGE_DIR to a scratch directory");
        Path dir = ImageStore.root();

        byte[] png = encode("png");
        byte[] jpg = encode("jpg");

        String pngName = accept("valid PNG is stored", png);
        String jpgName = accept("valid JPEG is stored", jpg);
        check("stored PNG keeps its bytes", pngName != null && Arrays.equals(Files.readAllBytes(ImageStore.resolve(pngName)), png));
        check("content type from stored name", jpgName != null && "image/jpeg".equals(ImageStore.contentType(jpgName))
                && "image/png".equals(ImageStore.contentType(pngName)));

        refuse("empty file", new byte[0], 400);
        refuse("text renamed to .png", "hello, not an image".getBytes(), 415);
        refuse("PNG signature with garbage body", concat(Arrays.copyOf(png, 8), new byte[200]), 415);
        refuse("truncated JPEG", Arrays.copyOf(jpg, jpg.length / 3), 415);
        byte[] webp = concat("RIFF".getBytes(), new byte[]{0, 0, 0, 0}, "WEBPVP8 ".getBytes(), new byte[64]);
        refuse("WebP (no decoder, decision D-14)", webp, 415);
        refuse("over 5 MB", concat(png, new byte[(int) ImageStore.MAX_BYTES]), 413);
        refuse("header declares 100000 x 100000", pngWithDimensions(png, 100_000, 100_000), 413);

        for (String bad : new String[]{"../etc/passwd", "x.png", "/tmp/a.png",
                "00000000-0000-0000-0000-000000000000.webp", "00000000-0000-0000-0000-000000000000.png/../../x"}) {
            boolean refused;
            try { ImageStore.resolve(bad); refused = false; } catch (IOException e) { refused = true; }
            check("resolve refuses " + bad, refused);
        }

        ImageStore.delete(pngName);
        ImageStore.delete(jpgName);
        ImageStore.delete("../not-ours.png");
        try (var left = Files.list(dir)) {
            check("refusals and deletes leave no files behind", left.findAny().isEmpty());
        }

        System.out.println(failures == 0 ? "ALL IMAGE CHECKS PASSED" : failures + " IMAGE CHECK(S) FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static String accept(String label, byte[] data) {
        try {
            String name = ImageStore.save(new ByteArrayInputStream(data));
            check(label, name != null && Files.exists(ImageStore.resolve(name)));
            return name;
        } catch (Exception e) {
            check(label + " (" + e.getMessage() + ")", false);
            return null;
        }
    }

    private static void refuse(String label, byte[] data, int status) {
        try {
            String name = ImageStore.save(new ByteArrayInputStream(data));
            ImageStore.delete(name);
            check("refuses " + label + " (was accepted)", false);
        } catch (ReservationServlet.Refusal r) {
            check("refuses " + label + " with " + status + " (got " + r.status + ")", r.status == status);
        } catch (Exception e) {
            check("refuses " + label + " (unexpected " + e + ")", false);
        }
    }

    private static void check(String label, boolean ok) {
        System.out.println((ok ? "PASS " : "FAIL ") + label);
        if (!ok) failures++;
    }

    private static byte[] encode(String format) throws IOException {
        BufferedImage img = new BufferedImage(64, 48, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 64; x++) for (int y = 0; y < 48; y++) img.setRGB(x, y, (x * 4) << 16 | (y * 5) << 8);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(img, format, out)) throw new IllegalStateException("no writer for " + format);
        return out.toByteArray();
    }

    /** Rewrites the IHDR width/height (bytes 16..23). The CRC is then wrong, which is fine: the
     *  dimension limit must refuse the file before any pixel data is decoded. */
    private static byte[] pngWithDimensions(byte[] png, int w, int h) {
        byte[] out = png.clone();
        for (int i = 0; i < 4; i++) {
            out[16 + i] = (byte) (w >>> (24 - 8 * i));
            out[20 + i] = (byte) (h >>> (24 - 8 * i));
        }
        return out;
    }

    private static byte[] concat(byte[]... parts) {
        int n = 0;
        for (byte[] p : parts) n += p.length;
        byte[] out = new byte[n];
        int at = 0;
        for (byte[] p : parts) { System.arraycopy(p, 0, out, at, p.length); at += p.length; }
        return out;
    }
}
