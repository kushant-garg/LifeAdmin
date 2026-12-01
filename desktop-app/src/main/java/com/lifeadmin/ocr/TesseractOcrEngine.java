package com.lifeadmin.ocr;

import net.sourceforge.tess4j.ITesseract;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import net.sourceforge.tess4j.util.LoadLibs;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * OCR through Tess4J, the Java wrapper for the Tesseract engine. Tess4J ships
 * the native Tesseract library for Windows inside its jar, so nothing has to
 * be installed separately as long as English language data can be found.
 */
public class TesseractOcrEngine implements OcrEngine {

    private static final String LANGUAGE_FILE = "eng.traineddata";

    private final Path userTessdata;
    private Path resolvedTessdata;

    /** @param userTessdata a folder the user may drop language files into (checked first) */
    public TesseractOcrEngine(Path userTessdata) {
        this.userTessdata = userTessdata;
    }

    @Override
    public synchronized String read(BufferedImage image, Rectangle region) throws OcrException {
        BufferedImage input = prepare(crop(image, region));
        ITesseract tesseract = new Tesseract();
        tesseract.setDatapath(tessdata().toString());
        tesseract.setLanguage("eng");
        tesseract.setPageSegMode(3); // fully automatic page layout
        try {
            return tesseract.doOCR(input);
        } catch (TesseractException | Error e) {
            // Error covers UnsatisfiedLinkError when the native library cannot load.
            throw new OcrException("OCR failed: " + e.getMessage(), e);
        }
    }

    /** Finds a folder containing eng.traineddata, trying the usual places in order. */
    private Path tessdata() throws OcrException {
        if (resolvedTessdata != null) {
            return resolvedTessdata;
        }
        List<Path> places = new ArrayList<>();
        places.add(userTessdata);
        String env = System.getenv("TESSDATA_PREFIX");
        if (env != null && !env.isBlank()) {
            places.add(Path.of(env));
            places.add(Path.of(env, "tessdata"));
        }
        try {
            File bundled = LoadLibs.extractTessResources("tessdata");
            if (bundled != null) {
                places.add(bundled.toPath());
            }
        } catch (RuntimeException ignored) {
            // fall through to the other places
        }
        places.add(Path.of("C:/Program Files/Tesseract-OCR/tessdata"));
        places.add(Path.of("/usr/share/tesseract-ocr/5/tessdata"));
        places.add(Path.of("/usr/share/tessdata"));
        places.add(Path.of("/opt/homebrew/share/tessdata"));

        for (Path p : places) {
            if (p != null && Files.isRegularFile(p.resolve(LANGUAGE_FILE))) {
                resolvedTessdata = p;
                return p;
            }
        }
        throw new OcrException("English OCR data (" + LANGUAGE_FILE + ") was not found.\n"
                + "Download it from https://github.com/tesseract-ocr/tessdata_fast and put it in:\n"
                + userTessdata.toAbsolutePath());
    }

    private static BufferedImage crop(BufferedImage image, Rectangle region) {
        if (region == null) {
            return image;
        }
        Rectangle r = region.intersection(new Rectangle(0, 0, image.getWidth(), image.getHeight()));
        if (r.width < 5 || r.height < 5) {
            return image;
        }
        return image.getSubimage(r.x, r.y, r.width, r.height);
    }

    /**
     * Greyscale and, for small selections, enlarge: Tesseract reads text best
     * when letters are roughly 30 pixels tall.
     */
    private static BufferedImage prepare(BufferedImage src) {
        double scale = src.getWidth() < 1200 ? Math.min(3.0, 1200.0 / Math.max(1, src.getWidth())) : 1.0;
        int w = (int) Math.round(src.getWidth() * scale);
        int h = (int) Math.round(src.getHeight() * scale);
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }
}
