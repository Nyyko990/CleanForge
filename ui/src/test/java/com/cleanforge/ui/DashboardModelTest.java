package com.cleanforge.ui;

import com.cleanforge.core.model.DetectedItem;
import com.cleanforge.core.model.ScanResult;
import com.cleanforge.core.scoring.Categories;
import com.cleanforge.ui.theme.HeatScale;
import com.cleanforge.ui.viewmodel.DashboardModel;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Tests de la capa observable. No hace falta arrancar el toolkit de JavaFX:
// las properties y las ObservableList funcionan sin ventana.
class DashboardModelTest {

    private static final long MB = 1024L * 1024L;

    private DetectedItem item(String nombre, long bytes, int score) {
        return new DetectedItem(Path.of("C:/tmp", nombre), bytes,
                LocalDateTime.now().minusMonths(8), LocalDateTime.now().minusMonths(8), true, score);
    }

    private ObservableList<ScanResult> lista() {
        return FXCollections.observableArrayList();
    }

    // ---- reactividad ----

    @Test
    void lasMetricasSeRecalculanCuandoLlegaUnEscaneo() {
        ObservableList<ScanResult> origen = lista();
        DashboardModel modelo = new DashboardModel(origen);

        assertEquals(0, modelo.espacioDetectadoProperty().get());
        assertTrue(modelo.sinDatos());

        modelo.registrarEscaneo(List.of(
                ScanResult.of(Categories.TEMPORALES, List.of(item("a.tmp", 200 * MB, 80))),
                ScanResult.of(Categories.DUPLICADOS, List.of(item("b.iso", 800 * MB, 50)))));

        assertEquals(1000 * MB, modelo.espacioDetectadoProperty().get());
        assertEquals(2, modelo.archivosDetectadosProperty().get());
        assertFalse(modelo.sinDatos());
    }

    @Test
    void borrarArchivosLosSacaDeLoDetectadoYSumaALiberado() {
        ObservableList<ScanResult> origen = lista();
        DashboardModel modelo = new DashboardModel(origen);
        modelo.registrarEscaneo(List.of(ScanResult.of(Categories.TEMPORALES,
                List.of(item("a.tmp", 100 * MB, 80), item("b.tmp", 50 * MB, 70)))));

        assertEquals(150 * MB, modelo.espacioDetectadoProperty().get());

        modelo.registrarBorrado(List.of(Path.of("C:/tmp", "a.tmp")), 100 * MB);

        // lo borrado deja de estar detectado y pasa a la cuenta de liberado
        assertEquals(50 * MB, modelo.espacioDetectadoProperty().get());
        assertEquals(100 * MB, modelo.espacioLiberadoProperty().get());
        assertEquals(1, modelo.archivosDetectadosProperty().get());
        assertEquals(1, modelo.archivosLiberadosProperty().get());
    }

    @Test
    void organizarArchivosLosSacaDeLoDetectadoSinTocarLiberado() {
        ObservableList<ScanResult> origen = lista();
        DashboardModel modelo = new DashboardModel(origen);
        modelo.registrarEscaneo(List.of(ScanResult.of(Categories.ARCHIVOS_GRANDES,
                List.of(item("video.mp4", 900 * MB, 45)))));

        modelo.registrarMovimiento(List.of(Path.of("C:/tmp", "video.mp4")));

        assertEquals(0, modelo.archivosDetectadosProperty().get());
        assertEquals(1, modelo.archivosOrganizadosProperty().get());
        // mover no libera espacio: el archivo sigue existiendo, solo cambio de lugar
        assertEquals(0, modelo.espacioLiberadoProperty().get());
    }

    @Test
    void lasColeccionesDerivadasSeRellenanSolas() {
        ObservableList<ScanResult> origen = lista();
        DashboardModel modelo = new DashboardModel(origen);
        modelo.registrarEscaneo(List.of(
                ScanResult.of(Categories.TEMPORALES, List.of(item("a.tmp", 300 * MB, 90))),
                ScanResult.of(Categories.DUPLICADOS, List.of(item("b.iso", 700 * MB, 30)))));

        assertEquals(2, modelo.distribucion().size());
        assertEquals(2, modelo.impacto().size());
        assertEquals(2, modelo.sugerencias().size());

        // la distribucion va de mayor a menor y las fracciones suman 1
        assertEquals(Categories.DUPLICADOS, modelo.distribucion().get(0).categoria());
        double suma = modelo.distribucion().stream().mapToDouble(s -> s.fraccion()).sum();
        assertEquals(1.0, suma, 0.0001);

        // el ranking de impacto se normaliza contra el mayor
        assertEquals(1.0, modelo.impacto().get(0).fraccion(), 0.0001);
    }

    @Test
    void contarDuplicadosYAltaPrioridad() {
        ObservableList<ScanResult> origen = lista();
        DashboardModel modelo = new DashboardModel(origen);
        modelo.registrarEscaneo(List.of(
                ScanResult.of(Categories.DUPLICADOS,
                        List.of(item("d1", 10 * MB, 75), item("d2", 10 * MB, 20)))));

        assertEquals(2, modelo.duplicadosArchivosProperty().get());
        assertEquals(20 * MB, modelo.duplicadosBytesProperty().get());
        assertEquals(2, modelo.sugerenciasPendientesProperty().get());
        assertEquals(1, modelo.altaPrioridadProperty().get()); // solo el de score 75
    }

    @Test
    void unEscaneoNuevoReemplazaAlAnteriorYSellaLaHora() {
        ObservableList<ScanResult> origen = lista();
        DashboardModel modelo = new DashboardModel(origen);

        modelo.registrarEscaneo(List.of(ScanResult.of(Categories.TEMPORALES,
                List.of(item("viejo.tmp", 500 * MB, 60)))));
        modelo.registrarEscaneo(List.of(ScanResult.of(Categories.TEMPORALES,
                List.of(item("nuevo.tmp", 10 * MB, 60)))));

        assertEquals(10 * MB, modelo.espacioDetectadoProperty().get());
        assertEquals(1, modelo.archivosDetectadosProperty().get());
        assertTrue(modelo.ultimoEscaneoProperty().get() != null);
    }

    // ---- escala de calor ----

    @Test
    void laPrioridadUsaLosMismosCortesQueElScore() {
        assertEquals(HeatScale.ALTA, HeatScale.porScore(70));
        assertEquals(HeatScale.ALTA, HeatScale.porScore(100));
        assertEquals(HeatScale.MEDIA, HeatScale.porScore(40));
        assertEquals(HeatScale.MEDIA, HeatScale.porScore(69));
        assertEquals(HeatScale.BAJA, HeatScale.porScore(39));
        assertEquals(HeatScale.BAJA, HeatScale.porScore(0));
    }

    @Test
    void laSeveridadPorTamanoSubeConLosBytes() {
        assertEquals(HeatScale.BAJA, HeatScale.porTamano(5 * MB));
        assertEquals(HeatScale.MEDIA, HeatScale.porTamano(100 * MB));
        assertEquals(HeatScale.MEDIA, HeatScale.porTamano(900 * MB));
        assertEquals(HeatScale.ALTA, HeatScale.porTamano(1024 * MB));
        assertEquals(HeatScale.ALTA, HeatScale.porTamano(5L * 1024 * MB));
    }

    @Test
    void cadaNivelDeCalorTieneSuColorYClase() {
        assertEquals("#E8B923", HeatScale.BAJA.hex());
        assertEquals("#E8622B", HeatScale.MEDIA.hex());
        assertEquals("#D6392E", HeatScale.ALTA.hex());
        assertEquals("heat-low", HeatScale.BAJA.claseCss());
        assertEquals("heat-mid", HeatScale.MEDIA.claseCss());
        assertEquals("heat-high", HeatScale.ALTA.claseCss());
    }
}
