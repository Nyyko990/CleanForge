package com.cleanforge.core.scoring;

// Nombres de categoria compartidos entre scanners, scoring y UI
public final class Categories {
    private Categories() {}

    public static final String TEMPORALES = "Temporales y cache";
    public static final String PROGRAMAS_VIEJOS = "Programas viejos";
    public static final String DUPLICADOS = "Duplicados";
    public static final String ARCHIVOS_GRANDES = "Archivos grandes";

    public static final java.util.List<String> TODAS = java.util.List.of(
            TEMPORALES, PROGRAMAS_VIEJOS, DUPLICADOS, ARCHIVOS_GRANDES);
}
