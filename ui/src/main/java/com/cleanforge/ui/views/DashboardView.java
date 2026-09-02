package com.cleanforge.ui.views;

import com.cleanforge.core.model.ScanResult;
import com.cleanforge.core.safety.ActionSummary;
import com.cleanforge.ui.AppState;
import com.cleanforge.ui.components.ImpactBarList;
import com.cleanforge.ui.components.MetricCard;
import com.cleanforge.ui.components.SegmentedBar;
import com.cleanforge.ui.components.SelectableItem;
import com.cleanforge.ui.theme.HeatScale;
import com.cleanforge.ui.viewmodel.DashboardModel;

import javafx.beans.binding.Bindings;
import javafx.concurrent.Task;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

import java.time.format.DateTimeFormatter;
import java.util.List;

// Dashboard: cabecera + tira de metricas + dos graficos + tabla de sugerencias.
//
// Nada se redibuja a mano: todo cuelga de DashboardModel (capa observable), asi que
// cuando termina un escaneo, o el usuario borra u organiza archivos, la vista se
// actualiza sola. El escaneo corre en un Task para no bloquear el hilo de FX.
public final class DashboardView extends VBox {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final AppState state;
    private final DashboardModel model;

    private final ProgressBar progreso = new ProgressBar(0);
    private final Label etiquetaProgreso = new Label();
    private final Button botonEscanear = new Button("Escanear ahora");
    private final TableView<SelectableItem> tabla = new TableView<>();

    public DashboardView(AppState state) {
        this.state = state;
        this.model = state.model();

        getStyleClass().add("content");
        setSpacing(24);

        VBox raiz = new VBox(24,
                construirCabecera(),
                construirProgreso(),
                construirMetricas(),
                construirGraficos(),
                construirTabla());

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
    }

    // ---- cabecera: titulo + subtitulo de estado + boton primario ----

    private HBox construirCabecera() {
        Label titulo = new Label("CleanForge");
        titulo.getStyleClass().add("app-title");

        Label subtitulo = new Label();
        subtitulo.getStyleClass().addAll("app-subtitle", "mono");
        subtitulo.textProperty().bind(Bindings.createStringBinding(
                () -> {
                    String escaneado = ActionSummary.formatSize(model.espacioDetectadoProperty().get())
                            + " detectados";
                    var ultimo = model.ultimoEscaneoProperty().get();
                    String cuando = ultimo == null
                            ? "sin escaneos todavia"
                            : "ultimo escaneo " + ultimo.format(HORA);
                    return escaneado + "  -  " + cuando;
                },
                model.espacioDetectadoProperty(), model.ultimoEscaneoProperty()));

        VBox pila = new VBox(4, titulo, subtitulo);

        botonEscanear.getStyleClass().addAll("button", "primary");
        botonEscanear.setOnAction(e -> lanzarEscaneo());
        botonEscanear.disableProperty().bind(state.scanningProperty());

        Region separador = new Region();
        HBox.setHgrow(separador, Priority.ALWAYS);

        HBox fila = new HBox(pila, separador, botonEscanear);
        fila.setAlignment(Pos.CENTER_LEFT);
        return fila;
    }

    private VBox construirProgreso() {
        progreso.setMaxWidth(Double.MAX_VALUE);
        progreso.setVisible(false);
        progreso.setManaged(false);
        etiquetaProgreso.getStyleClass().add("status-text");
        etiquetaProgreso.setVisible(false);
        etiquetaProgreso.setManaged(false);
        return new VBox(6, etiquetaProgreso, progreso);
    }

    // Reparte columnas de ancho igual. Con GridPane porcentual las tarjetas siempre
    // entran en el ancho disponible; un HBox las dejaba en su ancho preferido y el
    // contenido se cortaba en pantallas angostas.
    private GridPane rejilla(int columnas, double espacio, Region... hijos) {
        GridPane grid = new GridPane();
        grid.setHgap(espacio);
        for (int i = 0; i < columnas; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(100.0 / columnas);
            cc.setFillWidth(true);
            grid.getColumnConstraints().add(cc);
        }
        for (int i = 0; i < hijos.length; i++) {
            hijos[i].setMaxWidth(Double.MAX_VALUE);
            GridPane.setHgrow(hijos[i], Priority.ALWAYS);
            grid.add(hijos[i], i, 0);
        }
        return grid;
    }

    // ---- tira de 4 metricas, todas bindeadas ----

    private GridPane construirMetricas() {
        MetricCard detectado = new MetricCard("Espacio detectado");
        detectado.bindValor(Bindings.createStringBinding(
                () -> ActionSummary.formatSize(model.espacioDetectadoProperty().get()),
                model.espacioDetectadoProperty()));
        detectado.bindNota(Bindings.createStringBinding(
                () -> "en " + model.archivosDetectadosProperty().get() + " archivos",
                model.archivosDetectadosProperty()));

        MetricCard liberado = new MetricCard("Espacio liberado");
        liberado.bindValor(Bindings.createStringBinding(
                () -> ActionSummary.formatSize(model.espacioLiberadoProperty().get()),
                model.espacioLiberadoProperty()));
        liberado.bindNota(Bindings.createStringBinding(
                () -> {
                    int n = model.archivosLiberadosProperty().get();
                    return n == 0 ? "nada liberado en esta sesion" : n + " archivos en esta sesion";
                },
                model.archivosLiberadosProperty()));

        MetricCard duplicados = new MetricCard("Duplicados");
        duplicados.bindValor(Bindings.createStringBinding(
                () -> model.duplicadosArchivosProperty().get() + " archivos",
                model.duplicadosArchivosProperty()));
        duplicados.bindNota(Bindings.createStringBinding(
                () -> ActionSummary.formatSize(model.duplicadosBytesProperty().get()) + " recuperables",
                model.duplicadosBytesProperty()));

        MetricCard sugerencias = new MetricCard("Sugerencias");
        sugerencias.bindValor(Bindings.createStringBinding(
                () -> model.sugerenciasPendientesProperty().get() + " pendientes",
                model.sugerenciasPendientesProperty()));
        sugerencias.bindNota(Bindings.createStringBinding(
                () -> model.altaPrioridadProperty().get() + " de alta prioridad",
                model.altaPrioridadProperty()));

        // la nota de sugerencias es un aviso de importancia: se tiñe con el nivel real
        model.altaPrioridadProperty().addListener((o, a, b) -> pintarAviso(sugerencias, b.intValue()));
        pintarAviso(sugerencias, model.altaPrioridadProperty().get());

        return rejilla(4, 16, detectado, liberado, duplicados, sugerencias);
    }

    // el aviso sube de nivel segun cuantas sugerencias urgentes haya de verdad
    private void pintarAviso(MetricCard tarjeta, int altas) {
        if (altas == 0) {
            tarjeta.aplicarCalorNota(null);
            return;
        }
        tarjeta.aplicarCalorNota(HeatScale.porCantidad(altas, 1, 10).claseCss());
    }

    // ---- fila de graficos ----

    private GridPane construirGraficos() {
        Label tituloDist = new Label("Distribucion de espacio");
        tituloDist.getStyleClass().add("card-title");
        VBox cajaDist = new VBox(20, tituloDist, new SegmentedBar(model.distribucion()));
        cajaDist.getStyleClass().add("card");

        Label tituloImpacto = new Label("Archivos con mas impacto");
        tituloImpacto.getStyleClass().add("card-title");
        VBox cajaImpacto = new VBox(20, tituloImpacto, new ImpactBarList(model.impacto()));
        cajaImpacto.getStyleClass().add("card");

        return rejilla(2, 16, cajaDist, cajaImpacto);
    }

    // ---- tabla de sugerencias ----

    private VBox construirTabla() {
        Label titulo = new Label("Sugerencias de limpieza");
        titulo.getStyleClass().add("card-title");

        tabla.setPlaceholder(new Label("Todavia no hay resultados. Toca Escanear ahora."));
        tabla.setItems(model.sugerencias());
        tabla.setPrefHeight(280);
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<SelectableItem, Boolean> colSel = new TableColumn<>("");
        colSel.setCellValueFactory(d -> d.getValue().selectedProperty());
        colSel.setCellFactory(c -> new TableCell<>() {
            private final CheckBox check = new CheckBox();
            @Override
            protected void updateItem(Boolean valor, boolean vacio) {
                super.updateItem(valor, vacio);
                if (vacio || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null);
                    return;
                }
                SelectableItem fila = getTableRow().getItem();
                check.setSelected(fila.isSelected());
                check.setOnAction(e -> fila.setSelected(check.isSelected()));
                setGraphic(check);
            }
        });
        colSel.setPrefWidth(36);
        colSel.setMaxWidth(36);
        colSel.setSortable(false);

        TableColumn<SelectableItem, String> colNombre = new TableColumn<>("NOMBRE");
        colNombre.setCellValueFactory(d -> new javafx.beans.property.SimpleStringProperty(
                d.getValue().getNombre()));
        colNombre.setPrefWidth(300);
        colNombre.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String valor, boolean vacio) {
                super.updateItem(valor, vacio);
                setText(vacio ? null : valor);
                if (!vacio && getTableRow() != null && getTableRow().getItem() != null) {
                    setTooltip(new Tooltip(getTableRow().getItem().getRuta()));
                }
            }
        });

        TableColumn<SelectableItem, String> colCategoria = new TableColumn<>("CATEGORIA");
        colCategoria.setCellValueFactory(d -> new javafx.beans.property.SimpleStringProperty(
                d.getValue().getCategoria()));
        colCategoria.setPrefWidth(170);

        TableColumn<SelectableItem, Long> colTamano = new TableColumn<>("TAMANO");
        colTamano.setCellValueFactory(d -> new javafx.beans.property.SimpleObjectProperty<>(
                d.getValue().getTamanoBytes()));
        colTamano.setPrefWidth(90);
        colTamano.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Long valor, boolean vacio) {
                super.updateItem(valor, vacio);
                getStyleClass().remove("mono");
                if (vacio || valor == null) { setText(null); return; }
                setText(ActionSummary.formatSize(valor));
                getStyleClass().add("mono");
            }
        });

        TableColumn<SelectableItem, String> colAcceso = new TableColumn<>("ULTIMO ACCESO");
        colAcceso.setCellValueFactory(d -> new javafx.beans.property.SimpleStringProperty(
                d.getValue().getUltimoAccesoRelativo()));
        colAcceso.setPrefWidth(130);
        colAcceso.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String valor, boolean vacio) {
                super.updateItem(valor, vacio);
                getStyleClass().remove("mono");
                if (vacio || valor == null) { setText(null); return; }
                setText(valor);
                getStyleClass().add("mono");
                if (getTableRow() != null && getTableRow().getItem() != null) {
                    setTooltip(new Tooltip("Fecha exacta: " + getTableRow().getItem().getUltimoAcceso()));
                }
            }
        });

        tabla.getColumns().addAll(List.of(colSel, colNombre, colCategoria, colTamano,
                colAcceso, columnaPrioridad()));

        VBox caja = new VBox(20, titulo, tabla);
        caja.getStyleClass().add("card");
        return caja;
    }

    // punto + etiqueta con la escala de calor: Alta / Media / Baja
    private TableColumn<SelectableItem, HeatScale> columnaPrioridad() {
        TableColumn<SelectableItem, HeatScale> col = new TableColumn<>("PRIORIDAD");
        col.setCellValueFactory(d -> new javafx.beans.property.SimpleObjectProperty<>(
                d.getValue().getPrioridad()));
        col.setPrefWidth(110);
        col.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(HeatScale valor, boolean vacio) {
                super.updateItem(valor, vacio);
                if (vacio || valor == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Circle punto = new Circle(3.5);
                punto.getStyleClass().add(switch (valor) {
                    case ALTA -> "heat-dot-high";
                    case MEDIA -> "heat-dot-mid";
                    case BAJA -> "heat-dot-low";
                });

                Label etiqueta = new Label(valor.etiqueta());
                etiqueta.getStyleClass().addAll("priority-label", valor.claseCss());

                HBox caja = new HBox(8, punto, etiqueta);
                caja.setAlignment(Pos.CENTER_LEFT);
                setGraphic(caja);
                setText(null);
            }
        });
        return col;
    }

    // ---- escaneo en background ----

    private void lanzarEscaneo() {
        state.scanningProperty().set(true);
        mostrarProgreso(true);
        progreso.setProgress(0);
        state.setStatus("Escaneando...");

        Task<List<ScanResult>> tarea = new Task<>() {
            @Override
            protected List<ScanResult> call() {
                return state.engine().scanAll((categoria, porcentaje) -> {
                    updateMessage("Analizando: " + categoria);
                    updateProgress(porcentaje, 100);
                });
            }
        };

        etiquetaProgreso.textProperty().bind(tarea.messageProperty());
        progreso.progressProperty().bind(tarea.progressProperty());

        tarea.setOnSucceeded(e -> {
            desligarProgreso();
            // pasa por el modelo: el dashboard entero se rearma solo desde aca
            model.registrarEscaneo(tarea.getValue());
            state.scanningProperty().set(false);
            mostrarProgreso(false);
            state.setStatus("Escaneo completo: "
                    + ActionSummary.formatSize(model.espacioDetectadoProperty().get()) + " detectados");
        });

        tarea.setOnFailed(e -> {
            desligarProgreso();
            state.scanningProperty().set(false);
            mostrarProgreso(false);
            Throwable causa = tarea.getException();
            state.setStatus("El escaneo fallo: " + (causa == null ? "error desconocido" : causa.getMessage()));
        });

        Thread hilo = new Thread(tarea, "cleanforge-scan");
        hilo.setDaemon(true); // que no impida cerrar la app
        hilo.start();
    }

    private void desligarProgreso() {
        etiquetaProgreso.textProperty().unbind();
        progreso.progressProperty().unbind();
    }

    private void mostrarProgreso(boolean visible) {
        progreso.setVisible(visible);
        progreso.setManaged(visible);
        etiquetaProgreso.setVisible(visible);
        etiquetaProgreso.setManaged(visible);
    }
}
