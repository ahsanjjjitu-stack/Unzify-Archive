package com.example.unzifyarchive.location_pack;


import java.util.Locale;

public enum FileEntryType {
    FOLDER,
    ARCHIVE,
    PDF,
    IMAGE,
    VIDEO,
    AUDIO,
    APK,
    DOCUMENT,
    OTHER;

    public static FileEntryType fromFileName(String name, boolean isDirectory) {
        if (isDirectory) return FOLDER;
        if (name == null) return OTHER;

        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) return OTHER;

        String ext = name.substring(dot + 1).toLowerCase(Locale.ROOT);
        switch (ext) {
            case "zip":
            case "rar":
            case "7z":
            case "tar":
            case "gz":
                return ARCHIVE;
            case "pdf":
                return PDF;
            case "jpg":
            case "jpeg":
            case "png":
            case "webp":
            case "gif":
                return IMAGE;
            case "mp4":
            case "mkv":
            case "avi":
            case "mov":
            case "3gp":
                return VIDEO;
            case "mp3":
            case "wav":
            case "m4a":
            case "aac":
            case "ogg":
                return AUDIO;
            case "apk":
                return APK;
            case "doc":
            case "docx":
            case "xls":
            case "xlsx":
            case "ppt":
            case "pptx":
            case "txt":
            case "csv":
                return DOCUMENT;
            default:
                return OTHER;
        }
    }
}
