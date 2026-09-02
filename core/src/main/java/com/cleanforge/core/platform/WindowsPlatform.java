package com.cleanforge.core.platform;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

// Windows: %TEMP%, %LOCALAPPDATA%\Temp, caches de navegadores, y el Registro para programas
final class WindowsPlatform implements PlatformSupport {

    @Override
    public String name() {
        return "Windows";
    }

    @Override
    public List<Path> tempDirectories() {
        List<Path> rutas = new ArrayList<>();
        Path local = env("LOCALAPPDATA");
        addIfExists(rutas, env("TEMP"));
        addIfExists(rutas, local == null ? null : local.resolve("Temp"));

        if (local != null) {
            // caches de navegadores basados en Chromium
            addIfExists(rutas, local.resolve("Google/Chrome/User Data/Default/Cache"));
            addIfExists(rutas, local.resolve("Google/Chrome/User Data/Default/Code Cache"));
            addIfExists(rutas, local.resolve("Microsoft/Edge/User Data/Default/Cache"));
            addIfExists(rutas, local.resolve("BraveSoftware/Brave-Browser/User Data/Default/Cache"));
            // Firefox guarda el cache en LOCALAPPDATA tambien
            addIfExists(rutas, local.resolve("Mozilla/Firefox/Profiles"));
            // cache de miniaturas del explorador
            addIfExists(rutas, local.resolve("Microsoft/Windows/Explorer"));
        }
        return rutas;
    }

    @Override
    public List<InstalledProgram> installedPrograms() {
        List<InstalledProgram> programas = new ArrayList<>();
        // las dos vistas del registro: 64 y 32 bits
        leerClave(programas, "HKEY_LOCAL_MACHINE\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Uninstall");
        leerClave(programas, "HKEY_LOCAL_MACHINE\\SOFTWARE\\WOW6432Node\\Microsoft\\Windows\\CurrentVersion\\Uninstall");
        return programas;
    }

    // recorre las subclaves de Uninstall y arma un InstalledProgram por cada una
    private void leerClave(List<InstalledProgram> acumulador, String clave) {
        List<String> subclaves = ProcessRunner.run(20, "reg", "query", clave);
        for (String sub : subclaves) {
            String s = sub.trim();
            if (!s.startsWith("HKEY_")) continue;

            List<String> detalle = ProcessRunner.run(5, "reg", "query", s);
            String nombre = valorDe(detalle, "DisplayName");
            if (nombre == null || nombre.isBlank()) continue;

            String ubicacion = valorDe(detalle, "InstallLocation");
            String fecha = valorDe(detalle, "InstallDate");
            String tamano = valorDe(detalle, "EstimatedSize");

            Path rutaInstalacion = null;
            if (ubicacion != null && !ubicacion.isBlank()) {
                try {
                    rutaInstalacion = Path.of(ubicacion.trim());
                } catch (RuntimeException ignorada) {
                    // ruta invalida en el registro, la dejamos en null
                }
            }

            // el ultimo uso real lo aproximamos con la fecha de modificacion de la carpeta.
            // Si no hay carpeta, caemos a InstallDate del registro.
            LocalDateTime ultimoUso = ultimaModificacion(rutaInstalacion);
            if (ultimoUso == null) ultimoUso = parseInstallDate(fecha);

            acumulador.add(new InstalledProgram(
                    nombre.trim(),
                    rutaInstalacion,
                    ultimoUso,
                    parseEstimatedSize(tamano)
            ));
        }
    }

    // el registro devuelve lineas tipo "    DisplayName    REG_SZ    Nombre del programa"
    private String valorDe(List<String> lineas, String propiedad) {
        for (String linea : lineas) {
            String t = linea.trim();
            if (!t.startsWith(propiedad)) continue;
            int idx = t.indexOf("REG_");
            if (idx < 0) continue;
            int espacio = t.indexOf(' ', idx);
            if (espacio < 0) continue;
            return t.substring(espacio).trim();
        }
        return null;
    }

    private LocalDateTime ultimaModificacion(Path carpeta) {
        if (carpeta == null || !Files.isDirectory(carpeta)) return null;
        try {
            return LocalDateTime.ofInstant(
                    Files.getLastModifiedTime(carpeta).toInstant(),
                    java.time.ZoneId.systemDefault());
        } catch (Exception e) {
            return null;
        }
    }

    // InstallDate viene como yyyyMMdd
    private LocalDateTime parseInstallDate(String valor) {
        if (valor == null || valor.trim().length() != 8) return null;
        try {
            return java.time.LocalDate
                    .parse(valor.trim(), DateTimeFormatter.ofPattern("yyyyMMdd"))
                    .atStartOfDay();
        } catch (Exception e) {
            return null;
        }
    }

    // EstimatedSize esta en KB y en hexadecimal (0x...)
    private long parseEstimatedSize(String valor) {
        if (valor == null || valor.isBlank()) return 0L;
        try {
            String v = valor.trim();
            long kb = v.startsWith("0x")
                    ? Long.parseLong(v.substring(2), 16)
                    : Long.parseLong(v);
            return kb * 1024L;
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private Path env(String variable) {
        String valor = System.getenv(variable);
        if (valor == null || valor.isBlank()) return null;
        try {
            return Path.of(valor);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void addIfExists(List<Path> lista, Path ruta) {
        if (ruta != null && Files.isDirectory(ruta)) lista.add(ruta);
    }
}
