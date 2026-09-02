package com.cleanforge.core.scanners;

import com.cleanforge.core.config.ScanConfig;
import com.cleanforge.core.model.DetectedItem;
import com.cleanforge.core.model.ScanResult;
import com.cleanforge.core.safety.ExclusionList;
import com.cleanforge.core.scoring.Categories;
import com.cleanforge.core.scoring.ScoringEngine;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

// Archivos grandes olvidados: cruza tamano con antiguedad de acceso.
// Grande y recien usado no es olvidado, por eso el score baja con el uso reciente.
public final class LargeFileScanner implements Scanner {

    private static final int PROFUNDIDAD_MAXIMA = 12;

    @Override
    public String getCategory() {
        return Categories.ARCHIVOS_GRANDES;
    }

    @Override
    public ScanResult scan(ScanConfig config) {
        ScoringEngine scoring = new ScoringEngine(config);
        List<DetectedItem> items = new ArrayList<>();
        long umbral = config.largeFileThreshold();

        for (Path raiz : raicesBusqueda(config)) {
            if (ExclusionList.isProtected(raiz)) continue;

            for (var archivo : FileWalker.walk(raiz, PROFUNDIDAD_MAXIMA, f -> f.size() >= umbral)) {
                if (ExclusionList.isProtected(archivo.path())) continue;

                int score = scoring.score(archivo.path(), archivo.size(),
                        archivo.lastAccessed(), getCategory());

                // nunca marcamos un archivo del usuario como seguro de borrar automaticamente:
                // puede ser un video o un backup que quiere conservar
                items.add(new DetectedItem(archivo.path(), archivo.size(),
                        archivo.lastAccessed(), archivo.lastModified(), false, score));
            }
        }
        return ScanResult.of(getCategory(), items);
    }

    // buscamos en las carpetas del usuario, no en todo el disco
    private List<Path> raicesBusqueda(ScanConfig config) {
        List<Path> raices = new ArrayList<>(config.organizeRoots());
        Path home = Path.of(System.getProperty("user.home"));
        for (String extra : List.of("Videos", "Music", "Pictures")) {
            raices.add(home.resolve(extra));
        }
        return raices;
    }
}
