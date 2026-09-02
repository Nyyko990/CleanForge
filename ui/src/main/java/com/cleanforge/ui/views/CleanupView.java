package com.cleanforge.ui.views;

import com.cleanforge.core.model.DetectedItem;
import com.cleanforge.core.model.ScanResult;
import com.cleanforge.core.safety.ActionSummary;
import com.cleanforge.core.safety.DeletionResult;
import com.cleanforge.core.safety.TrashService;
import com.cleanforge.ui.AppState;
import com.cleanforge.ui.components.SelectableItem;
import com.cleanforge.ui.theme.HeatScale;

import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

import java.util.List;
import java.util.Optional;

// Vista de limpieza: tabla con checkboxes y borrado a papelera con confirmacion explicita.
public final class CleanupView extends VBox {

    private static final String TODAS = "Todas las categorias";

    private final AppState state;
    private final TableView<SelectableItem> tabla = new TableView<>();
    private final ObservableList<SelectableItem> filas = FXCollections.observableArrayList();
    private final ComboBox<String> filtroCategoria = new ComboBox<>();
    private final Label resumenSeleccion = new Label("Nada seleccionado");
    private final Button botonBorrar = new Button("Enviar a papelera");
    private final VBox banner = new VBox();

    public CleanupView(AppState state) {
        this.state = state;
        getStyleClass().add("content");
        setSpacing(14);

        Label titulo = new Label("Limpieza");
        titulo.getStyleClass().add("view-title");
        Label subtitulo = new Label("Revisa que se borra antes de confirmar. Todo va a la papelera del sistema.");
        subtitulo.getStyleClass().add("view-subtitle");

        construirBanner();
        construirTabla();

        filtroCategoria.getItems().add(TODAS);
        filtroCategoria.setValue(TODAS);
        filtroCategoria.setOnAction(e -> refrescarFilas());

        Button seleccionarTodo = new Button("Seleccionar todo");
        seleccionarTodo.getStyleClass().addAll("button", "ghost");
        seleccionarTodo.setOnAction(e -> marcarTodas(true));

        Button limpiarSeleccion = new Button("Deseleccionar todo");
        limpiarSeleccion.getStyleClass().addAll("button", "ghost");
        limpiarSeleccion.setOnAction(e -> marcarTodas(false));

        botonBorrar.getStyleClass().addAll("button", "danger");
        botonBorrar.setOnAction(e -> confirmarYBorrar());

        Region separador = new Region();
        HBox.setHgrow(separador, Priority.ALWAYS);
        HBox controles = new HBox(10, new Label("Categoria:"), filtroCategoria,
                seleccionarTodo, limpiarSeleccion, separador, resumenSeleccion, botonBorrar);
        controles.setAlignment(Pos.CENTER_LEFT);

        VBox.setVgrow(tabla, Priority.ALWAYS);
        getChildren().addAll(new VBox(titulo, subtitulo), banner, controles, tabla);

        state.results().addListener((javafx.collections.ListChangeListener<ScanResult>) c -> {
            actualizarCategorias();
            refrescarFilas();
        });
        state.dryRunProperty().addListener((o, a, b) -> actualizarBanner());
        actualizarBanner();
        refrescarFilas();
    }

    // banner que recuerda en que modo esta la app
    private void construirBanner() {
        banner.setFillWidth(true);
        actualizarBanner();
    }

    private void actualizarBanner() {
        banner.getChildren().clear();
        banner.getStyleClass().removeAll("banner-dryrun", "banner-active");
        if (state.isDryRun()) {
            banner.getStyleClass().add("banner-dryrun");
            banner.getChildren().add(new Label(
                    "Modo simulacion activo: se te muestra que pasaria, pero no se borra nada."));
        } else {
            banner.getStyleClass().add("banner-active");
            banner.getChildren().add(new Label(
                    "Modo activo: los elementos confirmados se envian a la papelera del sistema."));
        }
    }

    private void construirTabla() {
        tabla.setPlaceholder(new Label("Todavia no hay resultados. Escanea desde el Dashboard."));
        tabla.setEditable(true);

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
                check.selectedProperty().unbind();
                check.setSelected(fila.isSelected());
                check.setOnAction(e -> {
                    fila.setSelected(check.isSelected());
                    actualizarResumen();
                });
                setGraphic(check);
            }
        });
        colSel.setPrefWidth(42);
        colSel.setSortable(false);

        TableColumn<SelectableItem, String> colNombre = new TableColumn<>("Nombre");
        colNombre.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getNombre()));
        colNombre.setPrefWidth(230);

        TableColumn<SelectableItem, String> colRuta = new TableColumn<>("Ruta");
        colRuta.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getRuta()));
        colRuta.setPrefWidth(320);
        // la ruta completa suele no entrar, la mostramos en tooltip
        colRuta.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String valor, boolean vacio) {
                super.updateItem(valor, vacio);
                setText(vacio ? null : valor);
                setTooltip(vacio ? null : new Tooltip(valor));
            }
        });

        TableColumn<SelectableItem, String> colCategoria = new TableColumn<>("Categoria");
        colCategoria.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getCategoria()));
        colCategoria.setPrefWidth(140);

        TableColumn<SelectableItem, Long> colTamano = new TableColumn<>("TAMANO");
        colTamano.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getTamanoBytes()));
        colTamano.setPrefWidth(95);
        // el tamaño lleva ademas el nivel de calor por severidad: grande pesa mas que chico
        colTamano.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Long valor, boolean vacio) {
                super.updateItem(valor, vacio);
                getStyleClass().removeAll("mono", "heat-low", "heat-mid", "heat-high");
                if (vacio || valor == null) {
                    setText(null);
                    return;
                }
                setText(ActionSummary.formatSize(valor));
                getStyleClass().addAll("mono", HeatScale.porTamano(valor).claseCss());
            }
        });

        TableColumn<SelectableItem, String> colAcceso = new TableColumn<>("ULTIMO ACCESO");
        colAcceso.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getUltimoAccesoRelativo()));
        colAcceso.setPrefWidth(120);
        colAcceso.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String valor, boolean vacio) {
                super.updateItem(valor, vacio);
                getStyleClass().remove("mono");
                if (vacio || valor == null) {
                    setText(null);
                    return;
                }
                setText(valor);
                getStyleClass().add("mono");
                if (getTableRow() != null && getTableRow().getItem() != null) {
                    setTooltip(new Tooltip("Fecha exacta: " + getTableRow().getItem().getUltimoAcceso()));
                }
            }
        });

        tabla.getColumns().addAll(List.of(colSel, colNombre, colRuta, colCategoria,
                colTamano, colAcceso, columnaPrioridad()));
        tabla.setItems(filas);
    }

    // Prioridad con la escala de calor: reemplaza a la columna Score numerica.
    // Los cortes son los mismos que antes (70 / 40), solo cambia como se lee.
    private TableColumn<SelectableItem, HeatScale> columnaPrioridad() {
        TableColumn<SelectableItem, HeatScale> col = new TableColumn<>("PRIORIDAD");
        col.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getPrioridad()));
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

    private void actualizarCategorias() {
        String seleccionActual = filtroCategoria.getValue();
        filtroCategoria.getItems().setAll(TODAS);
        state.results().stream()
                .filter(r -> !r.items().isEmpty())
                .map(ScanResult::category)
                .forEach(filtroCategoria.getItems()::add);
        filtroCategoria.setValue(
                filtroCategoria.getItems().contains(seleccionActual) ? seleccionActual : TODAS);
    }

    private void refrescarFilas() {
        String categoria = filtroCategoria.getValue();
        filas.clear();
        for (ScanResult resultado : state.results()) {
            if (categoria != null && !categoria.equals(TODAS) && !categoria.equals(resultado.category())) {
                continue;
            }
            for (DetectedItem item : resultado.itemsByPriority()) {
                SelectableItem fila = new SelectableItem(item, resultado.category());
                fila.selectedProperty().addListener((o, a, b) -> actualizarResumen());
                filas.add(fila);
            }
        }
        actualizarResumen();
    }

    private void marcarTodas(boolean valor) {
        filas.forEach(f -> f.setSelected(valor));
        tabla.refresh();
        actualizarResumen();
    }

    private void actualizarResumen() {
        List<SelectableItem> seleccionadas = seleccionadas();
        long bytes = seleccionadas.stream().mapToLong(SelectableItem::getTamanoBytes).sum();
        resumenSeleccion.setText(seleccionadas.isEmpty()
                ? "Nada seleccionado"
                : seleccionadas.size() + " seleccionados - " + ActionSummary.formatSize(bytes));
        resumenSeleccion.getStyleClass().setAll("status-text");
        botonBorrar.setDisable(seleccionadas.isEmpty());
    }

    private List<SelectableItem> seleccionadas() {
        return filas.stream().filter(SelectableItem::isSelected).toList();
    }

    // ---- borrado con confirmacion explicita ----

    private void confirmarYBorrar() {
        List<SelectableItem> seleccionadas = seleccionadas();
        if (seleccionadas.isEmpty()) return;

        List<DetectedItem> items = seleccionadas.stream().map(SelectableItem::item).toList();
        TrashService papelera = new TrashService();
        ActionSummary resumen = papelera.preview(items, state.isDryRun());

        Alert confirmacion = new Alert(Alert.AlertType.CONFIRMATION);
        confirmacion.setTitle("Confirmar limpieza");
        confirmacion.setHeaderText(state.isDryRun() ? "Simulacion de limpieza" : "Confirmar envio a papelera");
        confirmacion.setContentText(resumen.confirmText()
                + System.lineSeparator() + System.lineSeparator()
                + "Nada se borra de forma permanente: todo se puede recuperar desde la papelera.");
        aplicarEstilo(confirmacion);

        Optional<ButtonType> respuesta = confirmacion.showAndWait();
        if (respuesta.isEmpty() || respuesta.get() != ButtonType.OK) return;

        DeletionResult resultado = papelera.deleteAll(items, state.isDryRun());
        state.setStatus(resultado.summaryText());

        Alert informe = new Alert(Alert.AlertType.INFORMATION);
        informe.setTitle("Limpieza terminada");
        informe.setHeaderText(state.isDryRun() ? "Simulacion completada" : "Limpieza completada");
        informe.setContentText(resultado.summaryText());
        aplicarEstilo(informe);
        informe.showAndWait();

        // En modo real los items borrados ya no existen. Se lo avisamos al modelo en vez
        // de tocar la tabla a mano: el modelo los saca de los resultados y con eso se
        // actualizan solos el dashboard, los reportes y esta misma tabla.
        if (!resultado.wasDryRun() && !resultado.deleted().isEmpty()) {
            state.model().registrarBorrado(resultado.deleted(), resultado.freedBytes());
            actualizarResumen();
        }
    }

    // los dialogos son ventanas aparte, hay que pasarles la hoja de estilos a mano
    private void aplicarEstilo(Alert alerta) {
        var hoja = getScene() == null ? null : getScene().getStylesheets();
        if (hoja != null) alerta.getDialogPane().getStylesheets().addAll(hoja);
        alerta.getDialogPane().getStyleClass().add("root");
    }
}
