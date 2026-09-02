package com.cleanforge.ui.views;

import com.cleanforge.core.safety.ActionSummary;
import com.cleanforge.ui.AppState;
import com.cleanforge.ui.components.SelectableItem;
import com.cleanforge.ui.theme.HeatScale;
import com.cleanforge.ui.viewmodel.CategorySlice;
import com.cleanforge.ui.viewmodel.DashboardModel;

import javafx.beans.binding.Bindings;
import javafx.collections.ListChangeListener;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

import java.util.Comparator;

// Reportes: lectura del estado actual, sin acciones. Todo sale de la capa observable,
// asi que se mantiene al dia con lo que se escanea, borra u organiza en la sesion.
public final class ReportsView extends VBox {

    private final DashboardModel model;

    private final VBox desglose = new VBox(12);
    private final VBox urgentes = new VBox(10);

    public ReportsView(AppState state) {
        this.model = state.model();

        getStyleClass().add("content");
        setSpacing(24);

        Label titulo = new Label("Reportes");
        titulo.getStyleClass().add("view-title");
        Label subtitulo = new Label("Resumen de lo detectado y de lo que ya recuperaste en esta sesion");
        subtitulo.getStyleClass().add("view-subtitle");

        VBox raiz = new VBox(24,
                new VBox(titulo, subtitulo),
                construirResumen(),
                construirDesglose(),
                construirUrgentes());

        ScrollPane scroll = new ScrollPane(raiz);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        // fitToWidth solo estira el contenido, no lo achica: sin fijar tambien el ancho
        // maximo al viewport las tarjetas se quedan en su ancho preferido y se cortan.
        scroll.viewportBoundsProperty().addListener((o, a, b) -> {
            raiz.setPrefWidth(b.getWidth());
            raiz.setMaxWidth(b.getWidth());
        });
        VBox.setVgrow(scroll, Priority.ALWAYS);
        getChildren().add(scroll);

        model.distribucion().addListener((ListChangeListener<CategorySlice>) c -> refrescarDesglose());
        model.sugerencias().addListener((ListChangeListener<SelectableItem>) c -> refrescarUrgentes());
        refrescarDesglose();
        refrescarUrgentes();
    }

    // ---- linea de totales ----

    private VBox construirResumen() {
        Label tituloCard = new Label("Balance de la sesion");
        tituloCard.getStyleClass().add("card-title");

        HBox fila = new HBox(40,
                dato("Detectado", Bindings.createStringBinding(
                        () -> ActionSummary.formatSize(model.espacioDetectadoProperty().get()),
                        model.espacioDetectadoProperty())),
                dato("Liberado", Bindings.createStringBinding(
                        () -> ActionSummary.formatSize(model.espacioLiberadoProperty().get()),
                        model.espacioLiberadoProperty())),
                dato("Archivos organizados", Bindings.createStringBinding(
                        () -> String.valueOf(model.archivosOrganizadosProperty().get()),
                        model.archivosOrganizadosProperty())),
                dato("Sugerencias abiertas", Bindings.createStringBinding(
                        () -> String.valueOf(model.sugerenciasPendientesProperty().get()),
                        model.sugerenciasPendientesProperty())));

        VBox caja = new VBox(20, tituloCard, fila);
        caja.getStyleClass().add("card");
        return caja;
    }

    private VBox dato(String etiqueta, javafx.beans.binding.StringBinding valor) {
        Label lbl = new Label(etiqueta.toUpperCase());
        lbl.getStyleClass().add("metric-label");
        Label val = new Label();
        val.getStyleClass().addAll("metric-value", "mono");
        val.textProperty().bind(valor);
        return new VBox(val, lbl);
    }

    // ---- desglose por categoria ----

    private VBox construirDesglose() {
        Label tituloCard = new Label("Desglose por categoria");
        tituloCard.getStyleClass().add("card-title");
        VBox caja = new VBox(20, tituloCard, desglose);
        caja.getStyleClass().add("card");
        return caja;
    }

    private void refrescarDesglose() {
        desglose.getChildren().clear();
        if (model.distribucion().isEmpty()) {
            Label vacio = new Label("Sin datos todavia. Escanea desde el Dashboard.");
            vacio.getStyleClass().add("muted");
            desglose.getChildren().add(vacio);
            return;
        }

        for (CategorySlice porcion : model.distribucion()) {
            Circle punto = new Circle(4);
            punto.setStyle("-fx-fill: " + porcion.colorHex() + ";");

            Label nombre = new Label(porcion.categoria());
            nombre.getStyleClass().add("legend-label");

            Region separador = new Region();
            HBox.setHgrow(separador, Priority.ALWAYS);

            Label archivos = new Label(porcion.archivos() + " archivos");
            archivos.getStyleClass().addAll("mono", "legend-value");
            archivos.setMinWidth(110);
            archivos.setAlignment(Pos.CENTER_RIGHT);

            Label porcentaje = new Label(String.format("%.0f%%", porcion.fraccion() * 100));
            porcentaje.getStyleClass().addAll("mono", "legend-value");
            porcentaje.setMinWidth(50);
            porcentaje.setAlignment(Pos.CENTER_RIGHT);

            Label bytes = new Label(ActionSummary.formatSize(porcion.bytes()));
            bytes.getStyleClass().addAll("mono", "legend-value");
            bytes.setMinWidth(80);
            bytes.setAlignment(Pos.CENTER_RIGHT);

            HBox fila = new HBox(12, punto, nombre, separador, archivos, porcentaje, bytes);
            fila.setAlignment(Pos.CENTER_LEFT);
            desglose.getChildren().add(fila);
        }
    }

    // ---- lo mas urgente, con la escala de calor ----

    private VBox construirUrgentes() {
        Label tituloCard = new Label("Prioridad alta");
        tituloCard.getStyleClass().add("card-title");
        VBox caja = new VBox(20, tituloCard, urgentes);
        caja.getStyleClass().add("card");
        return caja;
    }

    private void refrescarUrgentes() {
        urgentes.getChildren().clear();

        var altas = model.sugerencias().stream()
                .filter(s -> s.getPrioridad() == HeatScale.ALTA)
                .sorted(Comparator.comparingLong(SelectableItem::getTamanoBytes).reversed())
                .limit(8)
                .toList();

        if (altas.isEmpty()) {
            Label vacio = new Label(model.sinDatos()
                    ? "Sin datos todavia. Escanea desde el Dashboard."
                    : "Nada de prioridad alta pendiente.");
            vacio.getStyleClass().add("muted");
            urgentes.getChildren().add(vacio);
            return;
        }

        for (SelectableItem fila : altas) {
            Circle punto = new Circle(3.5);
            punto.getStyleClass().add("heat-dot-high");

            Label nombre = new Label(fila.getNombre());
            nombre.getStyleClass().add("legend-label");

            Label categoria = new Label(fila.getCategoria());
            categoria.getStyleClass().add("muted");

            Region separador = new Region();
            HBox.setHgrow(separador, Priority.ALWAYS);

            Label tamano = new Label(ActionSummary.formatSize(fila.getTamanoBytes()));
            tamano.getStyleClass().addAll("mono", "legend-value");
            tamano.setMinWidth(80);
            tamano.setAlignment(Pos.CENTER_RIGHT);

            HBox caja = new HBox(12, punto, nombre, categoria, separador, tamano);
            caja.setAlignment(Pos.CENTER_LEFT);
            urgentes.getChildren().add(caja);
        }
    }
}
