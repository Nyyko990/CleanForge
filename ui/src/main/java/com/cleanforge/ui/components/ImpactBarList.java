package com.cleanforge.ui.components;

import com.cleanforge.core.safety.ActionSummary;
import com.cleanforge.ui.theme.Tokens;
import com.cleanforge.ui.viewmodel.ImpactEntry;

import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

// Ranking horizontal "archivos con mas impacto".
// Aca la escala de calor SI aplica: la barra se tiñe por tamaño (chico/medio/grande),
// que es exactamente una gradiente de impacto.
public final class ImpactBarList extends VBox {

    private static final double ANCHO_NOMBRE = 150;
    private static final double ANCHO_VALOR = 62;
    private static final double ALTO_BARRA = 10;

    public ImpactBarList(ObservableList<ImpactEntry> datos) {
        setSpacing(14);
        datos.addListener((ListChangeListener<ImpactEntry>) c -> redibujar(datos));
        redibujar(datos);
    }

    private void redibujar(ObservableList<ImpactEntry> datos) {
        getChildren().clear();

        if (datos.isEmpty()) {
            Label vacio = new Label("Sin datos todavia");
            vacio.getStyleClass().add("muted");
            getChildren().add(vacio);
            return;
        }

        for (ImpactEntry entrada : datos) {
            getChildren().add(fila(entrada));
        }
    }

    private HBox fila(ImpactEntry entrada) {
        Label nombre = new Label(recortar(entrada.nombre()));
        nombre.getStyleClass().add("impact-name");
        nombre.setMinWidth(ANCHO_NOMBRE);
        nombre.setPrefWidth(ANCHO_NOMBRE);
        nombre.setMaxWidth(ANCHO_NOMBRE);
        nombre.setTooltip(new Tooltip(entrada.ruta().toString()));

        // pista de fondo + relleno proporcional al item mas grande del ranking
        HBox pista = new HBox();
        pista.getStyleClass().add("impact-track");
        pista.setMinHeight(ALTO_BARRA);
        pista.setPrefHeight(ALTO_BARRA);
        pista.setMaxHeight(ALTO_BARRA);
        HBox.setHgrow(pista, Priority.ALWAYS);

        Region relleno = new Region();
        relleno.setStyle("-fx-background-color: " + entrada.calor().hex() + "; -fx-background-radius: 5;");
        relleno.setMinWidth(0);
        relleno.prefWidthProperty().bind(pista.widthProperty().multiply(Math.max(0.02, entrada.fraccion())));
        relleno.maxWidthProperty().bind(relleno.prefWidthProperty());
        pista.getChildren().add(relleno);

        Label valor = new Label(ActionSummary.formatSize(entrada.bytes()));
        valor.getStyleClass().addAll("mono", "impact-value");
        valor.setMinWidth(ANCHO_VALOR);
        valor.setAlignment(Pos.CENTER_RIGHT);

        HBox fila = new HBox(16, nombre, pista, valor);
        fila.setAlignment(Pos.CENTER_LEFT);
        Tooltip.install(pista, new Tooltip(entrada.ruta() + System.lineSeparator()
                + ActionSummary.formatSize(entrada.bytes()) + " - impacto " + entrada.calor().etiqueta()));
        return fila;
    }

    // los nombres largos empujan la barra y descuadran la fila
    private String recortar(String texto) {
        if (texto == null) return "";
        return texto.length() <= 22 ? texto : texto.substring(0, 19) + "...";
    }

    // color de reserva por si alguna vez se pinta sin dato de calor
    static String colorNeutro() {
        return Tokens.BORDER_DEFAULT;
    }
}
