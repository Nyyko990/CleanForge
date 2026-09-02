package com.cleanforge.core.organizer;

import com.cleanforge.core.model.OrganizationSuggestion;

import java.nio.file.Path;
import java.util.List;

// Interfaz separada para el motor de organizacion - no libera espacio, reordena
public interface OrganizationAdvisor {
    List<OrganizationSuggestion> analyze(Path rootFolder);
}
