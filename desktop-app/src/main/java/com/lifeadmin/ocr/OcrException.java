package com.lifeadmin.ocr;

/** OCR could not run or could not read the image. The message is meant for the user. */
public class OcrException extends Exception {

    public OcrException(String message) {
        super(message);
    }

    public OcrException(String message, Throwable cause) {
        super(message, cause);
    }
}
