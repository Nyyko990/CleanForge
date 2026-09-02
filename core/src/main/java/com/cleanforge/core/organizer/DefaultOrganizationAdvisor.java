package com.cleanforge.core.organizer;

import com.cleanforge.core.config.ScanConfig;
import com.cleanforge.core.model.OrganizationSuggestion;
import com.cleanforge.core.safety.ExclusionList;
import com.cleanforge.core.scanners.FileWalker;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Analiza SOLO la raiz de la carpeta: si el usuario ya organizo subcarpetas, no las tocamos.
// En modo automatico el orden de prioridad es proyecto > antiguedad > tipo.
public final class DefaultOrganizationAdvisor implements OrganizationAdvisor {

    public static final String CARPETA_ARCHIVO = "Archivo";

    private final ScanConfig config;
    private final OrganizationMode mode;

    public DefaultOrganizationAdvisor(ScanConfig config) {
        this(config, OrganizationMode.AUTOMATICO);
    }

    public DefaultOrganizationAdvisor(ScanConfig config, OrganizationMode mode) {
        this.config = config;
        this.mode = mode;
    }

    @Override
    public List<OrganizationSuggestion> analyze(Path rootFolder) {
        List<OrganizationSuggestion> sugerencias = new ArrayList<>();
        if (rootFolder == null || ExclusionList.isProtected(rootFolder)) return sugerencias;

        // solo el primer nivel, sin descender a lo que el usuario ya acomodo
        List<Path> archivos = FileWalker.listTopLevel(rootFolder).stream()
                .map(FileWalker.FoundFile::path)
                .filter(p -> !ExclusionList.isProtected(p))
                .toList();
        if (archivos.isEmpty()) return sugerencias;

        Set<Path> yaSugeridos = new HashSet<>();

        if (mode == OrganizationMode.POR_PROYECTO || mode == OrganizationMode.AUTOMATICO) {
            agregarPorProyecto(rootFolder, archivos, yaSugeridos, sugerencias);
        }
        if (mode == OrganizationMode.POR_ANTIGUEDAD || mode == OrganizationMode.AUTOMATICO) {
            agregarPorAntiguedad(rootFolder, archivos, yaSugeridos, sugerencias);
        }
        if (mode == OrganizationMode.POR_TIPO || mode == OrganizationMode.AUTOMATICO) {
            agregarPorTipo(rootFolder, archivos, yaSugeridos, sugerencias);
        }
        return sugerencias;
    }

    // agrupa versiones y material relacionado del mismo trabajo
    private void agregarPorProyecto(Path raiz, List<Path> archivos,
                                    Set<Path> yaSugeridos, List<OrganizationSuggestion> salida) {
        Map<String, List<Path>> grupos = ProjectGrouper.group(
                archivos.stream().filter(p -> !yaSugeridos.contains(p)).toList());

        for (var entrada : grupos.entrySet()) {
            String nombreGrupo = entrada.getKey();
            Path destino = raiz.resolve(nombreGrupo);
            for (Path archivo : entrada.getValue()) {
                Path nombre = archivo.getFileName();
                if (nombre == null) continue;
                salida.add(new OrganizationSuggestion(
                        archivo, destino.resolve(nombre), "proyecto detectado", nombreGrupo));
                yaSugeridos.add(archivo);
            }
        }
    }

    // lo que no se toca hace mucho va a Archivo/AAAA
    private void agregarPorAntiguedad(Path raiz, List<Path> archivos,
                                      Set<Path> yaSugeridos, List<OrganizationSuggestion> salida) {
        for (var encontrado : FileWalker.listTopLevel(raiz)) {
            Path archivo = encontrado.path();
            if (yaSugeridos.contains(archivo) || ExclusionList.isProtected(archivo)) continue;

            LocalDateTime modificado = encontrado.lastModified();
            if (modificado == null) continue;
            if (ChronoUnit.MONTHS.between(modificado, LocalDateTime.now()) < config.unusedMonths()) continue;

            Path nombre = archivo.getFileName();
            if (nombre == null) continue;
            Path destino = raiz.resolve(CARPETA_ARCHIVO).resolve(String.valueOf(modificado.getYear()));
            salida.add(new OrganizationSuggestion(
                    archivo, destino.resolve(nombre), "antiguedad", null));
            yaSugeridos.add(archivo);
        }
    }

    // el resto se acomoda por extension
    private void agregarPorTipo(Path raiz, List<Path> archivos,
                                Set<Path> yaSugeridos, List<OrganizationSuggestion> salida) {
        for (Path archivo : archivos) {
            if (yaSugeridos.contains(archivo)) continue;

            String categoria = FileTypeClassifier.classify(archivo);
            if (categoria.equals(FileTypeClassifier.OTROS)) continue; // sin categoria clara no molestamos

            Path nombre = archivo.getFileName();
            if (nombre == null) continue;
            salida.add(new OrganizationSuggestion(
                    archivo, raiz.resolve(categoria).resolve(nombre), "tipo de archivo", null));
            yaSugeridos.add(archivo);
        }
    }
}
