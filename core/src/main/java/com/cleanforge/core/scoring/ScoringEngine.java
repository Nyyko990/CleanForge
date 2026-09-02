package com.cleanforge.core.scoring;

import com.cleanforge.core.config.ScanConfig;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Set;

// Motor de scoring 0-100: combina antiguedad de acceso + tamano + categoria.
// Mas alto = mas prioridad para liberar. Lo comparten scanners y organizer.
public final class ScoringEngine {

    // pesos maximos de cada componente, suman 100
    private static final int PESO_ANTIGUEDAD = 40;
    private static final int PESO_TAMANO = 35;
    private static final int PESO_CATEGORIA = 25;

    // extensiones que son instaladores: una vez usados no sirven mas
    private static final Set<String> EXTENSIONES_INSTALADOR =
            Set.of(".exe", ".msi", ".dmg", ".pkg", ".deb", ".rpm");

    private final ScanConfig config;

    public ScoringEngine(ScanConfig config) {
        this.config = config;
    }

    public int score(Path ruta, long sizeBytes, LocalDateTime lastAccessed, String categoria) {
        int total = puntajeAntiguedad(lastAccessed)
                  + puntajeTamano(sizeBytes)
                  + puntajeCategoria(categoria);
        return Math.max(0, Math.min(100, total));
    }

    // Score con el bonus de instalador ya aplicado.
    // Un instalador en Descargas cuyo programa ya esta instalado es lo primero que hay que borrar.
    public int scoreConInstalador(Path ruta, long sizeBytes, LocalDateTime lastAccessed,
                                  String categoria, List<String> programasInstalados) {
        int base = score(ruta, sizeBytes, lastAccessed, categoria);
        if (esInstaladorYaInstalado(ruta, programasInstalados)) {
            base += 30;
        }
        return Math.max(0, Math.min(100, base));
    }

    // 0-40 segun cuanto hace que no se accede
    private int puntajeAntiguedad(LocalDateTime lastAccessed) {
        if (lastAccessed == null) return PESO_ANTIGUEDAD / 2; // sin dato, valor medio
        long meses = ChronoUnit.MONTHS.between(lastAccessed, LocalDateTime.now());
        if (meses <= 0) return 0;
        // llega al maximo al doble del umbral configurado de "sin uso"
        double techo = Math.max(1, config.unusedMonths() * 2.0);
        return (int) Math.round(Math.min(1.0, meses / techo) * PESO_ANTIGUEDAD);
    }

    // 0-35 en escala logaritmica: 1MB pesa poco, 1GB pesa casi todo
    private int puntajeTamano(long sizeBytes) {
        if (sizeBytes <= 0) return 0;
        double mb = sizeBytes / (double) ScanConfig.MB;
        if (mb < 1) return 0;
        // log10(1MB)=0 ... log10(1000MB)=3 -> normalizamos sobre 3
        double normalizado = Math.min(1.0, Math.log10(mb) / 3.0);
        return (int) Math.round(normalizado * PESO_TAMANO);
    }

    // 0-25 segun que tan descartable es la categoria por naturaleza
    private int puntajeCategoria(String categoria) {
        if (categoria == null) return 0;
        return switch (categoria) {
            case Categories.TEMPORALES -> PESO_CATEGORIA;             // cache es 100% regenerable
            case Categories.DUPLICADOS -> 20;                          // hay otra copia igual
            case Categories.PROGRAMAS_VIEJOS -> 15;                    // recuperable reinstalando
            case Categories.ARCHIVOS_GRANDES -> 8;                     // puede ser algo que el usuario quiere
            default -> 0;
        };
    }

    // true si la ruta es un instalador y su programa aparece en la lista de instalados
    public boolean esInstaladorYaInstalado(Path ruta, List<String> programasInstalados) {
        if (ruta == null || programasInstalados == null || programasInstalados.isEmpty()) return false;
        Path nombreArchivo = ruta.getFileName();
        if (nombreArchivo == null) return false;

        String nombre = nombreArchivo.toString().toLowerCase(Locale.ROOT);
        boolean esInstalador = EXTENSIONES_INSTALADOR.stream().anyMatch(nombre::endsWith);
        if (!esInstalador) return false;

        String base = limpiarNombreInstalador(nombre);
        if (base.length() < 3) return false;

        return programasInstalados.stream()
                .filter(p -> p != null && !p.isBlank())
                .anyMatch(p -> {
                    String programa = p.toLowerCase(Locale.ROOT);
                    return programa.contains(base) || base.contains(primeraPalabra(programa));
                });
    }

    // saca extension, numeros de version y separadores: "VLC-3.0.20-win64.exe" -> "vlc"
    private String limpiarNombreInstalador(String nombreArchivo) {
        String s = nombreArchivo;
        int punto = s.lastIndexOf('.');
        if (punto > 0) s = s.substring(0, punto);
        s = s.replaceAll("[-_.]?v?\\d+([.\\-_]\\d+)*", " ");
        s = s.replaceAll("(?i)(setup|installer|install|x64|x86|win64|win32|amd64|latest|full)", " ");
        s = s.replaceAll("[^a-z0-9]+", " ").trim();
        return primeraPalabra(s);
    }

    private String primeraPalabra(String texto) {
        String t = texto.trim();
        int espacio = t.indexOf(' ');
        return espacio > 0 ? t.substring(0, espacio) : t;
    }
}
