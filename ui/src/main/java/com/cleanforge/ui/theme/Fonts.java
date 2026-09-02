package com.cleanforge.ui.theme;

import javafx.scene.text.Font;

import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;

// Carga las tipografias empaquetadas dentro del jar.
// No dependemos de que Inter o JetBrains Mono esten instaladas en la maquina del usuario:
// un instalador no puede asumir fuentes del sistema. Si algun .ttf faltara, el CSS
// cae solo a la lista de reserva (Segoe UI / Consolas) y la app igual arranca.
public final class Fonts {

    private Fonts() {}

    public static final String INTER = "Inter";
    public static final String MONO = "JetBrains Mono";

    private static final String[] ARCHIVOS = {
            "/fonts/Inter-Regular.ttf",
            "/fonts/Inter-Medium.ttf",
            "/fonts/Inter-SemiBold.ttf",
            "/fonts/Inter-Bold.ttf",
            "/fonts/JetBrainsMono-Regular.ttf",
            "/fonts/JetBrainsMono-Medium.ttf",
            "/fonts/JetBrainsMono-Bold.ttf"
    };

    private static boolean cargadas = false;
    private static final Map<String, String> RESULTADO = new LinkedHashMap<>();

    // Hay que llamarla ANTES de construir la Scene: si el CSS se resuelve primero,
    // las familias todavia no existen y JavaFX cae a la fuente por defecto.
    public static synchronized void cargar() {
        if (cargadas) return;
        cargadas = true;

        for (String ruta : ARCHIVOS) {
            try (InputStream entrada = Fonts.class.getResourceAsStream(ruta)) {
                if (entrada == null) {
                    RESULTADO.put(ruta, "no encontrada en el jar");
                    continue;
                }
                Font fuente = Font.loadFont(entrada, 12);
                RESULTADO.put(ruta, fuente == null ? "JavaFX la rechazo" : fuente.getFamily());
            } catch (Exception e) {
                // una fuente que no carga no puede impedir que la app abra
                RESULTADO.put(ruta, "error: " + e.getClass().getSimpleName());
            }
        }
    }

    // que familia quedo registrada por cada archivo, para diagnosticar en consola
    public static Map<String, String> diagnostico() {
        return Map.copyOf(RESULTADO);
    }

    // true si la familia pedida quedo disponible de verdad
    public static boolean disponible(String familia) {
        return Font.getFamilies().contains(familia);
    }
}
