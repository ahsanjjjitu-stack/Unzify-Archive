package com.example.unzifyarchive.compress_pack;

public class CompressReport {
    public final String outputPath;
    public final int compressedFiles;
    public final long compressedBytes;
    public final boolean cancelled;
    public final String errorMessage;

    public CompressReport(
            String outputPath,
            int compressedFiles,
            long compressedBytes,
            boolean cancelled,
            String errorMessage
    ) {
        this.outputPath = outputPath;
        this.compressedFiles = compressedFiles;
        this.compressedBytes = compressedBytes;
        this.cancelled = cancelled;
        this.errorMessage = errorMessage;
    }

    public boolean isSuccess() {
        return !cancelled && (errorMessage == null || errorMessage.isEmpty()) && outputPath != null;
    }
}

