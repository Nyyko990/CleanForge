package com.cleanforge.core.scanners;

import com.cleanforge.core.config.ScanConfig;
import com.cleanforge.core.model.DetectedItem;
import com.cleanforge.core.model.ScanResult;
import com.cleanforge.core.platform.InstalledProgram;
import com.cleanforge.core.platform.PlatformSupport;
import com.cleanforge.core.platform.Platforms;
import com.cleanforge.core.safety.ExclusionList;
import com.cleanforge.core.scoring.Categories;
import com.cleanforge.core.scoring.ScoringEngine;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

// Programas viejos o sin uso. Heuristica: sin actividad hace mas de N meses (configurable, default 6).
public final class OldProgramScanner implements Scanner {

    private final PlatformSupport platform;

    public OldProgramScanner() {
        this(Platforms.current());
    }

    public OldProgramScanner(PlatformSupport platform) {
        this.platform = platform;
    }

    @Override
    public String getCategory() {
        return Categories.PROGRAMAS_VIEJOS;
    }

    @Override
    public ScanResult scan(ScanConfig config) {
        ScoringEngine scoring = new ScoringEngine(config);
        List<DetectedItem> items = new ArrayList<>();

        for (InstalledProgram programa : platform.installedPrograms()) {
            if (!esViejo(programa, config.unusedMonths())) continue;

            Path ruta = programa.installLocation();
            if (ruta == null) continue;                 // sin carpeta no podemos ofrecer accion
            if (ExclusionList.isProtected(ruta)) continue;

            int score = scoring.score(ruta, programa.estimatedSizeBytes(),
                    programa.lastUsed(), getCategory());

            // desinstalar es responsabilidad del usuario, no lo marcamos seguro de borrar
            items.add(new DetectedItem(ruta, programa.estimatedSizeBytes(),
                    programa.lastUsed(), programa.lastUsed(), false, score));
        }
        return ScanResult.of(getCategory(), items);
    }

    // sin fecha de uso conocida no lo acusamos de viejo: preferimos falso negativo a falso positivo
    private boolean esViejo(InstalledProgram programa, int mesesUmbral) {
        if (!programa.lastUsedKnown()) return false;
        long meses = ChronoUnit.MONTHS.between(programa.lastUsed(), LocalDateTime.now());
        return meses >= mesesUmbral;
    }

    // nombres de programas instalados, los usa el scoring para detectar instaladores ya usados
    public List<String> nombresInstalados() {
        return platform.installedPrograms().stream().map(InstalledProgram::name).toList();
    }
}
