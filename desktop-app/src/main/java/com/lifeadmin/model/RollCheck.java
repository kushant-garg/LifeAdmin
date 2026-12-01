package com.lifeadmin.model;

/** Result of reading the roll number off an uploaded ID card with OCR. */
public enum RollCheck {
    /** The account's roll number was found on the card. */
    MATCH,
    /** A different roll-number-like value was found: flagged for the guard. */
    MISMATCH,
    /** OCR couldn't find a roll number (blurry photo, PDF without text, OCR unavailable). */
    NOT_FOUND
}
