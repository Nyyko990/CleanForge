package com.cleanforge.ui.views;

import com.cleanforge.core.config.ScanConfig;
import com.cleanforge.core.safety.ExclusionList;
import com.cleanforge.core.safety.TrashService;
import com.cleanforge.ui.AppState;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.nio.file.Path;
import java.util.Optional;

// Ajustes: umbrales del escaneo, modo dry-run y la lista de rutas protegidas.
public final class SettingsView extends VBox {

    private final AppState state;

    public SettingsView(AppState state) {
        this.state = state;
        getStyleClass().add("content");
        setSpacing(16);

        Label titulo = new Label("Ajustes");
        titulo.getStyleClass().add("view-title");
        Label subtitulo = new Label("Umbrales de deteccion y modo de ejecucion");
        subtitulo.getStyleClass().add("view-subtitle");

        getChildren().addAll(new VBox(titulo, subtitulo),
                tarjetaModo(), tarjetaUmbrales(), tarjetaExclusiones());
    }

    // ---- modo dry-run ----

    private VBox tarjetaModo() {
        Label encabezado = new Label("Modo de ejecucion");
        encabezado.getStyleClass().add("section-title");

        CheckBox checkDryRun = new CheckBox("Modo simulacion (dry-run)");
        checkDryRun.setSelected(state.isDryRun());

        Label ayuda = new Label(
                "Con simulacion activa CleanForge te muestra exactamente que pasaria, pero no toca ningun archivo.");
        ayuda.getStyleClass().add("stat-label");
        ayuda.setWrapText(true);

        Label soporte = new Label(TrashService.trashSupported()
                ? "Papelera del sistema: disponible."
                : "Atencion: este sistema no expone papelera. El modo activo va a fallar de forma segura.");
        soporte.getStyleClass().add("stat-label");
        soporte.setWrapText(true);

        // desactivar el dry-run es la unica accion que habilita borrados reales: pedimos confirmacion
        checkDryRun.setOnAction(e -> {
            if (!checkDryRun.isSelected()) {
                Alert confirmacion = new Alert(Alert.AlertType.WARNING,
                        "Vas a desactivar la simulacion. A partir de ahora las acciones que confirmes "
                        + "van a enviar archivos a la papelera de verdad.",
                        ButtonType.CANCEL, ButtonType.OK);
                confirmacion.setTitle("Activar modo real");
                confirmacion.setHeaderText("Desactivar simulacion");
                var hoja = getScene() == null ? null : getScene().getStylesheets();
                if (hoja != null) confirmacion.getDialogPane().getStylesheets().addAll(hoja);

                Optional<ButtonType> respuesta = confirmacion.showAndWait();
                if (respuesta.isEmpty() || respuesta.get() != ButtonType.OK) {
                    checkDryRun.setSelected(true);
                    return;
                }
            }
            state.dryRunProperty().set(checkDryRun.isSelected());
            state.setStatus(checkDryRun.isSelected()
                    ? "Modo simulacion activo"
                    : "Modo real activo: las acciones confirmadas van a la papelera");
        });

        VBox caja = new VBox(9, encabezado, checkDryRun, ayuda, soporte);
        caja.getStyleClass().add("card");
        return caja;
    }

    // ---- umbrales ----

    private VBox tarjetaUmbrales() {
        Label encabezado = new Label("Umbrales de deteccion");
        encabezado.getStyleClass().add("section-title");

        Spinner<Integer> meses = new Spinner<>(1, 60, state.config().unusedMonths());
        meses.setPrefWidth(90);
        Spinner<Integer> tamanoMb = new Spinner<>(10, 100_000,
                (int) (state.config().largeFileThreshold() / ScanConfig.MB));
        tamanoMb.setPrefWidth(110);

        meses.valueProperty().addListener((o, a, b) ->
                state.setConfig(state.config().withUnusedMonths(b)));
        tamanoMb.valueProperty().addListener((o, a, b) ->
                state.setConfig(state.config().withLargeFileThreshold(b * ScanConfig.MB)));

        HBox filaMeses = new HBox(10, new Label("Sin uso durante (meses):"), meses);
        filaMeses.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        HBox filaTamano = new HBox(10, new Label("Archivo grande a partir de (MB):"), tamanoMb);
        filaTamano.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        VBox caja = new VBox(11, encabezado, filaMeses, filaTamano);
        caja.getStyleClass().add("card");
        return caja;
    }

    // ---- exclusiones ----

    private VBox tarjetaExclusiones() {
        Label encabezado = new Label("Rutas protegidas");
        encabezado.getStyleClass().add("section-title");

        Label ayuda = new Label(
                "Lista fija del sistema. CleanForge nunca borra ni mueve nada dentro de estas rutas.");
        ayuda.getStyleClass().add("stat-label");
        ayuda.setWrapText(true);

        TextArea listado = new TextArea(String.join(System.lineSeparator(),
                ExclusionList.rutasProtegidas().stream().map(Path::toString).toList()));
        listado.setEditable(false);
        listado.setPrefRowCount(8);
        listado.setWrapText(false);

        ScrollPane scroll = new ScrollPane(listado);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        VBox caja = new VBox(9, encabezado, ayuda, listado);
        caja.getStyleClass().add("card");
        VBox.setVgrow(caja, Priority.ALWAYS);
        return caja;
    }
}
