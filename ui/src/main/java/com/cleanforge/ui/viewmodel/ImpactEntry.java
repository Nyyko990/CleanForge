package com.cleanforge.ui.viewmodel;

import com.cleanforge.ui.theme.HeatScale;

import java.nio.file.Path;

// Una fila del ranking "archivos con mas impacto".
// La fraccion es relativa al item mas grande del ranking, para que la barra mas
// larga siempre llene la pista y el resto se lea en proporcion a ella.
public record ImpactEntry(String nombre, Path ruta, long bytes, double fraccion) {

    // el color de la barra sale del tamaño: la escala de calor aplicada a severidad
    public HeatScale calor() {
        return HeatScale.porTamano(bytes);
    }
}
