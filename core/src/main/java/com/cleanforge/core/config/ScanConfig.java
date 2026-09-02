package com.cleanforge.core.config;

import java.nio.file.Path;
import java.util.List;

// Parametros de un escaneo. Los defaults son los del spec V1.
public record ScanConfig(
        int unusedMonths,          // un programa/archivo es "viejo" si no se usa hace mas de esto
        long largeFileThreshold,   // umbral de "archivo grande" en bytes
        boolean dryRun,            // por defecto true: no se toca nada hasta confirmacion explicita
        List<Path> organizeRoots   // carpetas desordenadas que analiza el organizador
) {
    public static final long MB = 1024L * 1024L;

    public ScanConfig {
        organizeRoots = List.copyOf(organizeRoots);
    }

    // configuracion por defecto: 6 meses, 100MB, dry-run activo
    public static ScanConfig defaults() {
        Path home = Path.of(System.getProperty("user.home"));
        return new ScanConfig(
                6,
                100 * MB,
                true,
                List.of(home.resolve("Desktop"), home.resolve("Downloads"), home.resolve("Documents"))
        );
    }

    public ScanConfig withDryRun(boolean valor) {
        return new ScanConfig(unusedMonths, largeFileThreshold, valor, organizeRoots);
    }

    public ScanConfig withUnusedMonths(int meses) {
        return new ScanConfig(meses, largeFileThreshold, dryRun, organizeRoots);
    }

    public ScanConfig withLargeFileThreshold(long bytes) {
        return new ScanConfig(unusedMonths, bytes, dryRun, organizeRoots);
    }
}
