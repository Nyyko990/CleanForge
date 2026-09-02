package com.cleanforge.ui.theme;

import com.cleanforge.core.scoring.Categories;

import javafx.scene.paint.Color;

// Tokens del sistema de diseno. Unica fuente de verdad de los colores.
// El CSS los repite como looked-up colors (-cf-*); si cambias uno aca, cambialo alla.
// Existen en Java porque las barras y los graficos se pintan por codigo, no por hoja de estilos.
public final class Tokens {

    private Tokens() {}

    // ---- superficies y texto ----
    public static final String BG_CANVAS        = "#14120F";
    public static final String BG_SURFACE       = "#1F1B17";
    public static final String BG_SURFACE_RAISED = "#2A241E";
    public static final String BORDER_DEFAULT   = "#3A322A";
    public static final String TEXT_PRIMARY     = "#F2EAE0";
    public static final String TEXT_SECONDARY   = "#A89484";

    // ---- marca ----
    public static final String ACCENT_EMBER        = "#E8622B";
    public static final String ACCENT_EMBER_BRIGHT = "#F5813F";
    public static final String ACCENT_RUST         = "#B5432A";

    // ---- semantico ----
    // danger es SOLO para acciones destructivas (confirmar borrado). No reutilizar.
    public static final String SEMANTIC_DANGER = "#D64545";

    // ---- escala de calor: severidad / urgencia / impacto ----
    public static final String HEAT_LOW  = "#E8B923";
    public static final String HEAT_MID  = "#E8622B"; // mismo tono que el ember de marca, a proposito
    public static final String HEAT_HIGH = "#D6392E";

    // ---- colores de categoria ----
    // Las categorias NO son una gradiente de severidad: son grupos distintos.
    // Por eso llevan matices separados (naranja / turquesa / violeta / rosa) y no la
    // escala de calor, que en el grafico de distribucion se leeria como "esto es peor".
    public static final String CAT_TEMPORALES = "#E8622B";
    public static final String CAT_DUPLICADOS = "#4E9DA6";
    public static final String CAT_PROGRAMAS  = "#8E7CC3";
    public static final String CAT_GRANDES    = "#C77DAF";

    // color de categoria por nombre, con un gris de reserva si aparece una nueva
    public static String colorCategoria(String categoria) {
        if (categoria == null) return BORDER_DEFAULT;
        return switch (categoria) {
            case Categories.TEMPORALES -> CAT_TEMPORALES;
            case Categories.DUPLICADOS -> CAT_DUPLICADOS;
            case Categories.PROGRAMAS_VIEJOS -> CAT_PROGRAMAS;
            case Categories.ARCHIVOS_GRANDES -> CAT_GRANDES;
            default -> BORDER_DEFAULT;
        };
    }

    public static Color color(String hex) {
        return Color.web(hex);
    }
}
