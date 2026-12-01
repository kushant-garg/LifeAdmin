package com.lifeadmin.ocr;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;

/** Reads text from an image. Kept as an interface so the OCR library can be swapped or faked in tests. */
public interface OcrEngine {

    /**
     * Reads the text inside {@code region} of {@code image}.
     *
     * @param region pixel rectangle to read, or {@code null} for the whole image
     */
    String read(BufferedImage image, Rectangle region) throws OcrException;
}
