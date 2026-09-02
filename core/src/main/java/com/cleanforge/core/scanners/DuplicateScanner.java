package com.cleanforge.core.scanners;

import com.cleanforge.core.config.ScanConfig;
import com.cleanforge.core.model.DetectedItem;
import com.cleanforge.core.model.ScanResult;
import com.cleanforge.core.safety.ExclusionList;
import com.cleanforge.core.scoring.Categories;
import com.cleanforge.core.scoring.ScoringEngine;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Duplicados en dos pasos:
//   1) agrupar por tamano (barato, solo metadata)
//   2) hashear SHA-256 unicamente dentro de los grupos con tamano repetido
// Asi no hasheamos el disco entero, que es lo que hace lenta a la competencia.
public final class DuplicateScanner implements Scanner {

    private static final int PROFUNDIDAD_MAXIMA = 12;
    private static final long TAMANO_MINIMO = 1024; // ignoramos archivos triviales
    private static final int BUFFER = 64 * 1024;

    @Override
    public String getCategory() {
        return Categories.DUPLICADOS;
    }

    @Override
    public ScanResult scan(ScanConfig config) {
        ScoringEngine scoring = new ScoringEngine(config);

        // paso 1: agrupar por tamano
        Map<Long, List<FileWalker.FoundFile>> porTamano = new LinkedHashMap<>();
        for (Path raiz : config.organizeRoots()) {
            if (ExclusionList.isProtected(raiz)) continue;
            for (var archivo : FileWalker.walk(raiz, PROFUNDIDAD_MAXIMA, f -> f.size() >= TAMANO_MINIMO)) {
                if (ExclusionList.isProtected(archivo.path())) continue;
                porTamano.computeIfAbsent(archivo.size(), k -> new ArrayList<>()).add(archivo);
            }
        }

        // paso 2: hashear solo donde hay coincidencia de tamano
        List<DetectedItem> items = new ArrayList<>();
        for (var grupoTamano : porTamano.values()) {
            if (grupoTamano.size() < 2) continue;

            Map<String, List<FileWalker.FoundFile>> porHash = new LinkedHashMap<>();
            for (var archivo : grupoTamano) {
                String hash = sha256(archivo.path());
                if (hash == null) continue; // archivo ilegible, lo salteamos
                porHash.computeIfAbsent(hash, k -> new ArrayList<>()).add(archivo);
            }

            for (var duplicados : porHash.values()) {
                if (duplicados.size() < 2) continue;

                // el primero se conserva, el resto se ofrecen para borrar
                for (int i = 1; i < duplicados.size(); i++) {
                    var dup = duplicados.get(i);
                    int score = scoring.score(dup.path(), dup.size(), dup.lastAccessed(), getCategory());
                    items.add(new DetectedItem(dup.path(), dup.size(),
                            dup.lastAccessed(), dup.lastModified(), true, score));
                }
            }
        }
        return ScanResult.of(getCategory(), items);
    }

    // SHA-256 por streaming, para no cargar archivos grandes enteros en memoria
    static String sha256(Path archivo) {
        try (InputStream in = Files.newInputStream(archivo)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[BUFFER];
            int leidos;
            while ((leidos = in.read(buffer)) != -1) {
                digest.update(buffer, 0, leidos);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (Exception e) {
            return null;
        }
    }
}
