package com.cleanforge.core;

import com.cleanforge.core.config.ScanConfig;
import com.cleanforge.core.scoring.Categories;
import com.cleanforge.core.scoring.ScoringEngine;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScoringEngineTest {

    private final ScoringEngine motor = new ScoringEngine(ScanConfig.defaults());

    @Test
    void elScoreSiempreQuedaEntre0y100() {
        int viejoYEnorme = motor.score(Path.of("x.tmp"), Long.MAX_VALUE / 2,
                LocalDateTime.now().minusYears(20), Categories.TEMPORALES);
        int nuevoYVacio = motor.score(Path.of("y.txt"), 0,
                LocalDateTime.now(), Categories.ARCHIVOS_GRANDES);

        assertTrue(viejoYEnorme <= 100 && viejoYEnorme >= 0);
        assertTrue(nuevoYVacio <= 100 && nuevoYVacio >= 0);
    }

    @Test
    void loViejoPuntuaMasQueLoRecien() {
        long tamano = 50L * ScanConfig.MB;
        int viejo = motor.score(Path.of("a.tmp"), tamano,
                LocalDateTime.now().minusYears(3), Categories.TEMPORALES);
        int reciente = motor.score(Path.of("b.tmp"), tamano,
                LocalDateTime.now(), Categories.TEMPORALES);
        assertTrue(viejo > reciente, "un archivo sin usar hace anios tiene que priorizarse");
    }

    @Test
    void loGrandePuntuaMasQueLoChico() {
        LocalDateTime fecha = LocalDateTime.now().minusMonths(8);
        int grande = motor.score(Path.of("a.tmp"), 2000L * ScanConfig.MB, fecha, Categories.TEMPORALES);
        int chico = motor.score(Path.of("b.tmp"), 2L * ScanConfig.MB, fecha, Categories.TEMPORALES);
        assertTrue(grande > chico);
    }

    @Test
    void elCacheSuperaAlArchivoGrandeDelUsuario() {
        LocalDateTime fecha = LocalDateTime.now().minusMonths(8);
        long tamano = 100L * ScanConfig.MB;
        int cache = motor.score(Path.of("a.tmp"), tamano, fecha, Categories.TEMPORALES);
        int propio = motor.score(Path.of("b.mp4"), tamano, fecha, Categories.ARCHIVOS_GRANDES);
        assertTrue(cache > propio, "el cache es regenerable, tiene que ir primero");
    }

    @Test
    void detectaUnInstaladorCuyoProgramaYaEstaInstalado() {
        assertTrue(motor.esInstaladorYaInstalado(
                Path.of("C:/Users/x/Downloads/VLC-3.0.20-win64.exe"),
                List.of("VLC media player")));
    }

    @Test
    void noConfundeUnInstaladorDeAlgoNoInstalado() {
        assertFalse(motor.esInstaladorYaInstalado(
                Path.of("C:/Users/x/Downloads/Blender-4.1-windows.exe"),
                List.of("VLC media player", "Notepad++")));
    }

    @Test
    void unArchivoComunNoEsInstalador() {
        assertFalse(motor.esInstaladorYaInstalado(
                Path.of("C:/Users/x/Downloads/informe.pdf"),
                List.of("VLC media player")));
    }

    @Test
    void elBonusDeInstaladorSubeElScore() {
        Path instalador = Path.of("C:/Users/x/Downloads/VLC-3.0.20-win64.exe");
        LocalDateTime fecha = LocalDateTime.now().minusMonths(10);
        long tamano = 40L * ScanConfig.MB;

        int sinBonus = motor.score(instalador, tamano, fecha, Categories.ARCHIVOS_GRANDES);
        int conBonus = motor.scoreConInstalador(instalador, tamano, fecha,
                Categories.ARCHIVOS_GRANDES, List.of("VLC media player"));

        assertTrue(conBonus > sinBonus);
        assertTrue(conBonus <= 100);
    }

    @Test
    void sinFechaDeAccesoNoRompe() {
        int score = motor.score(Path.of("a.tmp"), 10L * ScanConfig.MB, null, Categories.TEMPORALES);
        assertTrue(score >= 0 && score <= 100);
    }

    @Test
    void listaDeProgramasVaciaNoDaFalsosPositivos() {
        assertFalse(motor.esInstaladorYaInstalado(Path.of("setup.exe"), List.of()));
        assertFalse(motor.esInstaladorYaInstalado(Path.of("setup.exe"), null));
    }

    @Test
    void elScoreDelRecordSeAcotaSolo() {
        var item = new com.cleanforge.core.model.DetectedItem(
                Path.of("a.txt"), 1, null, null, true, 500);
        assertEquals(100, item.suggestionScore());
    }
}
