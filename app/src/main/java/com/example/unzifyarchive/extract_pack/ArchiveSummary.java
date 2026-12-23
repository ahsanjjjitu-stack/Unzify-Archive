package com.example.unzifyarchive.extract_pack;


import java.util.List;

public class ArchiveSummary {
    public final List<String> archivePaths;
    public final long totalCompressedBytes;
    public final long estimatedUncompressedBytes;
    public final String formatsSummary; // যেমন "ZIP, RAR"

    public ArchiveSummary(
            List<String> archivePaths,
            long totalCompressedBytes,
            long estimatedUncompressedBytes,
            String formatsSummary
    ) {
        this.archivePaths = archivePaths;
        this.totalCompressedBytes = totalCompressedBytes;
        this.estimatedUncompressedBytes = estimatedUncompressedBytes;
        this.formatsSummary = formatsSummary;
    }

    public int getCount() {
        return archivePaths == null ? 0 : archivePaths.size();
    }
}

