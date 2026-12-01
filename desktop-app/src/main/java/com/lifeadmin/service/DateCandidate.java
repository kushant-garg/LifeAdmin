package com.lifeadmin.service;

import java.time.LocalDate;

/**
 * A date found in OCR text.
 *
 * @param date        the parsed date
 * @param matchedText the text it was read from, e.g. "12/03/2025"
 * @param keyword     the label found next to it (e.g. "date of birth"), or null
 * @param score       how likely this is the date we want; higher is better
 */
public record DateCandidate(LocalDate date, String matchedText, String keyword, int score) {

    @Override
    public String toString() {
        String label = keyword == null ? "no label nearby" : "near \"" + keyword + "\"";
        return date + "   (read \"" + matchedText + "\", " + label + ")";
    }
}
