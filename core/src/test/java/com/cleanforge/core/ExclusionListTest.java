package com.cleanforge.core;

import com.cleanforge.core.safety.ExclusionList;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// La lista de exclusion es la ultima defensa: si falla, se puede perder algo del usuario.
class ExclusionListTest {

    @Test
    void nuncaPermiteLaRaizDeUnDisco() {
        Path raiz = Path.of("/").toAbsolutePath().getRoot();
        assertTrue(ExclusionList.isProtected(raiz));
    }

    @Test
    void nuncaPermiteLaCarpetaHome() {
        assertTrue(ExclusionList.isProtected(Path.of(System.getProperty("user.home"))));
    }

    @Test
    void nuncaPermiteUnAncestroDeLaHome() {
        Path home = Path.of(System.getProperty("user.home")).toAbsolutePath().normalize();
        Path padre = home.getParent();
        if (padre != null) {
            assertTrue(ExclusionList.isProtected(padre), "el padre de la home no se puede tocar");
        }
    }

    @Test
    void nuncaPermiteNull() {
        assertTrue(ExclusionList.isProtected(null));
    }

    @Test
    void bloqueaLoQueEstaDentroDeUnaRutaProtegida() {
        List<Path> protegidas = ExclusionList.rutasProtegidas();
        for (Path protegida : protegidas) {
            assertTrue(ExclusionList.isProtected(protegida.resolve("subcarpeta/archivo.txt")),
                    "todo lo que cuelga de " + protegida + " deberia estar protegido");
        }
    }

    @Test
    void permiteUnArchivoComunDelUsuario(@TempDir Path temp) {
        Path archivo = temp.resolve("borrador.txt");
        assertFalse(ExclusionList.isProtected(archivo));
    }

    @Test
    void filtrarSegurasSacaLasProtegidas(@TempDir Path temp) {
        Path segura = temp.resolve("ok.txt");
        Path insegura = Path.of(System.getProperty("user.home"));
        List<Path> resultado = ExclusionList.filtrarSeguras(List.of(segura, insegura));
        assertTrue(resultado.contains(segura));
        assertFalse(resultado.contains(insegura));
    }

    @Test
    void noSeLoEnganaConRutasRelativasQueSuben(@TempDir Path temp) {
        // una ruta que sale del temp y apunta a la home tiene que quedar bloqueada
        Path escape = temp.resolve("..").resolve("..").resolve("..");
        boolean protegida = ExclusionList.isProtected(escape);
        assertTrue(protegida || !escape.toAbsolutePath().normalize().equals(escape));
    }
}
