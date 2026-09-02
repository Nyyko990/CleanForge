package com.cleanforge.core.organizer;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// Extension -> categoria. Es la clasificacion "por tipo" del organizador.
public final class FileTypeClassifier {

    public static final String IMAGENES = "Imagenes";
    public static final String DOCUMENTOS = "Documentos";
    public static final String VIDEOS = "Videos";
    public static final String INSTALADORES = "Instaladores";
    public static final String COMPRIMIDOS = "Comprimidos";
    public static final String CODIGO = "Codigo";
    public static final String AUDIO = "Audio";
    public static final String OTROS = "Otros";

    private static final Map<String, Set<String>> EXTENSIONES = Map.of(
            IMAGENES, Set.of("jpg", "jpeg", "png", "gif", "bmp", "svg", "webp", "heic", "tiff", "ico"),
            DOCUMENTOS, Set.of("pdf", "doc", "docx", "txt", "odt", "rtf", "xls", "xlsx", "ppt", "pptx", "csv", "md"),
            VIDEOS, Set.of("mp4", "avi", "mkv", "mov", "wmv", "flv", "webm", "mpg", "mpeg"),
            INSTALADORES, Set.of("exe", "msi", "dmg", "pkg", "deb", "rpm", "appimage"),
            COMPRIMIDOS, Set.of("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "iso"),
            CODIGO, Set.of("java", "py", "js", "ts", "html", "css", "c", "cpp", "h", "cs", "go", "rs", "rb", "php", "sh", "json", "xml", "yml", "yaml", "sql"),
            AUDIO, Set.of("mp3", "wav", "flac", "aac", "ogg", "m4a", "wma")
    );

    private FileTypeClassifier() {}

    public static String classify(Path archivo) {
        String ext = extension(archivo);
        if (ext.isEmpty()) return OTROS;
        for (var entrada : EXTENSIONES.entrySet()) {
            if (entrada.getValue().contains(ext)) return entrada.getKey();
        }
        return OTROS;
    }

    public static String extension(Path archivo) {
        Path nombre = archivo.getFileName();
        if (nombre == null) return "";
        String s = nombre.toString();
        int punto = s.lastIndexOf('.');
        if (punto <= 0 || punto == s.length() - 1) return "";
        return s.substring(punto + 1).toLowerCase(Locale.ROOT);
    }

    // nombre sin extension, que es sobre lo que se compara para agrupar por proyecto
    public static String baseName(Path archivo) {
        Path nombre = archivo.getFileName();
        if (nombre == null) return "";
        String s = nombre.toString();
        int punto = s.lastIndexOf('.');
        return punto <= 0 ? s : s.substring(0, punto);
    }
}
