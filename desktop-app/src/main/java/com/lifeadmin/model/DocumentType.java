package com.lifeadmin.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Kinds of documents LifeAdmin knows how to read. Each type lists the words
 * that usually sit next to the important date, and what chore that date
 * becomes. Birth certificates are the first fully supported type; the others
 * use the same keyword approach and can be refined later.
 */
public enum DocumentType {

    BIRTH_CERTIFICATE("Birth certificate", "Identity",
            List.of("date of birth", "birth date", "d.o.b", "dob", "born on", "born"),
            Recurrence.YEARLY, "Birthday", false),

    INSURANCE_POLICY("Insurance policy", "Insurance",
            List.of("renewal date", "expiry date", "date of expiry", "valid till", "valid upto",
                    "valid up to", "policy end", "end date", "expires on", "expiry", "renewal"),
            Recurrence.YEARLY, "Renew insurance policy", true),

    LOAN_EMI("Loan EMI schedule", "Finance",
            List.of("emi due date", "due date", "installment date", "instalment date",
                    "payment due", "next emi", "emi date", "due on"),
            Recurrence.MONTHLY, "Pay loan EMI", true),

    ID_DOCUMENT("ID document (passport, licence)", "Identity",
            List.of("date of expiry", "expiry date", "valid till", "valid upto", "valid until",
                    "expires", "expiry"),
            Recurrence.NONE, "Renew ID document", true),

    OTHER("Other document", "General",
            List.of("due date", "expiry date", "valid till", "renewal", "expires", "due", "expiry"),
            Recurrence.NONE, "Document deadline", true);

    private final String label;
    private final String category;
    private final List<String> keywords;
    private final Recurrence defaultRecurrence;
    private final String choreTitle;
    private final boolean preferLatestDate;

    DocumentType(String label, String category, List<String> keywords,
                 Recurrence defaultRecurrence, String choreTitle, boolean preferLatestDate) {
        this.label = label;
        this.category = category;
        this.keywords = keywords;
        this.defaultRecurrence = defaultRecurrence;
        this.choreTitle = choreTitle;
        this.preferLatestDate = preferLatestDate;
    }

    public String label() { return label; }
    public String category() { return category; }
    public List<String> keywords() { return keywords; }
    public Recurrence defaultRecurrence() { return defaultRecurrence; }
    public String choreTitle() { return choreTitle; }

    /** Expiry-style documents favour the latest date found; birth certificates the earliest. */
    public boolean preferLatestDate() { return preferLatestDate; }

    /**
     * Turns the date read from the document into the chore's due date. For a
     * birth certificate that is the next birthday on or after today; for
     * everything else it is the date itself.
     */
    public LocalDate choreDueDate(LocalDate extracted, LocalDate today) {
        if (this != BIRTH_CERTIFICATE) {
            return extracted;
        }
        LocalDate next = extracted.withYear(today.getYear());
        if (next.isBefore(today)) {
            next = extracted.withYear(today.getYear() + 1);
        }
        return next;
    }

    @Override
    public String toString() {
        return label;
    }
}
