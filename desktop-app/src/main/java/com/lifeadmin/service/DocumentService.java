package com.lifeadmin.service;

import com.lifeadmin.dao.DocumentDao;
import com.lifeadmin.model.Chore;
import com.lifeadmin.model.Document;
import com.lifeadmin.model.DocumentType;
import com.lifeadmin.model.Recurrence;
import com.lifeadmin.model.Role;
import com.lifeadmin.ocr.OcrEngine;
import com.lifeadmin.ocr.OcrException;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The document locker: copies uploaded files into LifeAdmin's own folder
 * (one sub-folder per student), records them in the database, and runs OCR
 * to turn a document into a chore. Only the owning student can reach them.
 */
public class DocumentService {

    /** What OCR made of a document region. */
    public record ScanResult(String text, List<DateCandidate> candidates) {
    }

    private final DocumentDao dao;
    private final ChoreService chores;
    private final Session session;
    private final OcrEngine ocr;
    private final Path storageDir;

    public DocumentService(DocumentDao dao, ChoreService chores, Session session, OcrEngine ocr, Path storageDir) {
        this.dao = dao;
        this.chores = chores;
        this.session = session;
        this.ocr = ocr;
        this.storageDir = storageDir;
    }

    private long me() {
        return session.require(Role.STUDENT).getId();
    }

    /** Reads {@code region} of the image and lists the dates found, best first. */
    public ScanResult scan(BufferedImage image, Rectangle region, DocumentType type) throws OcrException {
        me(); // students only
        String text = ocr.read(image, region);
        return new ScanResult(text, DateExtractor.extract(text, type));
    }

    /**
     * Creates the chore for a scanned document and files the document under it.
     *
     * @param extractedDate the date as printed on the document (e.g. the date of birth)
     */
    public Chore createChoreFromDocument(Path file, DocumentType type, String title, LocalDate extractedDate,
                                         Recurrence recurrence, String ocrText) {
        if (extractedDate == null) {
            throw new ValidationException("Please pick the date from the document first.");
        }
        Chore chore = new Chore(title, type.choreDueDate(extractedDate, chores.today()));
        chore.setCategory(type.category());
        chore.setRecurrence(recurrence);
        chore.setDescription("Created from " + type.label().toLowerCase() + " \"" + file.getFileName()
                + "\" (date on document: " + extractedDate + ").");
        chores.add(chore);
        attach(chore, file, type, extractedDate, ocrText);
        return chore;
    }

    /** Copies {@code file} into the logged-in student's locker and attaches it to their chore. */
    public Document attach(Chore chore, Path file, DocumentType type, LocalDate extractedDate, String ocrText) {
        long owner = me();
        Chore owned = chores.requireOwned(chore.getId());
        if (!Files.isRegularFile(file)) {
            throw new ValidationException("File not found: " + file);
        }
        Path folder = storageDir.resolve(String.valueOf(owner));
        Path stored = folder.resolve(UUID.randomUUID() + "_" + file.getFileName());
        try {
            Files.createDirectories(folder);
            Files.copy(file, stored, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not copy " + file.getFileName(), e);
        }
        Document doc = new Document();
        doc.setChoreId(owned.getId());
        doc.setOriginalName(file.getFileName().toString());
        doc.setStoredPath(stored);
        doc.setType(type);
        doc.setExtractedDate(extractedDate);
        doc.setOcrText(ocrText);
        return dao.insert(doc);
    }

    public List<Document> documentsFor(Chore chore) {
        return dao.findByChore(chore.getId(), me());
    }

    public Map<Long, Integer> documentCounts() {
        return dao.countsByChore(me());
    }

    public void remove(Document doc) {
        if (!dao.delete(doc.getId(), me())) {
            throw new AccessDeniedException("This document doesn't exist or isn't yours.");
        }
        deleteQuietly(doc.getStoredPath());
    }

    /** Deletes a chore together with its stored files. */
    public void deleteChoreWithDocuments(Chore chore) {
        List<Document> docs = documentsFor(chore);
        chores.delete(chore); // rows in documents go with it (ON DELETE CASCADE)
        docs.forEach(d -> deleteQuietly(d.getStoredPath()));
    }

    private static void deleteQuietly(Path p) {
        try {
            Files.deleteIfExists(p);
        } catch (IOException ignored) {
            // A leftover file is harmless; the database row is already gone.
        }
    }
}
