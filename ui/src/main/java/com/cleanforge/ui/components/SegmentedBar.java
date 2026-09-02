package com.cleanforge.ui.components;

import com.cleanforge.core.safety.ActionSummary;
import com.cleanforge.ui.theme.Tokens;
import com.cleanforge.ui.viewmodel.CategorySlice;

import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

// Barra horizontal segmentada (espacio por categoria) + leyenda debajo.
// Los segmentos llevan COLOR DE CATEGORIA, no la escala de calor: son grupos
// distintos, no niveles de gravedad, y teñirlos de amarillo-naranja-rojo haria
// leer "archivos grandes" como si fuera peor que "temporales".
public final class SegmentedBar extends VBox {

    private static final double ALTO_BARRA = 16;

    private final HBox pista = new HBox();
    private final VBox leyenda = new VBox(8);
    private final Label vacio = new Label("Sin datos todavia");

    public SegmentedBar(ObservableList<CategorySlice> datos) {
        setSpacing(20);

        pista.setMinHeight(ALTO_BARRA);
        pista.setPrefHeight(ALTO_BARRA);
        pista.setMaxHeight(ALTO_BARRA);
        pista.getStyleClass().add("segmented-track");

        vacio.getStyleClass().add("muted");

        getChildren().addAll(pista, leyenda);

        datos.addListener((ListChangeListener<CategorySlice>) c -> redibujar(datos));
        redibujar(datos);
    }

    private void redibujar(ObservableList<CategorySlice> datos) {
        pista.getChildren().clear();
        leyenda.getChildren().clear();

        if (datos.isEmpty()) {
            Region relleno = new Region();
            relleno.setStyle("-fx-background-color: " + Tokens.BG_SURFACE_RAISED + ";");
            HBox.setHgrow(relleno, Priority.ALWAYS);
            pista.getChildren().add(relleno);
            leyenda.getChildren().add(vacio);
            return;
        }

        for (CategorySlice porcion : datos) {
            // el ancho sigue la fraccion del total: se rebindea solo al cambiar el tamaño
            Region segmento = new Region();
            segmento.setStyle("-fx-background-color: " + porcion.colorHex() + ";");
            segmento.setMinWidth(0);
            segmento.prefWidthProperty().bind(pista.widthProperty().multiply(porcion.fraccion()));
            segmento.maxWidthProperty().bind(segmento.prefWidthProperty());
            Tooltip.install(segmento, new Tooltip(porcion.categoria() + " - "
                    + ActionSummary.formatSize(porcion.bytes()) + " en " + porcion.archivos() + " archivos"));
            pista.getChildren().add(segmento);

            leyenda.getChildren().add(filaLeyenda(porcion));
        }
    }

    private HBox filaLeyenda(CategorySlice porcion) {
        Circle punto = new Circle(4);
        punto.setStyle("-fx-fill: " + porcion.colorHex() + ";");

        Label nombre = new Label(porcion.categoria());
        nombre.getStyleClass().add("legend-label");

        Region separador = new Region();
        HBox.setHgrow(separador, Priority.ALWAYS);

        Label valor = new Label(ActionSummary.formatSize(porcion.bytes()));
        valor.getStyleClass().addAll("mono", "legend-value");

        StackPane cajaPunto = new StackPane(punto);
        cajaPunto.setMinWidth(10);

        HBox fila = new HBox(8, cajaPunto, nombre, separador, valor);
        fila.setAlignment(Pos.CENTER_LEFT);
        return fila;
    }
}
