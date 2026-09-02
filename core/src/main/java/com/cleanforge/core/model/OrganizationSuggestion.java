package com.cleanforge.core.model;

import java.nio.file.Path;

// Sugerencia de reorganizacion para un archivo especifico (no libera espacio, reordena)
public record OrganizationSuggestion(
        Path currentPath,
        Path suggestedPath,
        String reason,       // "tipo de archivo", "proyecto detectado", "antiguedad"
        String projectGroup  // null si no aplica; nombre del grupo detectado si aplica
) {
    // criterio de agrupacion para la vista de organizacion
    public String groupKey() {
        return projectGroup != null ? projectGroup : reason;
    }

    // carpeta destino propuesta, sin el nombre del archivo
    public Path targetFolder() {
        Path parent = suggestedPath.getParent();
        return parent == null ? suggestedPath : parent;
    }
}
