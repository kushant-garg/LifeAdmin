package com.lifeadmin;

public class Document {
    private int id;
    private String title;
    private String filePath;
    private String uploadDate;
    private String documentType;

    public Document(int id, String title, String filePath, String uploadDate, String documentType) {
        this.id = id;
        this.title = title;
        this.filePath = filePath;
        this.uploadDate = uploadDate;
        this.documentType = documentType;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getFilePath() { return filePath; }
    public String getUploadDate() { return uploadDate; }
    public String getDocumentType() { return documentType; }
}
