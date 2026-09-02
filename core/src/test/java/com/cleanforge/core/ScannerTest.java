package com.cleanforge.core;

import com.cleanforge.core.config.ScanConfig;
import com.cleanforge.core.model.DetectedItem;
import com.cleanforge.core.model.ScanResult;
import com.cleanforge.core.platform.InstalledProgram;
import com.cleanforge.core.platform.PlatformSupport;
import com.cleanforge.core.safety.ActionSummary;
import com.cleanforge.core.safety.DeletionResult;
import com.cleanforge.core.safety.TrashService;
import com.cleanforge.core.scanners.DuplicateScanner;
import com.cleanforge.core.scanners.LargeFileScanner;
import com.cleanforge.core.scanners.OldProgramScanner;
import com.cleanforge.core.scanners.TempFileScanner;
import com.cleanforge.core.scoring.Categories;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScannerTest {

    // platform falso para no depender del SO real en los tests
    private record FakePlatform(List<Path> temps, List<InstalledProgram> programas)
            implements PlatformSupport {
        @Override public String name() { return "Fake"; }
        @Override public List<Path> tempDirectories() { return temps; }
        @Override public List<InstalledProgram> installedPrograms() { return programas; }
    }

    private ScanConfig configPara(Path raiz) {
        return new ScanConfig(6, 1024, true, List.of(raiz));
    }

    // ---- duplicados ----

    @Test
    void detectaDuplicadosPorContenidoYNoPorNombre(@TempDir Path raiz) throws IOException {
        String contenido = "el mismo contenido exacto ".repeat(100);
        Files.writeString(raiz.resolve("original.txt"), contenido);
        Files.writeString(raiz.resolve("copia-con-otro-nombre.txt"), contenido);
        Files.writeString(raiz.resolve("distinto.txt"), "otra cosa ".repeat(100));

        ScanResult resultado = new DuplicateScanner().scan(configPara(raiz));

        // de dos archivos iguales se ofrece uno solo: el otro se conserva
        assertEquals(1, resultado.items().size());
        assertEquals(Categories.DUPLICADOS, resultado.category());
    }

    @Test
    void noMarcaDuplicadoAArchivosDelMismoTamanoPeroDistintoContenido(@TempDir Path raiz) throws IOException {
        Files.writeString(raiz.resolve("a.txt"), "AAAA".repeat(500));
        Files.writeString(raiz.resolve("b.txt"), "BBBB".repeat(500));

        ScanResult resultado = new DuplicateScanner().scan(configPara(raiz));
        assertTrue(resultado.items().isEmpty(), "mismo tamano no alcanza, tiene que coincidir el hash");
    }

    @Test
    void sinDuplicadosDevuelveVacio(@TempDir Path raiz) throws IOException {
        Files.writeString(raiz.resolve("unico.txt"), "contenido unico ".repeat(100));
        assertTrue(new DuplicateScanner().scan(configPara(raiz)).items().isEmpty());
    }

    // ---- archivos grandes ----

    @Test
    void encuentraArchivosSobreElUmbral(@TempDir Path raiz) throws IOException {
        Files.write(raiz.resolve("grande.bin"), new byte[5000]);
        Files.write(raiz.resolve("chico.bin"), new byte[100]);

        ScanConfig config = new ScanConfig(6, 1000, true, List.of(raiz));
        ScanResult resultado = new LargeFileScanner().scan(config);

        assertTrue(resultado.items().stream()
                .anyMatch(i -> i.path().getFileName().toString().equals("grande.bin")));
        assertFalse(resultado.items().stream()
                .anyMatch(i -> i.path().getFileName().toString().equals("chico.bin")));
    }

    @Test
    void losArchivosGrandesNoSeMarcanSegurosDeBorrar(@TempDir Path raiz) throws IOException {
        Files.write(raiz.resolve("video.bin"), new byte[5000]);
        ScanConfig config = new ScanConfig(6, 1000, true, List.of(raiz));

        ScanResult resultado = new LargeFileScanner().scan(config);
        assertTrue(resultado.items().stream().noneMatch(DetectedItem::isSafeToDelete),
                "puede ser algo que el usuario quiere conservar");
    }

    // ---- temporales ----

    @Test
    void losTemporalesSiSeMarcanSegurosDeBorrar(@TempDir Path temp) throws IOException {
        Files.writeString(temp.resolve("cache1.tmp"), "basura");
        var scanner = new TempFileScanner(new FakePlatform(List.of(temp), List.of()));

        ScanResult resultado = scanner.scan(ScanConfig.defaults());
        assertFalse(resultado.items().isEmpty());
        assertTrue(resultado.items().stream().allMatch(DetectedItem::isSafeToDelete));
    }

    @Test
    void elTotalDeEspacioSumaLosItems(@TempDir Path temp) throws IOException {
        Files.write(temp.resolve("a.tmp"), new byte[300]);
        Files.write(temp.resolve("b.tmp"), new byte[200]);

        ScanResult resultado = new TempFileScanner(new FakePlatform(List.of(temp), List.of()))
                .scan(ScanConfig.defaults());
        assertEquals(500, resultado.totalSpaceBytes());
    }

    // ---- programas viejos ----

    @Test
    void marcaViejoAlProgramaSinUsoHaceMasDelUmbral(@TempDir Path raiz) {
        var viejo = new InstalledProgram("Programa Viejo", raiz,
                LocalDateTime.now().minusMonths(24), 1000);
        var nuevo = new InstalledProgram("Programa Nuevo", raiz,
                LocalDateTime.now().minusDays(2), 1000);

        var scanner = new OldProgramScanner(new FakePlatform(List.of(), List.of(viejo, nuevo)));
        ScanResult resultado = scanner.scan(ScanConfig.defaults());

        assertEquals(1, resultado.items().size());
    }

    @Test
    void sinFechaDeUsoNoAcusaAlPrograma(@TempDir Path raiz) {
        var desconocido = new InstalledProgram("Sin fecha", raiz, null, 1000);
        var scanner = new OldProgramScanner(new FakePlatform(List.of(), List.of(desconocido)));

        assertTrue(scanner.scan(ScanConfig.defaults()).items().isEmpty(),
                "preferimos un falso negativo antes que sugerir borrar algo que se usa");
    }

    // ---- papelera ----

    @Test
    void enDryRunLaPapeleraNoBorraNada(@TempDir Path raiz) throws IOException {
        Path archivo = raiz.resolve("descartable.txt");
        Files.writeString(archivo, "x");
        var item = new DetectedItem(archivo, 1, LocalDateTime.now(), LocalDateTime.now(), true, 90);

        DeletionResult resultado = new TrashService().deleteAll(List.of(item), true);

        assertTrue(Files.exists(archivo), "en simulacion el archivo sigue estando");
        assertTrue(resultado.wasDryRun());
        assertEquals(1, resultado.deleted().size());
    }

    @Test
    void laPapeleraBloqueaRutasProtegidas() {
        Path protegida = Path.of(System.getProperty("user.home"));
        var item = new DetectedItem(protegida, 1, LocalDateTime.now(), LocalDateTime.now(), true, 99);

        DeletionResult resultado = new TrashService().deleteAll(List.of(item), false);

        assertEquals(1, resultado.blocked().size());
        assertTrue(resultado.deleted().isEmpty());
    }

    @Test
    void elResumenPreviewNoCuentaLoBloqueado(@TempDir Path raiz) throws IOException {
        Path bueno = raiz.resolve("ok.txt");
        Files.write(bueno, new byte[100]);
        var itemBueno = new DetectedItem(bueno, 100, null, null, true, 80);
        var itemProtegido = new DetectedItem(Path.of(System.getProperty("user.home")),
                999999, null, null, true, 80);

        ActionSummary resumen = new TrashService().preview(List.of(itemBueno, itemProtegido), true);

        assertEquals(1, resumen.fileCount());
        assertEquals(1, resumen.blockedCount());
        assertEquals(100, resumen.totalBytes());
        assertTrue(resumen.confirmText().contains("SIMULACION"));
    }

    @Test
    void formatSizeEsLegible() {
        // el separador decimal depende del locale (es-AR usa coma), por eso no lo fijamos
        assertEquals("512 B", ActionSummary.formatSize(512));
        assertTrue(ActionSummary.formatSize(1024L * 1024).matches("1[.,]0 MB"));
        assertTrue(ActionSummary.formatSize(3L * 1024 * 1024 * 1024).matches("3[.,]0 GB"));
    }
}
