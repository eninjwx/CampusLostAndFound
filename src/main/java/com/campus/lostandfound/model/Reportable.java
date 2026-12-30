package com.campus.lostandfound.model;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Contract for any item or entity that can be reported in the Campus Lost and Found system.
 */
public interface Reportable extends Serializable {

    /**
     * Returns the unique identifier of the report.
     */
    String getId();

    /**
     * Returns the user who submitted this report.
     */
    User getReporter();

    /**
     * Returns the timestamp when this report was created.
     */
    LocalDateTime getReportedAt();

    /**
     * Returns the type label of the report (e.g., "LOST" or "FOUND").
     */
    String getReportType();

    /**
     * Returns a formatted human-readable summary of the report.
     */
    String getReportSummary();

    /**
     * Validates that the report contains all required domain data.
     */
    boolean validateReport();
}
