package com.cleanforge.core.safety;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

// Que paso realmente al ejecutar un borrado
public record DeletionResult(
        List<Path> deleted,
        List<Path> blocked,          // frenadas por la lista de exclusion
        Map<Path, String> failed,    // ruta -> motivo del fallo
        long freedBytes,
        boolean wasDryRun
) {
    public boolean fullySucceeded() {
        return failed.isEmpty() && blocked.isEmpty();
    }

    public String summaryText() {
        String prefijo = wasDryRun ? "[SIMULACION] " : "";
        return prefijo + deleted.size() + " enviados a papelera, "
                + ActionSummary.formatSize(freedBytes) + " liberados, "
                + blocked.size() + " bloqueados, " + failed.size() + " fallaron";
    }
}
