package com.cleanforge.ui.views;

import com.cleanforge.core.model.OrganizationSuggestion;
import com.cleanforge.core.organizer.MoveResult;
import com.cleanforge.core.organizer.OrganizationExecutor;
import com.cleanforge.core.organizer.OrganizationMode;
import com.cleanforge.ui.AppState;
import com.cleanforge.ui.components.SelectableSuggestion;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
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

import java.util.List;
import java.util.Optional;

// Vista de organizacion: muestra el plan propuesto (origen -> destino) y deja
// aceptar todo, por grupo, o item por item. Nunca se aplica solo.
public final class OrganizationView extends VBox {

    private final AppState state;
    private final TableView<SelectableSuggestion> tabla = new TableView<>();
    private final ObservableList<SelectableSuggestion> filas = FXCollections.observableArrayList();
    private final ComboBox<OrganizationMode> selectorModo = new ComboBox<>();
    private final ComboBox<String> filtroGrupo = new ComboBox<>();
    private final Label resumen = new Label("Sin plan generado");
    private final Button botonAplicar = new Button("Aplicar plan");

    private static final String TODOS = "Todos los grupos";

    public OrganizationView(AppState state) {
        this.state = state;
        getStyleClass().add("content");
        setSpacing(14);

        Label titulo = new Label("Organizacion");
        titulo.getStyleClass().add("view-title");
        Label subtitulo = new Label(
                "Propuesta de reordenamiento para Escritorio, Descargas y Documentos. Solo mueve archivos, no borra nada.");
        subtitulo.getStyleClass().add("view-subtitle");

        construirTabla();

        selectorModo.getItems().setAll(OrganizationMode.values());
        selectorModo.setValue(OrganizationMode.AUTOMATICO);

        Button generar = new Button("Generar plan");
        generar.getStyleClass().addAll("button", "primary");
        generar.setOnAction(e -> generarPlan());

        filtroGrupo.getItems().add(TODOS);
        filtroGrupo.setValue(TODOS);
        filtroGrupo.setOnAction(e -> aplicarFiltro());

        Button aceptarGrupo = new Button("Aceptar grupo visible");
        aceptarGrupo.getStyleClass().addAll("button", "ghost");
        aceptarGrupo.setOnAction(e -> marcarVisibles(true));

        Button rechazarGrupo = new Button("Rechazar grupo visible");
        rechazarGrupo.getStyleClass().addAll("button", "ghost");
        rechazarGrupo.setOnAction(e -> marcarVisibles(false));

        botonAplicar.getStyleClass().addAll("button", "primary");
        botonAplicar.setOnAction(e -> confirmarYAplicar());
        botonAplicar.setDisable(true);

        Region separador = new Region();
        HBox.setHgrow(separador, Priority.ALWAYS);

        HBox controlesArriba = new HBox(10, new Label("Criterio:"), selectorModo, generar,
                new Label("Grupo:"), filtroGrupo, aceptarGrupo, rechazarGrupo);
        controlesArriba.setAlignment(Pos.CENTER_LEFT);

        HBox controlesAbajo = new HBox(10, separador, resumen, botonAplicar);
        controlesAbajo.setAlignment(Pos.CENTER_LEFT);

        VBox.setVgrow(tabla, Priority.ALWAYS);
        getChildren().addAll(new VBox(titulo, subtitulo), controlesArriba, tabla, controlesAbajo);
    }

    private void construirTabla() {
        tabla.setPlaceholder(new Label("Todavia no hay plan. Toca Generar plan."));

        TableColumn<SelectableSuggestion, Boolean> colSel = new TableColumn<>("");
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
                SelectableSuggestion fila = getTableRow().getItem();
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

        TableColumn<SelectableSuggestion, String> colArchivo = new TableColumn<>("Archivo");
        colArchivo.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getArchivo()));
        colArchivo.setPrefWidth(240);

        TableColumn<SelectableSuggestion, String> colActual = new TableColumn<>("Esta en");
        colActual.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getUbicacionActual()));
        colActual.setPrefWidth(260);
        colActual.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String valor, boolean vacio) {
                super.updateItem(valor, vacio);
                setText(vacio ? null : valor);
                setTooltip(vacio ? null : new Tooltip(valor));
            }
        });

        TableColumn<SelectableSuggestion, String> colPropuesta = new TableColumn<>("Se movera a");
        colPropuesta.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getUbicacionPropuesta()));
        colPropuesta.setPrefWidth(200);

        TableColumn<SelectableSuggestion, String> colMotivo = new TableColumn<>("Motivo");
        colMotivo.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getMotivo()));
        colMotivo.setPrefWidth(150);

        TableColumn<SelectableSuggestion, String> colGrupo = new TableColumn<>("Grupo");
        colGrupo.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getGrupo()));
        colGrupo.setPrefWidth(140);

        tabla.getColumns().addAll(List.of(colSel, colArchivo, colActual, colPropuesta, colMotivo, colGrupo));
        tabla.setItems(filas);
    }

    // ---- generacion del plan en background ----

    private void generarPlan() {
        state.setStatus("Analizando carpetas...");
        OrganizationMode modo = selectorModo.getValue();

        Task<List<OrganizationSuggestion>> tarea = new Task<>() {
            @Override
            protected List<OrganizationSuggestion> call() {
                return state.engine().buildOrganizationPlan(modo);
            }
        };

        tarea.setOnSucceeded(e -> {
            List<OrganizationSuggestion> plan = tarea.getValue();
            state.plan().setAll(plan);
            filas.setAll(plan.stream().map(SelectableSuggestion::new).toList());
            actualizarGrupos();
            actualizarResumen();
            state.setStatus("Plan generado: " + plan.size() + " archivos propuestos");
        });

        tarea.setOnFailed(e -> {
            Throwable causa = tarea.getException();
            state.setStatus("No se pudo generar el plan: "
                    + (causa == null ? "error desconocido" : causa.getMessage()));
        });

        Thread hilo = new Thread(tarea, "cleanforge-organize");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void actualizarGrupos() {
        filtroGrupo.getItems().setAll(TODOS);
        filas.stream()
                .map(SelectableSuggestion::getGrupo)
                .distinct()
                .sorted()
                .forEach(filtroGrupo.getItems()::add);
        filtroGrupo.setValue(TODOS);
        tabla.setItems(filas);
    }

    private void aplicarFiltro() {
        String grupo = filtroGrupo.getValue();
        if (grupo == null || grupo.equals(TODOS)) {
            tabla.setItems(filas);
        } else {
            tabla.setItems(filas.filtered(f -> f.getGrupo().equals(grupo)));
        }
    }

    // acepta o rechaza todo lo que se ve con el filtro actual
    private void marcarVisibles(boolean valor) {
        tabla.getItems().forEach(f -> f.setSelected(valor));
        tabla.refresh();
        actualizarResumen();
    }

    private void actualizarResumen() {
        long aceptados = filas.stream().filter(SelectableSuggestion::isSelected).count();
        resumen.setText(aceptados == 0
                ? "Sin cambios aceptados"
                : aceptados + " movimientos aceptados de " + filas.size());
        resumen.getStyleClass().setAll("status-text");
        botonAplicar.setDisable(aceptados == 0);
    }

    // ---- aplicacion con confirmacion explicita ----

    private void confirmarYAplicar() {
        List<OrganizationSuggestion> aceptadas = filas.stream()
                .filter(SelectableSuggestion::isSelected)
                .map(SelectableSuggestion::suggestion)
                .toList();
        if (aceptadas.isEmpty()) return;

        Alert confirmacion = new Alert(Alert.AlertType.CONFIRMATION);
        confirmacion.setTitle("Confirmar reorganizacion");
        confirmacion.setHeaderText(state.isDryRun() ? "Simulacion de reorganizacion" : "Confirmar movimientos");
        confirmacion.setContentText(OrganizationExecutor.confirmText(aceptadas, state.isDryRun()));
        aplicarEstilo(confirmacion);

        Optional<ButtonType> respuesta = confirmacion.showAndWait();
        if (respuesta.isEmpty() || respuesta.get() != ButtonType.OK) return;

        MoveResult resultado = new OrganizationExecutor().apply(aceptadas, state.isDryRun());
        state.setStatus(resultado.summaryText());

        Alert informe = new Alert(Alert.AlertType.INFORMATION);
        informe.setTitle("Reorganizacion terminada");
        informe.setHeaderText(state.isDryRun() ? "Simulacion completada" : "Archivos movidos");
        informe.setContentText(resultado.summaryText());
        aplicarEstilo(informe);
        informe.showAndWait();

        if (!resultado.wasDryRun() && !resultado.moved().isEmpty()) {
            filas.removeIf(f -> resultado.moved().contains(f.suggestion().currentPath()));
            // los archivos cambiaron de ruta: se lo avisamos al modelo para que las
            // rutas viejas dejen de figurar como detectadas en el dashboard
            state.model().registrarMovimiento(resultado.moved());
            actualizarResumen();
        }
    }

    private void aplicarEstilo(Alert alerta) {
        var hoja = getScene() == null ? null : getScene().getStylesheets();
        if (hoja != null) alerta.getDialogPane().getStylesheets().addAll(hoja);
        alerta.getDialogPane().getStyleClass().add("root");
    }
}
