package com.example.unzifyarchive.browse_pack;


import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public enum BrowseCategory {

    ARCHIVES(
            "Archives",
            new String[]{"zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz"}
    ),
    DOWNLOADS(
            "Downloads",
            new String[0]
    ),
    PICTURES(
            "Pictures",
            new String[]{"jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "bmp"}
    ),
    VIDEOS(
            "Videos",
            new String[]{"mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v"}
    ),
    DOCUMENTS(
            "Documents",
            new String[]{"pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "rtf"}
    ),
    AUDIO(
            "Audio",
            new String[]{"mp3", "m4a", "wav", "aac", "ogg", "flac", "amr", "opus"}
    ),
    APKS(
            "APKs",
            new String[]{"apk", "xapk", "apks"}
    ),
    OTHER(
            "Other Files",
            new String[0]
    );

    public static final String EXTRA_CATEGORY = "extra_browse_category";

    private final String title;
    private final Set<String> extensions;

    BrowseCategory(String title, String[] extensions) {
        this.title = title;
        this.extensions = new HashSet<>(Arrays.asList(extensions));
    }

    public String getTitle() {
        return title;
    }

    public boolean matchesExtension(String fileName) {
        if (fileName == null || extensions.isEmpty()) return false;
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) return false;
        String ext = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
        return extensions.contains(ext);
    }

    public static boolean isKnownCategorizedFile(String fileName) {
        return ARCHIVES.matchesExtension(fileName)
                || PICTURES.matchesExtension(fileName)
                || VIDEOS.matchesExtension(fileName)
                || DOCUMENTS.matchesExtension(fileName)
                || AUDIO.matchesExtension(fileName)
                || APKS.matchesExtension(fileName);
    }

    public static BrowseCategory fromExtra(String raw) {
        if (raw == null || raw.trim().isEmpty()) return OTHER;
        try {
            return BrowseCategory.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return OTHER;
        }
    }
}

