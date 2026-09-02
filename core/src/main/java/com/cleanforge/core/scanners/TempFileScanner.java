package com.cleanforge.core.scanners;

import com.cleanforge.core.config.ScanConfig;
import com.cleanforge.core.model.DetectedItem;
import com.cleanforge.core.model.ScanResult;
import com.cleanforge.core.platform.PlatformSupport;
import com.cleanforge.core.platform.Platforms;
import com.cleanforge.core.safety.ExclusionList;
import com.cleanforge.core.scoring.Categories;
import com.cleanforge.core.scoring.ScoringEngine;

import java.util.ArrayList;
import java.util.List;

// Temporales y cache. Las rutas concretas las provee la capa platform, aca no hay branching por SO.
public final class TempFileScanner implements Scanner {

    private static final int PROFUNDIDAD_MAXIMA = 6;

    private final PlatformSupport platform;

    public TempFileScanner() {
        this(Platforms.current());
    }

    public TempFileScanner(PlatformSupport platform) {
        this.platform = platform;
    }

    @Override
    public String getCategory() {
        return Categories.TEMPORALES;
    }

    @Override
    public ScanResult scan(ScanConfig config) {
        ScoringEngine scoring = new ScoringEngine(config);
        List<DetectedItem> items = new ArrayList<>();

        for (var carpetaTemp : platform.tempDirectories()) {
            if (ExclusionList.isProtected(carpetaTemp)) continue;

            for (var archivo : FileWalker.walk(carpetaTemp, PROFUNDIDAD_MAXIMA, f -> f.size() > 0)) {
                if (ExclusionList.isProtected(archivo.path())) continue;

                int score = scoring.score(archivo.path(), archivo.size(),
                        archivo.lastAccessed(), getCategory());

                // el cache es regenerable, por eso lo marcamos seguro de borrar
                items.add(new DetectedItem(archivo.path(), archivo.size(),
                        archivo.lastAccessed(), archivo.lastModified(), true, score));
            }
        }
        return ScanResult.of(getCategory(), items);
    }
}
