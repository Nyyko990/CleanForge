package com.cleanforge.ui;

import com.cleanforge.core.platform.Platforms;
import com.cleanforge.ui.theme.Fonts;
import com.cleanforge.ui.views.CleanupView;
import com.cleanforge.ui.views.DashboardView;
import com.cleanforge.ui.views.OrganizationView;
import com.cleanforge.ui.views.ReportsView;
import com.cleanforge.ui.views.SettingsView;

import javafx.application.Application;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.geometry.Rectangle2D;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.LinkedHashMap;
import java.util.Map;

// Ventana principal: rail de iconos de 88px + area de contenido + barra de estado.
public final class CleanForgeApp extends Application {

    private final AppState state = new AppState();
    private final StackPane contenedor = new StackPane();
    private final Map<String, Button> chips = new LinkedHashMap<>();

    // tamaño de referencia del diseño; la ventana real se acota a la pantalla
    private static final double ANCHO_DISENO = 1440;
    private static final double ALTO_DISENO = 900;

    // clave interna -> monograma de 2 letras que se ve en el rail
    private static final Map<String, String> MONOGRAMAS = Map.of(
            "Dashboard", "DB",
            "Limpieza", "CL",
            "Organizacion", "OR",
            "Reportes", "RP",
            "Ajustes", "AJ");

    @Override
    public void start(Stage stage) {
        // Las fuentes se cargan ANTES de armar la Scene: si el CSS se resuelve primero,
        // las familias todavia no existen y JavaFX cae a la fuente por defecto.
        Fonts.cargar();

        BorderPane raiz = new BorderPane();

        Map<String, Region> vistas = new LinkedHashMap<>();
        vistas.put("Dashboard", new DashboardView(state));
        vistas.put("Limpieza", new CleanupView(state));
        vistas.put("Organizacion", new OrganizationView(state));
        vistas.put("Reportes", new ReportsView(state));
        vistas.put("Ajustes", new SettingsView(state));

        raiz.setLeft(construirRail(vistas));
        raiz.setCenter(contenedor);
        raiz.setBottom(construirBarraEstado());

        mostrar(vistas, "Dashboard");

        // No le pedimos un tamaño a la Scene y despues dimensionamos el Stage.
        //
        // Por que: en Windows con escalado (125% aca) el tamaño pedido a la Scene y el
        // que termina teniendo la ventana no coinciden, y la escena queda mas ancha que
        // el area cliente: el layout es correcto pero el sistema recorta lo que sobra.
        // Dejando que la ventana mande y que la escena herede su tamaño real, el
        // desajuste desaparece con cualquier escala. El layout ya es fluido y se acomoda.
        Scene escena = new Scene(raiz);
        var hoja = getClass().getResource("/css/cleanforge.css");
        if (hoja != null) escena.getStylesheets().add(hoja.toExternalForm());

        stage.setTitle("CleanForge");
        stage.setScene(escena);
        stage.setMinWidth(720);
        stage.setMinHeight(520);
        stage.show();

        // ya mostrada, la ajustamos al area util del escritorio (sin tapar la barra de
        // tareas). Nunca mas grande que el tamaño de diseño.
        Rectangle2D area = Screen.getPrimary().getVisualBounds();
        double ancho = Math.min(ANCHO_DISENO, area.getWidth());
        double alto = Math.min(ALTO_DISENO, area.getHeight());
        stage.setWidth(ancho);
        stage.setHeight(alto);
        stage.setX(area.getMinX() + (area.getWidth() - ancho) / 2);
        stage.setY(area.getMinY() + (area.getHeight() - alto) / 2);
    }

    // rail de 88px: marca arriba, chips de navegacion, ajustes al pie
    private VBox construirRail(Map<String, Region> vistas) {
        VBox rail = new VBox();
        rail.getStyleClass().add("rail");
        rail.setAlignment(Pos.TOP_CENTER);

        Label monograma = new Label("CF");
        StackPane marca = new StackPane(monograma);
        marca.getStyleClass().add("logo-mark");
        Tooltip.install(marca, new Tooltip("CleanForge"));

        Region espacioMarca = new Region();
        espacioMarca.setMinHeight(20);

        rail.getChildren().addAll(marca, espacioMarca);

        // los cuatro principales van arriba
        for (String nombre : vistas.keySet()) {
            if (nombre.equals("Ajustes")) continue;
            rail.getChildren().add(chip(nombre, vistas));
        }

        Region relleno = new Region();
        VBox.setVgrow(relleno, Priority.ALWAYS);
        rail.getChildren().add(relleno);

        // Ajustes queda al pie, separado: no es navegacion de trabajo, pero tiene que
        // seguir siendo alcanzable porque ahi vive el interruptor del modo simulacion.
        rail.getChildren().add(chip("Ajustes", vistas));

        Label plataforma = new Label(Platforms.current().name());
        plataforma.getStyleClass().add("rail-caption");
        Region espacioPie = new Region();
        espacioPie.setMinHeight(10);
        rail.getChildren().addAll(espacioPie, plataforma);

        return rail;
    }

    private Button chip(String nombre, Map<String, Region> vistas) {
        Button boton = new Button(MONOGRAMAS.getOrDefault(nombre, nombre.substring(0, 2).toUpperCase()));
        boton.getStyleClass().add("nav-chip");
        boton.setOnAction(e -> mostrar(vistas, nombre));

        Tooltip pista = new Tooltip(nombre);
        pista.setShowDelay(Duration.millis(250));
        boton.setTooltip(pista);

        chips.put(nombre, boton);
        return boton;
    }

    private HBox construirBarraEstado() {
        Label estado = new Label();
        estado.getStyleClass().add("status-text");
        estado.textProperty().bind(state.statusProperty());

        Label modo = new Label();
        modo.getStyleClass().add("status-text");
        modo.textProperty().bind(state.dryRunProperty().map(
                activo -> activo ? "Modo: simulacion" : "Modo: real"));

        Region separador = new Region();
        HBox.setHgrow(separador, Priority.ALWAYS);

        HBox barra = new HBox(estado, separador, modo);
        barra.getStyleClass().add("status-bar");
        barra.setAlignment(Pos.CENTER_LEFT);
        return barra;
    }

    private void mostrar(Map<String, Region> vistas, String nombre) {
        Region vista = vistas.get(nombre);
        if (vista == null) return;
        contenedor.getChildren().setAll(vista);

        // el chip activo se marca con la clase css, no con estilos inline
        chips.forEach((clave, boton) -> {
            boton.getStyleClass().remove("active");
            if (clave.equals(nombre)) boton.getStyleClass().add("active");
        });
    }

    public static void main(String[] args) {
        launch(args);
    }
}
