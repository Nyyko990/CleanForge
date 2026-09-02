package com.cleanforge.ui.components;

import com.cleanforge.core.model.OrganizationSuggestion;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;

import java.nio.file.Path;

// Envuelve una OrganizationSuggestion para la tabla de organizacion.
// Arranca seleccionada: el plan se acepta entero salvo que el usuario saque cosas.
public final class SelectableSuggestion {

    private final OrganizationSuggestion suggestion;
    private final BooleanProperty selected = new SimpleBooleanProperty(true);

    public SelectableSuggestion(OrganizationSuggestion suggestion) {
        this.suggestion = suggestion;
    }

    public OrganizationSuggestion suggestion() {
        return suggestion;
    }

    public BooleanProperty selectedProperty() {
        return selected;
    }

    public boolean isSelected() {
        return selected.get();
    }

    public void setSelected(boolean valor) {
        selected.set(valor);
    }

    // ---- columnas de la tabla ----

    public String getArchivo() {
        Path nombre = suggestion.currentPath().getFileName();
        return nombre == null ? suggestion.currentPath().toString() : nombre.toString();
    }

    // carpeta donde esta hoy, relativa a lo que ve el usuario
    public String getUbicacionActual() {
        Path padre = suggestion.currentPath().getParent();
        return padre == null ? "" : padre.toString();
    }

    // carpeta propuesta, mostrada corta para que se entienda el cambio de un vistazo
    public String getUbicacionPropuesta() {
        Path destino = suggestion.targetFolder();
        Path origen = suggestion.currentPath().getParent();
        if (origen != null && destino.startsWith(origen)) {
            Path relativa = origen.relativize(destino);
            return relativa.toString().isEmpty() ? "(raiz)" : relativa.toString();
        }
        return destino.toString();
    }

    public String getMotivo() {
        return suggestion.reason();
    }

    public String getGrupo() {
        return suggestion.projectGroup() == null ? "-" : suggestion.projectGroup();
    }
}
