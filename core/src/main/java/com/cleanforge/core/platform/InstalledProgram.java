package com.cleanforge.core.platform;

import java.nio.file.Path;
import java.time.LocalDateTime;

// Programa instalado detectado por el SO. lastUsed puede ser null si no se pudo determinar.
public record InstalledProgram(
        String name,
        Path installLocation,
        LocalDateTime lastUsed,
        long estimatedSizeBytes
) {
    public boolean lastUsedKnown() {
        return lastUsed != null;
    }
}
