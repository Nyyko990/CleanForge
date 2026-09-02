package com.cleanforge.core;

import com.cleanforge.core.config.ScanConfig;
import com.cleanforge.core.model.DetectedItem;
import com.cleanforge.core.model.OrganizationSuggestion;
import com.cleanforge.core.model.ScanResult;
import com.cleanforge.core.organizer.DefaultOrganizationAdvisor;
import com.cleanforge.core.organizer.OrganizationMode;
import com.cleanforge.core.scanners.DuplicateScanner;
import com.cleanforge.core.scanners.LargeFileScanner;
import com.cleanforge.core.scanners.OldProgramScanner;
import com.cleanforge.core.scanners.Scanner;
import com.cleanforge.core.scanners.TempFileScanner;
import com.cleanforge.core.scoring.ScoringEngine;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

// Fachada que la UI usa para correr todo. No sabe nada de JavaFX.
public final class CleanForgeEngine {

    private final ScanConfig config;
    private final List<Scanner> scanners;

    public CleanForgeEngine(ScanConfig config) {
        this.config = config;
        this.scanners = List.of(
                new TempFileScanner(),
                new DuplicateScanner(),
                new LargeFileScanner(),
                new OldProgramScanner());
    }

    public ScanConfig config() {
        return config;
    }

    // Corre todos los scanners. El callback reporta progreso (categoria, porcentaje 0-100).
    public List<ScanResult> scanAll(BiConsumer<String, Integer> progreso) {
        List<ScanResult> resultados = new ArrayList<>();
        int total = scanners.size();

        for (int i = 0; i < total; i++) {
            Scanner scanner = scanners.get(i);
            if (progreso != null) progreso.accept(scanner.getCategory(), (i * 100) / total);
            try {
                resultados.add(scanner.scan(config));
            } catch (RuntimeException e) {
                // un scanner que falla no puede tumbar el escaneo entero
                resultados.add(ScanResult.empty(scanner.getCategory()));
            }
        }
        if (progreso != null) progreso.accept("Listo", 100);
        return aplicarBonusInstaladores(resultados);
    }

    // segunda pasada: sube el score de instaladores cuyo programa ya esta instalado
    private List<ScanResult> aplicarBonusInstaladores(List<ScanResult> resultados) {
        List<String> instalados;
        try {
            instalados = new OldProgramScanner().nombresInstalados();
        } catch (RuntimeException e) {
            return resultados;
        }
        if (instalados.isEmpty()) return resultados;

        ScoringEngine scoring = new ScoringEngine(config);
        List<ScanResult> ajustados = new ArrayList<>();
        for (ScanResult resultado : resultados) {
            List<DetectedItem> items = resultado.items().stream()
                    .map(item -> scoring.esInstaladorYaInstalado(item.path(), instalados)
                            ? item.withScore(Math.min(100, item.suggestionScore() + 30))
                            : item)
                    .toList();
            ajustados.add(new ScanResult(resultado.category(), items, resultado.totalSpaceBytes()));
        }
        return ajustados;
    }

    // Plan de reorganizacion para todas las carpetas configuradas
    public List<OrganizationSuggestion> buildOrganizationPlan(OrganizationMode mode) {
        DefaultOrganizationAdvisor advisor = new DefaultOrganizationAdvisor(config, mode);
        List<OrganizationSuggestion> plan = new ArrayList<>();
        for (Path raiz : config.organizeRoots()) {
            try {
                plan.addAll(advisor.analyze(raiz));
            } catch (RuntimeException e) {
                // carpeta inaccesible, seguimos con la siguiente
            }
        }
        return plan;
    }
}
