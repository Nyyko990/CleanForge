package com.cleanforge.core.model;

import java.nio.file.Path;
import java.time.LocalDateTime;

// Item individual detectado por un scanner de liberacion de espacio
public record DetectedItem(
        Path path,
        long sizeBytes,
        LocalDateTime lastAccessed,
        LocalDateTime lastModified,
        boolean isSafeToDelete,
        int suggestionScore // 0-100, mas alto = mas prioridad para liberar
) {
    public DetectedItem {
        // el score viene del motor de scoring, lo acotamos por las dudas
        suggestionScore = Math.max(0, Math.min(100, suggestionScore));
    }

    // nombre del archivo sin la ruta completa, para mostrar en tablas
    public String displayName() {
        Path name = path.getFileName();
        return name == null ? path.toString() : name.toString();
    }

    // copia del item con otro score, porque el record es inmutable
    public DetectedItem withScore(int nuevoScore) {
        return new DetectedItem(path, sizeBytes, lastAccessed, lastModified, isSafeToDelete, nuevoScore);
    }
}
