package com.cleanforge.core.platform;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// macOS: ~/Library/Caches, /private/var/folders, y kMDItemLastUsedDate via mdls
final class MacPlatform implements PlatformSupport {

    private static final DateTimeFormatter MDLS_FORMATO =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss Z", Locale.ROOT);

    @Override
    public String name() {
        return "macOS";
    }

    @Override
    public List<Path> tempDirectories() {
        List<Path> rutas = new ArrayList<>();
        Path home = Path.of(System.getProperty("user.home"));
        addIfExists(rutas, home.resolve("Library/Caches"));
        addIfExists(rutas, Path.of("/private/var/folders"));

        // caches de navegadores
        addIfExists(rutas, home.resolve("Library/Caches/Google/Chrome/Default/Cache"));
        addIfExists(rutas, home.resolve("Library/Caches/com.apple.Safari"));
        addIfExists(rutas, home.resolve("Library/Caches/Firefox/Profiles"));
        return rutas;
    }

    @Override
    public List<InstalledProgram> installedPrograms() {
        List<InstalledProgram> programas = new ArrayList<>();
        for (Path carpeta : List.of(Path.of("/Applications"),
                Path.of(System.getProperty("user.home"), "Applications"))) {
            if (!Files.isDirectory(carpeta)) continue;
            try (var stream = Files.list(carpeta)) {
                stream.filter(p -> p.getFileName().toString().endsWith(".app"))
                      .forEach(app -> programas.add(construir(app)));
            } catch (Exception ignorada) {
                // carpeta sin permisos, seguimos con la siguiente
            }
        }
        return programas;
    }

    private InstalledProgram construir(Path app) {
        String nombre = app.getFileName().toString().replaceAll("\\.app$", "");
        return new InstalledProgram(nombre, app, ultimoUso(app), tamano(app));
    }

    // mdls devuelve: kMDItemLastUsedDate = 2025-01-15 10:30:00 +0000
    private LocalDateTime ultimoUso(Path app) {
        List<String> salida = ProcessRunner.run(5,
                "mdls", "-name", "kMDItemLastUsedDate", "-raw", app.toString());
        if (salida.isEmpty()) return null;
        String valor = salida.get(0).trim();
        if (valor.isBlank() || valor.equals("(null)")) return null;
        try {
            return LocalDateTime.parse(valor, MDLS_FORMATO);
        } catch (Exception e) {
            return null;
        }
    }

    private long tamano(Path app) {
        try (var stream = Files.walk(app)) {
            return stream.filter(Files::isRegularFile).mapToLong(p -> {
                try { return Files.size(p); } catch (Exception e) { return 0L; }
            }).sum();
        } catch (Exception e) {
            return 0L;
        }
    }

    private void addIfExists(List<Path> lista, Path ruta) {
        if (ruta != null && Files.isDirectory(ruta)) lista.add(ruta);
    }
}
