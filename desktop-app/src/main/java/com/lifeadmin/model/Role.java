package com.lifeadmin.model;

/** What a logged-in user is allowed to do. */
public enum Role {
    /** Manages their own chores and documents, and shows their identity QR. */
    STUDENT,
    /** Guards, wardens and staff: scan a student's QR and see their verified identity. */
    AUTHORITY
}
