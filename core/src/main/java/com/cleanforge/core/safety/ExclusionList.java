package com.cleanforge.core.safety;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// Lista de exclusion hardcodeada: rutas criticas que ningun modulo puede tocar nunca.
// Es la ultima linea de defensa, se consulta antes de proponer Y antes de ejecutar.
public final class ExclusionList {

    private ExclusionList() {}

    private static final List<Path> RUTAS_PROTEGIDAS = construirProtegidas();

    private static List<Path> construirProtegidas() {
        List<Path> p = new ArrayList<>();
        String home = System.getProperty("user.home");
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);

        if (os.contains("win")) {
            String sysDrive = System.getenv("SystemDrive");
            if (sysDrive == null) sysDrive = "C:";
            // usamos barras normales: Path.of las normaliza igual en Windows
            agregar(p, sysDrive + "/Windows");
            agregar(p, sysDrive + "/Program Files");
            agregar(p, sysDrive + "/Program Files (x86)");
            agregar(p, sysDrive + "/ProgramData");
            agregar(p, sysDrive + "/Recovery");
            agregar(p, sysDrive + "/$Recycle.Bin");
            agregar(p, sysDrive + "/System Volume Information");
            // AppData/Roaming guarda configuracion real de programas, no es cache descartable
            agregar(p, home + "/AppData/Roaming");
        } else if (os.contains("mac")) {
            agregar(p, "/System");
            agregar(p, "/Library");
            agregar(p, "/Applications");
            agregar(p, "/usr");
            agregar(p, "/bin");
            agregar(p, "/sbin");
            agregar(p, "/etc");
            agregar(p, "/var");
            agregar(p, home + "/Library/Keychains");
        } else {
            agregar(p, "/bin");
            agregar(p, "/sbin");
            agregar(p, "/usr");
            agregar(p, "/etc");
            agregar(p, "/boot");
            agregar(p, "/dev");
            agregar(p, "/proc");
            agregar(p, "/sys");
            agregar(p, "/var/lib");
            agregar(p, "/opt");
        }

        // credenciales y config sensible del usuario, en cualquier SO
        agregar(p, home + "/.ssh");
        agregar(p, home + "/.gnupg");
        agregar(p, home + "/.aws");
        agregar(p, home + "/.config");
        return List.copyOf(p);
    }

    private static void agregar(List<Path> lista, String ruta) {
        try {
            lista.add(Path.of(ruta).toAbsolutePath().normalize());
        } catch (RuntimeException ignorada) {
            // ruta invalida en este SO, la salteamos
        }
    }

    // true si la ruta esta protegida y no se puede borrar ni mover bajo ninguna circunstancia
    public static boolean isProtected(Path candidata) {
        if (candidata == null) return true;

        Path ruta;
        try {
            ruta = candidata.toAbsolutePath().normalize();
        } catch (RuntimeException e) {
            return true; // si no la podemos normalizar, no la tocamos
        }

        // nunca la raiz de un disco
        if (ruta.getParent() == null) return true;

        // nunca la carpeta home del usuario en si misma
        Path home = Path.of(System.getProperty("user.home")).toAbsolutePath().normalize();
        if (ruta.equals(home)) return true;

        // nunca un ancestro de la home (ej: C:\Users)
        if (home.startsWith(ruta)) return true;

        for (Path protegida : RUTAS_PROTEGIDAS) {
            if (ruta.equals(protegida) || ruta.startsWith(protegida)) return true;
        }
        return false;
    }

    // filtra una lista dejando solo lo que se puede tocar
    public static List<Path> filtrarSeguras(List<Path> rutas) {
        return rutas.stream().filter(r -> !isProtected(r)).toList();
    }

    public static List<Path> rutasProtegidas() {
        return RUTAS_PROTEGIDAS;
    }
}
