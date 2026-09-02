package com.cleanforge.ui.theme;

import com.cleanforge.core.config.ScanConfig;

// Escala de calor de 3 niveles: cuanto mas alto, mas urgente / mas dañino / mas impacto.
// Se usa para prioridad, severidad por tamaño y avisos. NUNCA para categorias
// (las categorias son grupos, no una gradiente: ver Tokens.colorCategoria).
public enum HeatScale {

    BAJA("Baja", Tokens.HEAT_LOW, "heat-low"),
    MEDIA("Media", Tokens.HEAT_MID, "heat-mid"),
    ALTA("Alta", Tokens.HEAT_HIGH, "heat-high");

    private final String etiqueta;
    private final String hex;
    private final String claseCss;

    HeatScale(String etiqueta, String hex, String claseCss) {
        this.etiqueta = etiqueta;
        this.hex = hex;
        this.claseCss = claseCss;
    }

    public String etiqueta() {
        return etiqueta;
    }

    public String hex() {
        return hex;
    }

    public String claseCss() {
        return claseCss;
    }

    // ---- umbrales ----
    // Prioridad: los mismos cortes que ya usaba la columna Score (70 / 40), asi que
    // el color nuevo no cambia que se considera urgente, solo como se ve.
    public static final int SCORE_ALTA = 70;
    public static final int SCORE_MEDIA = 40;

    // Tamaño: 1 GB y 100 MB. 100 MB coincide con el umbral por defecto de "archivo grande"
    // de ScanConfig, para que la severidad concuerde con lo que el core llama grande.
    public static final long BYTES_ALTA = 1024L * ScanConfig.MB;
    public static final long BYTES_MEDIA = 100L * ScanConfig.MB;

    // prioridad de una sugerencia segun su score 0-100
    public static HeatScale porScore(int score) {
        if (score >= SCORE_ALTA) return ALTA;
        if (score >= SCORE_MEDIA) return MEDIA;
        return BAJA;
    }

    // severidad de un archivo segun lo que ocupa
    public static HeatScale porTamano(long bytes) {
        if (bytes >= BYTES_ALTA) return ALTA;
        if (bytes >= BYTES_MEDIA) return MEDIA;
        return BAJA;
    }

    // severidad de un aviso segun cuantos elementos urgentes haya detras
    public static HeatScale porCantidad(int cantidad, int umbralMedio, int umbralAlto) {
        if (cantidad >= umbralAlto) return ALTA;
        if (cantidad >= umbralMedio) return MEDIA;
        return BAJA;
    }
}
