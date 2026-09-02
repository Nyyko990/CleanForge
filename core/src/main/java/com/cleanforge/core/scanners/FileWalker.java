package com.cleanforge.core.scanners;

import com.cleanforge.core.safety.ExclusionList;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

// Recorrido de archivos tolerante a fallas: si una carpeta no se puede leer, sigue.
// Nunca entra en rutas protegidas.
public final class FileWalker {

    private FileWalker() {}

    // archivo encontrado con sus atributos ya leidos, para no consultarlos dos veces
    public record FoundFile(Path path, long size, LocalDateTime lastAccessed, LocalDateTime lastModified) {}

    public static List<FoundFile> walk(Path raiz, int maxDepth, Predicate<FoundFile> filtro) {
        List<FoundFile> encontrados = new ArrayList<>();
        if (raiz == null || !Files.isDirectory(raiz)) return encontrados;

        try {
            Files.walkFileTree(raiz, java.util.Set.of(), maxDepth, new SimpleFileVisitor<>() {

                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    // no descendemos a rutas protegidas jamas
                    if (ExclusionList.isProtected(dir) && !dir.equals(raiz)) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (!attrs.isRegularFile()) return FileVisitResult.CONTINUE;
                    FoundFile f = new FoundFile(
                            file,
                            attrs.size(),
                            aLocal(attrs.lastAccessTime().toMillis()),
                            aLocal(attrs.lastModifiedTime().toMillis()));
                    if (filtro == null || filtro.test(f)) encontrados.add(f);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) {
                    // sin permisos o archivo bloqueado: lo salteamos sin romper el escaneo
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException | RuntimeException e) {
            // la raiz dejo de ser accesible a mitad del recorrido, devolvemos lo que juntamos
            return encontrados;
        }
        return encontrados;
    }

    // lista solo el primer nivel de una carpeta, sin descender
    public static List<FoundFile> listTopLevel(Path carpeta) {
        return walk(carpeta, 1, null);
    }

    private static LocalDateTime aLocal(long millis) {
        if (millis <= 0) return null;
        try {
            return LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis), ZoneId.systemDefault());
        } catch (Exception e) {
            return null;
        }
    }

}
