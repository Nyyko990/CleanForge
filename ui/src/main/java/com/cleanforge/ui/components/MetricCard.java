package com.cleanforge.ui.components;

import javafx.beans.value.ObservableValue;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

// Tarjeta de la tira de metricas: etiqueta chica arriba, valor grande, nota abajo.
// El valor y la nota se bindean a la capa observable, asi la tarjeta se actualiza sola.
public final class MetricCard extends VBox {

    private final Label valor = new Label("-");
    private final Label nota = new Label("");

    public MetricCard(String etiqueta) {
        getStyleClass().add("metric-card");
        setSpacing(0);

        Label lbl = new Label(etiqueta.toUpperCase());
        lbl.getStyleClass().add("metric-label");

        valor.getStyleClass().addAll("metric-value", "mono");
        nota.getStyleClass().add("metric-note");

        getChildren().addAll(lbl, valor, nota);
        HBox.setHgrow(this, Priority.ALWAYS);
        setMaxWidth(Double.MAX_VALUE);
    }

    public MetricCard bindValor(ObservableValue<String> fuente) {
        valor.textProperty().bind(fuente);
        return this;
    }

    public MetricCard bindNota(ObservableValue<String> fuente) {
        nota.textProperty().bind(fuente);
        return this;
    }

    // marca la nota con un nivel de la escala de calor (ej: "9 de alta prioridad")
    public void aplicarCalorNota(String claseCss) {
        nota.getStyleClass().removeAll("heat-low", "heat-mid", "heat-high");
        if (claseCss != null) nota.getStyleClass().add(claseCss);
    }

    public Label notaLabel() {
        return nota;
    }
}
