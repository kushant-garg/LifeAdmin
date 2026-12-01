package com.lifeadmin.ocr;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;

/** Turns an uploaded file into an image OCR can read (first page for PDFs). */
public final class DocumentImages {

    public static final Set<String> IMAGE_EXTENSIONS = Set.of("png", "jpg", "jpeg", "bmp", "gif", "tif", "tiff");

    private DocumentImages() {
    }

    public static boolean canScan(Path file) {
        String ext = extension(file);
        return IMAGE_EXTENSIONS.contains(ext) || ext.equals("pdf");
    }

    public static BufferedImage load(Path file) throws OcrException {
        try {
            if (extension(file).equals("pdf")) {
                try (PDDocument pdf = Loader.loadPDF(file.toFile())) {
                    if (pdf.getNumberOfPages() == 0) {
                        throw new OcrException("The PDF has no pages.");
                    }
                    return new PDFRenderer(pdf).renderImageWithDPI(0, 200, ImageType.RGB);
                }
            }
            BufferedImage img = ImageIO.read(file.toFile());
            if (img == null) {
                throw new OcrException("This file is not an image LifeAdmin can read.");
            }
            return img;
        } catch (IOException e) {
            throw new OcrException("Could not open " + file.getFileName() + ": " + e.getMessage(), e);
        }
    }

    public static String extension(Path file) {
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
