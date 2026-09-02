package com.cleanforge.core.organizer;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Agrupa archivos con nombres base parecidos en la misma carpeta.
// Ej: Informe_Final_v1.docx, Informe_Final_v2.docx, Informe_Final_diagrama.png -> un grupo.
public final class ProjectGrouper {

    // similitud minima para considerar que dos archivos son del mismo proyecto
    private static final double UMBRAL_SIMILITUD = 0.72;
    private static final int GRUPO_MINIMO = 2;
    private static final int LARGO_MINIMO_NOMBRE = 4;
    // cuantos caracteres iniciales tienen que compartir dos archivos para mirarlos como proyecto
    private static final int PREFIJO_MINIMO = 4;

    private ProjectGrouper() {}

    // devuelve nombreDeGrupo -> archivos del grupo
    public static Map<String, List<Path>> group(List<Path> archivos) {
        Map<String, List<Path>> grupos = new LinkedHashMap<>();
        List<Path> pendientes = new ArrayList<>(archivos);

        while (!pendientes.isEmpty()) {
            Path semilla = pendientes.remove(0);
            String baseSemilla = normalizar(FileTypeClassifier.baseName(semilla));
            if (baseSemilla.length() < LARGO_MINIMO_NOMBRE) continue;

            List<Path> grupo = new ArrayList<>();
            grupo.add(semilla);

            pendientes.removeIf(candidato -> {
                String baseCandidato = normalizar(FileTypeClassifier.baseName(candidato));
                if (baseCandidato.length() < LARGO_MINIMO_NOMBRE) return false;
                if (similitud(baseSemilla, baseCandidato) >= UMBRAL_SIMILITUD) {
                    grupo.add(candidato);
                    return true;
                }
                return false;
            });

            if (grupo.size() >= GRUPO_MINIMO) {
                grupos.put(nombreDeGrupo(grupo), grupo);
            }
        }
        return grupos;
    }

    // saca numeros de version y separadores para comparar el nombre "real".
    // No sacamos palabras tipo "final" o "copia": recortan un nombre y no el otro,
    // y esa asimetria rompe la comparacion entre archivos del mismo proyecto.
    static String normalizar(String nombre) {
        String s = nombre.toLowerCase(Locale.ROOT);
        s = s.replaceAll("[-_.]?v?\\d+([.\\-_]\\d+)*$", "");   // sufijos de version al final
        s = s.replaceAll("[^a-z0-9]+", " ").trim();
        return s;
    }

    // similitud 0..1 combinando prefijo comun y distancia de edicion
    public static double similitud(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        if (a.equals(b)) return 1;

        int distancia = levenshtein(a, b);
        double porEdicion = 1.0 - (distancia / (double) Math.max(a.length(), b.length()));

        // sin un prefijo real no hay proyecto en comun, solo parecido casual
        int prefijo = prefijoComun(a, b);
        if (prefijo < PREFIJO_MINIMO) return porEdicion * 0.4;

        // medimos el prefijo contra el nombre mas corto: "informe" y "informe diagrama"
        // son del mismo trabajo aunque uno sea mucho mas largo
        double porPrefijo = prefijo / (double) Math.min(a.length(), b.length());

        // el prefijo pesa mas: los archivos de un proyecto suelen empezar igual
        return (porPrefijo * 0.6) + (porEdicion * 0.4);
    }

    static int prefijoComun(String a, String b) {
        int n = Math.min(a.length(), b.length());
        int i = 0;
        while (i < n && a.charAt(i) == b.charAt(i)) i++;
        return i;
    }

    static int levenshtein(String a, String b) {
        int[] anterior = new int[b.length() + 1];
        int[] actual = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) anterior[j] = j;

        for (int i = 1; i <= a.length(); i++) {
            actual[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int costo = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                actual[j] = Math.min(Math.min(actual[j - 1] + 1, anterior[j] + 1), anterior[j - 1] + costo);
            }
            int[] tmp = anterior; anterior = actual; actual = tmp;
        }
        return anterior[b.length()];
    }

    // el nombre del grupo sale del prefijo comun a todos sus archivos
    private static String nombreDeGrupo(List<Path> grupo) {
        String comun = FileTypeClassifier.baseName(grupo.get(0));
        for (Path p : grupo) {
            String base = FileTypeClassifier.baseName(p);
            comun = comun.substring(0, prefijoComun(comun, base));
            if (comun.isEmpty()) break;
        }
        String limpio = comun.replaceAll("[-_.\\s]+$", "").trim();
        return limpio.isEmpty() ? FileTypeClassifier.baseName(grupo.get(0)) : limpio;
    }
}
