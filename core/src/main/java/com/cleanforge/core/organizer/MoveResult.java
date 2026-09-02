package com.cleanforge.core.organizer;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

// Resultado de aplicar un plan de reorganizacion
public record MoveResult(
        List<Path> moved,
        List<Path> blocked,
        Map<Path, String> failed,
        boolean wasDryRun
) {
    public String summaryText() {
        String prefijo = wasDryRun ? "[SIMULACION] " : "";
        return prefijo + moved.size() + " archivos movidos, "
                + blocked.size() + " bloqueados, " + failed.size() + " fallaron";
    }
}
