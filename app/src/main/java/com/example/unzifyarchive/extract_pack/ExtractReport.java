package com.example.unzifyarchive.extract_pack;

public class ExtractReport {
    public final int archivesProcessed;
    public final int extractedFiles;
    public final int skippedFiles;
    public final int replacedFiles;
    public final int keptBothFiles;
    public final boolean cancelled;
    public final String destinationPath;
    public final String errorMessage;

    public ExtractReport(
            int archivesProcessed,
            int extractedFiles,
            int skippedFiles,
            int replacedFiles,
            int keptBothFiles,
            boolean cancelled,
            String destinationPath,
            String errorMessage
    ) {
        this.archivesProcessed = archivesProcessed;
        this.extractedFiles = extractedFiles;
        this.skippedFiles = skippedFiles;
        this.replacedFiles = replacedFiles;
        this.keptBothFiles = keptBothFiles;
        this.cancelled = cancelled;
        this.destinationPath = destinationPath;
        this.errorMessage = errorMessage;
    }

    public boolean isSuccess() {
        return !cancelled && (errorMessage == null || errorMessage.isEmpty());
    }
}

