package com.cleanforge.core.organizer;

// Criterio de reorganizacion que elige el usuario en la UI
public enum OrganizationMode {
    POR_TIPO("Por tipo de archivo"),
    POR_PROYECTO("Por proyecto detectado"),
    POR_ANTIGUEDAD("Por antiguedad"),
    AUTOMATICO("Automatico");

    private final String etiqueta;

    OrganizationMode(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}
