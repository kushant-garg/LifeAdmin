package com.lifeadmin;

import com.lifeadmin.model.DocumentType;
import com.lifeadmin.service.DateCandidate;
import com.lifeadmin.service.DateExtractor;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DateExtractorTest {

    @Test
    void readsDayFirstNumericDates() {
        assertEquals(LocalDate.of(2025, 3, 12), best("Due: 12/03/2025", DocumentType.OTHER));
        assertEquals(LocalDate.of(2025, 3, 12), best("Due: 12-03-2025", DocumentType.OTHER));
        assertEquals(LocalDate.of(2025, 3, 12), best("Due: 12.03.2025", DocumentType.OTHER));
    }

    @Test
    void fallsBackToMonthFirstWhenDayFirstIsImpossible() {
        assertEquals(LocalDate.of(2025, 3, 25), best("Due date 03/25/2025", DocumentType.OTHER));
    }

    @Test
    void readsWrittenMonthsAndIsoDates() {
        assertEquals(LocalDate.of(2001, 8, 15), best("Date of Birth: 15th August 2001", DocumentType.BIRTH_CERTIFICATE));
        assertEquals(LocalDate.of(2001, 8, 15), best("DOB 15-Aug-2001", DocumentType.BIRTH_CERTIFICATE));
        assertEquals(LocalDate.of(2001, 8, 15), best("Born on August 15, 2001", DocumentType.BIRTH_CERTIFICATE));
        assertEquals(LocalDate.of(2026, 1, 9), best("Expiry 2026-01-09", DocumentType.ID_DOCUMENT));
    }

    @Test
    void picksTheDateOfBirthNotTheRegistrationDate() {
        String text = """
                GOVERNMENT OF PUNJAB
                CERTIFICATE OF BIRTH
                Name: Asha Sharma
                Date of Registration: 02/09/2004
                Date of Birth: 21/08/2004
                Date of Issue: 10/01/2020
                """;
        List<DateCandidate> all = DateExtractor.extract(text, DocumentType.BIRTH_CERTIFICATE);
        assertEquals(3, all.size());
        assertEquals(LocalDate.of(2004, 8, 21), all.get(0).date());
        assertEquals("date of birth", all.get(0).keyword());
    }

    @Test
    void usesLabelOnThePreviousLine() {
        String text = "Policy expiry date\n31/12/2026\nPrinted 01/01/2026";
        assertEquals(LocalDate.of(2026, 12, 31), best(text, DocumentType.INSURANCE_POLICY));
    }

    @Test
    void fixesOcrConfusionBetweenLettersAndDigits() {
        assertEquals(LocalDate.of(2024, 1, 10), best("Due date: l0/O1/2O24", DocumentType.LOAN_EMI));
    }

    @Test
    void ignoresImpossibleDatesAndPlainNumbers() {
        assertTrue(DateExtractor.extract("Policy no 1234567, 45/45/2020, amount 5000", DocumentType.OTHER).isEmpty());
        assertTrue(DateExtractor.extract("", DocumentType.OTHER).isEmpty());
        assertTrue(DateExtractor.extract(null, DocumentType.OTHER).isEmpty());
    }

    @Test
    void expiryDocumentsPreferLaterDateWhenNoLabelHelps() {
        assertEquals(LocalDate.of(2030, 5, 1), best("01/05/2020   01/05/2030", DocumentType.ID_DOCUMENT));
    }

    private static LocalDate best(String text, DocumentType type) {
        return DateExtractor.bestDate(text, type).orElse(null);
    }
}
