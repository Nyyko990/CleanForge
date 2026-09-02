package com.cleanforge.core.platform;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

// Linux: ~/.cache, /tmp, y dpkg -l o rpm -qa segun la distro
final class LinuxPlatform implements PlatformSupport {

    @Override
    public String name() {
        return "Linux";
    }

    @Override
    public List<Path> tempDirectories() {
        List<Path> rutas = new ArrayList<>();
        Path home = Path.of(System.getProperty("user.home"));
        addIfExists(rutas, home.resolve(".cache"));
        addIfExists(rutas, Path.of("/tmp"));

        // caches de navegadores
        addIfExists(rutas, home.resolve(".cache/google-chrome/Default/Cache"));
        addIfExists(rutas, home.resolve(".cache/mozilla/firefox"));
        addIfExists(rutas, home.resolve(".cache/chromium/Default/Cache"));
        return rutas;
    }

    @Override
    public List<InstalledProgram> installedPrograms() {
        List<InstalledProgram> programas = new ArrayList<>();

        // primero dpkg (Debian/Ubuntu), si no hay nada probamos rpm (Fedora/RHEL)
        List<String> dpkg = ProcessRunner.run(20, "dpkg-query", "-W", "-f=${Package}\t${Installed-Size}\n");
        if (!dpkg.isEmpty()) {
            for (String linea : dpkg) {
                String[] partes = linea.split("\t");
                if (partes.length < 1 || partes[0].isBlank()) continue;
                long bytes = 0L;
                if (partes.length >= 2) {
                    try { bytes = Long.parseLong(partes[1].trim()) * 1024L; }
                    catch (NumberFormatException ignorada) { bytes = 0L; }
                }
                programas.add(new InstalledProgram(partes[0].trim(), null, null, bytes));
            }
            return programas;
        }

        List<String> rpm = ProcessRunner.run(20, "rpm", "-qa", "--queryformat", "%{NAME}\t%{SIZE}\n");
        for (String linea : rpm) {
            String[] partes = linea.split("\t");
            if (partes.length < 1 || partes[0].isBlank()) continue;
            long bytes = 0L;
            if (partes.length >= 2) {
                try { bytes = Long.parseLong(partes[1].trim()); }
                catch (NumberFormatException ignorada) { bytes = 0L; }
            }
            programas.add(new InstalledProgram(partes[0].trim(), null, null, bytes));
        }
        return programas;
    }

    // en Linux no hay "ultimo uso" confiable por paquete, aproximamos con el binario en /usr/bin
    static LocalDateTime ultimoUsoBinario(String paquete) {
        Path binario = Path.of("/usr/bin", paquete);
        if (!Files.exists(binario)) return null;
        try {
            return LocalDateTime.ofInstant(
                    Files.getLastModifiedTime(binario).toInstant(), ZoneId.systemDefault());
        } catch (Exception e) {
            return null;
        }
    }

    private void addIfExists(List<Path> lista, Path ruta) {
        if (ruta != null && Files.isDirectory(ruta)) lista.add(ruta);
    }
}
