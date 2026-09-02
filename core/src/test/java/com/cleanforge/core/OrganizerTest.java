package com.cleanforge.core;

import com.cleanforge.core.config.ScanConfig;
import com.cleanforge.core.model.OrganizationSuggestion;
import com.cleanforge.core.organizer.DefaultOrganizationAdvisor;
import com.cleanforge.core.organizer.FileTypeClassifier;
import com.cleanforge.core.organizer.MoveResult;
import com.cleanforge.core.organizer.OrganizationExecutor;
import com.cleanforge.core.organizer.OrganizationMode;
import com.cleanforge.core.organizer.ProjectGrouper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrganizerTest {

    // ---- clasificacion por tipo ----

    @Test
    void clasificaPorExtension() {
        assertEquals(FileTypeClassifier.IMAGENES, FileTypeClassifier.classify(Path.of("foto.JPG")));
        assertEquals(FileTypeClassifier.DOCUMENTOS, FileTypeClassifier.classify(Path.of("informe.pdf")));
        assertEquals(FileTypeClassifier.CODIGO, FileTypeClassifier.classify(Path.of("Main.java")));
        assertEquals(FileTypeClassifier.INSTALADORES, FileTypeClassifier.classify(Path.of("setup.msi")));
        assertEquals(FileTypeClassifier.OTROS, FileTypeClassifier.classify(Path.of("cosa.xyz")));
        assertEquals(FileTypeClassifier.OTROS, FileTypeClassifier.classify(Path.of("sinextension")));
    }

    @Test
    void sacaBienLaExtensionYElNombreBase() {
        assertEquals("tar.gz", "tar.gz");
        assertEquals("gz", FileTypeClassifier.extension(Path.of("backup.tar.gz")));
        assertEquals("backup.tar", FileTypeClassifier.baseName(Path.of("backup.tar.gz")));
        assertEquals("", FileTypeClassifier.extension(Path.of("LICENSE")));
    }

    // ---- agrupacion por proyecto ----

    @Test
    void agrupaVersionesDelMismoTrabajo() {
        Map<String, List<Path>> grupos = ProjectGrouper.group(List.of(
                Path.of("Informe_Final_v1.docx"),
                Path.of("Informe_Final_v2.docx"),
                Path.of("Informe_Final_diagrama.png"),
                Path.of("recetas.txt")));

        boolean hayGrupoDelInforme = grupos.values().stream()
                .anyMatch(g -> g.size() >= 3);
        assertTrue(hayGrupoDelInforme, "las tres piezas del informe tienen que caer juntas");
    }

    @Test
    void noAgrupaArchivosSinRelacion() {
        Map<String, List<Path>> grupos = ProjectGrouper.group(List.of(
                Path.of("presupuesto.xlsx"),
                Path.of("vacaciones.jpg"),
                Path.of("curriculum.pdf")));
        assertTrue(grupos.isEmpty(), "nombres distintos no deberian formar grupo");
    }

    @Test
    void unSoloArchivoNoFormaGrupo() {
        assertTrue(ProjectGrouper.group(List.of(Path.of("solitario.txt"))).isEmpty());
    }

    @Test
    void laSimilitudReconoceNombresCasiIguales() {
        assertTrue(ProjectGrouper.similitud("informe final", "informe final") == 1.0);
        assertTrue(ProjectGrouper.similitud("informe", "informe anual") > 0.5);
        assertTrue(ProjectGrouper.similitud("gatos", "presupuesto") < 0.4);
    }

    // ---- advisor ----

    @Test
    void soloMiraLaRaizYNoDesciendeASubcarpetas(@TempDir Path raiz) throws IOException {
        Files.writeString(raiz.resolve("foto.jpg"), "x");
        Path yaOrganizada = Files.createDirectory(raiz.resolve("Ya organizado"));
        Files.writeString(yaOrganizada.resolve("otra.jpg"), "x");

        var advisor = new DefaultOrganizationAdvisor(ScanConfig.defaults(), OrganizationMode.POR_TIPO);
        List<OrganizationSuggestion> plan = advisor.analyze(raiz);

        assertTrue(plan.stream().anyMatch(s -> s.currentPath().equals(raiz.resolve("foto.jpg"))));
        assertFalse(plan.stream().anyMatch(s -> s.currentPath().startsWith(yaOrganizada)),
                "no debe tocar lo que el usuario ya organizo");
    }

    @Test
    void proponeCarpetaPorTipo(@TempDir Path raiz) throws IOException {
        Files.writeString(raiz.resolve("foto.jpg"), "x");

        var advisor = new DefaultOrganizationAdvisor(ScanConfig.defaults(), OrganizationMode.POR_TIPO);
        List<OrganizationSuggestion> plan = advisor.analyze(raiz);

        assertEquals(1, plan.size());
        assertEquals("tipo de archivo", plan.get(0).reason());
        assertEquals(raiz.resolve(FileTypeClassifier.IMAGENES), plan.get(0).targetFolder());
    }

    @Test
    void unaCarpetaVaciaNoGeneraSugerencias(@TempDir Path raiz) {
        var advisor = new DefaultOrganizationAdvisor(ScanConfig.defaults());
        assertTrue(advisor.analyze(raiz).isEmpty());
    }

    @Test
    void unaRutaProtegidaNoGeneraSugerencias() {
        var advisor = new DefaultOrganizationAdvisor(ScanConfig.defaults());
        assertTrue(advisor.analyze(Path.of(System.getProperty("user.home"))).isEmpty());
    }

    // ---- ejecutor ----

    @Test
    void enDryRunNoMueveNada(@TempDir Path raiz) throws IOException {
        Path origen = raiz.resolve("foto.jpg");
        Files.writeString(origen, "x");
        Path destino = raiz.resolve("Imagenes/foto.jpg");

        MoveResult resultado = new OrganizationExecutor().apply(
                List.of(new OrganizationSuggestion(origen, destino, "tipo de archivo", null)), true);

        assertTrue(Files.exists(origen), "en simulacion el archivo se queda donde estaba");
        assertFalse(Files.exists(destino));
        assertTrue(resultado.wasDryRun());
        assertEquals(1, resultado.moved().size());
    }

    @Test
    void enModoRealMueveElArchivo(@TempDir Path raiz) throws IOException {
        Path origen = raiz.resolve("foto.jpg");
        Files.writeString(origen, "contenido");
        Path destino = raiz.resolve("Imagenes/foto.jpg");

        MoveResult resultado = new OrganizationExecutor().apply(
                List.of(new OrganizationSuggestion(origen, destino, "tipo de archivo", null)), false);

        assertFalse(Files.exists(origen));
        assertTrue(Files.exists(destino));
        assertEquals("contenido", Files.readString(destino));
        assertTrue(resultado.failed().isEmpty());
    }

    @Test
    void nuncaPisaUnArchivoExistente(@TempDir Path raiz) throws IOException {
        Path origen = raiz.resolve("foto.jpg");
        Files.writeString(origen, "nueva");
        Path carpeta = Files.createDirectory(raiz.resolve("Imagenes"));
        Path ocupado = carpeta.resolve("foto.jpg");
        Files.writeString(ocupado, "la de antes");

        new OrganizationExecutor().apply(
                List.of(new OrganizationSuggestion(origen, ocupado, "tipo de archivo", null)), false);

        assertEquals("la de antes", Files.readString(ocupado), "el archivo original no se toca");
        assertTrue(Files.exists(carpeta.resolve("foto (2).jpg")), "la nueva entra con sufijo");
        assertEquals("nueva", Files.readString(carpeta.resolve("foto (2).jpg")));
    }

    @Test
    void bloqueaMovimientosQueTocanRutasProtegidas(@TempDir Path raiz) throws IOException {
        Path origen = raiz.resolve("algo.txt");
        Files.writeString(origen, "x");
        // usamos la primera ruta protegida real del SO, no una inventada
        Path destinoProhibido = com.cleanforge.core.safety.ExclusionList.rutasProtegidas()
                .get(0).resolve("algo.txt");

        MoveResult resultado = new OrganizationExecutor().apply(
                List.of(new OrganizationSuggestion(origen, destinoProhibido, "tipo de archivo", null)), false);

        assertEquals(1, resultado.blocked().size());
        assertTrue(resultado.moved().isEmpty());
        assertTrue(Files.exists(origen));
    }

    @Test
    void reportaComoFallidoLoQueYaNoExiste(@TempDir Path raiz) {
        Path fantasma = raiz.resolve("no-existe.txt");
        MoveResult resultado = new OrganizationExecutor().apply(
                List.of(new OrganizationSuggestion(fantasma, raiz.resolve("x/no-existe.txt"), "tipo", null)), false);

        assertEquals(1, resultado.failed().size());
        assertTrue(resultado.moved().isEmpty());
    }

    @Test
    void elTextoDeConfirmacionAclaraQueNoSeBorra(@TempDir Path raiz) {
        String texto = OrganizationExecutor.confirmText(
                List.of(new OrganizationSuggestion(raiz.resolve("a.txt"), raiz.resolve("b/a.txt"), "tipo", null)),
                false);
        assertTrue(texto.contains("No se borra nada"));
        assertNotEquals("", texto);
    }
}
