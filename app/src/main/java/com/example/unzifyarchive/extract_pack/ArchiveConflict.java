package com.example.unzifyarchive.extract_pack;


import java.io.File;

public class ArchiveConflict {
    public final String archiveName;
    public final String entryName;
    public final File existingFile;
    public final long incomingSizeBytes;

    public ArchiveConflict(String archiveName, String entryName, File existingFile, long incomingSizeBytes) {
        this.archiveName = archiveName;
        this.entryName = entryName;
        this.existingFile = existingFile;
        this.incomingSizeBytes = incomingSizeBytes;
    }
}
