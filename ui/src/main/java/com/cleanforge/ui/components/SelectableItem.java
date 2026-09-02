package com.cleanforge.ui.components;

import com.cleanforge.core.model.DetectedItem;
import com.cleanforge.core.safety.ActionSummary;
import com.cleanforge.ui.theme.HeatScale;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

// Envuelve un DetectedItem para la tabla: le agrega el checkbox de seleccion
public final class SelectableItem {

    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final DetectedItem item;
    private final String categoria;
    private final BooleanProperty selected = new SimpleBooleanProperty(false);

    public SelectableItem(DetectedItem item, String categoria) {
        this.item = item;
        this.categoria = categoria;
        // preseleccionamos solo lo que el core marco como seguro y con score alto
        this.selected.set(item.isSafeToDelete() && item.suggestionScore() >= 60);
    }

    public DetectedItem item() {
        return item;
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

    public String getNombre() {
        return item.displayName();
    }

    public String getRuta() {
        return item.path().toString();
    }

    public String getCategoria() {
        return categoria;
    }

    public String getTamano() {
        return ActionSummary.formatSize(item.sizeBytes());
    }

    public long getTamanoBytes() {
        return item.sizeBytes();
    }

    public String getUltimoAcceso() {
        LocalDateTime fecha = item.lastAccessed();
        return fecha == null ? "desconocido" : fecha.format(FORMATO);
    }

    public int getScore() {
        return item.suggestionScore();
    }

    public boolean isSafeToDelete() {
        return item.isSafeToDelete();
    }

    // ---- escala de calor ----

    // prioridad de la sugerencia: Alta / Media / Baja segun el score
    public HeatScale getPrioridad() {
        return HeatScale.porScore(getScore());
    }

    // severidad por lo que ocupa, para las barras de impacto
    public HeatScale getSeveridadTamano() {
        return HeatScale.porTamano(getTamanoBytes());
    }

    // "hace 4 meses" se lee mejor que una fecha suelta en una tabla de prioridades
    public String getUltimoAccesoRelativo() {
        LocalDateTime fecha = item.lastAccessed();
        if (fecha == null) return "desconocido";

        LocalDateTime ahora = LocalDateTime.now();
        long dias = ChronoUnit.DAYS.between(fecha, ahora);
        if (dias < 0) return "hoy";
        if (dias == 0) return "hoy";
        if (dias == 1) return "ayer";
        if (dias < 7) return "hace " + dias + " dias";

        long semanas = dias / 7;
        if (semanas < 5) return "hace " + semanas + (semanas == 1 ? " semana" : " semanas");

        long meses = ChronoUnit.MONTHS.between(fecha, ahora);
        if (meses < 12) return "hace " + Math.max(1, meses) + (meses == 1 ? " mes" : " meses");

        long anios = ChronoUnit.YEARS.between(fecha, ahora);
        return "hace " + Math.max(1, anios) + (anios == 1 ? " anio" : " anios");
    }
}
