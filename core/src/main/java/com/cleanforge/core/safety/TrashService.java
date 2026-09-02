package com.cleanforge.core.safety;

import com.cleanforge.core.model.DetectedItem;

import java.awt.Desktop;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Unico punto del sistema autorizado a borrar. Siempre papelera, nunca borrado permanente.
public final class TrashService {

    // true si este SO/entorno soporta mover a papelera
    public static boolean trashSupported() {
        try {
            return Desktop.isDesktopSupported()
                    && Desktop.getDesktop().isSupported(Desktop.Action.MOVE_TO_TRASH);
        } catch (RuntimeException e) {
            return false;
        }
    }

    // resumen previo para el dialogo de confirmacion, sin tocar nada
    public ActionSummary preview(List<DetectedItem> items, boolean dryRun) {
        int bloqueados = 0;
        long bytes = 0;
        int archivos = 0;
        for (DetectedItem item : items) {
            if (ExclusionList.isProtected(item.path())) {
                bloqueados++;
            } else {
                archivos++;
                bytes += item.sizeBytes();
            }
        }
        return new ActionSummary(archivos, bytes, bloqueados, dryRun);
    }

    // Ejecuta el borrado. En dry-run no toca el disco pero reporta lo que haria.
    public DeletionResult deleteAll(List<DetectedItem> items, boolean dryRun) {
        List<Path> borrados = new ArrayList<>();
        List<Path> bloqueados = new ArrayList<>();
        Map<Path, String> fallidos = new LinkedHashMap<>();
        long liberados = 0;

        for (DetectedItem item : items) {
            Path ruta = item.path();

            // guarda dura: la exclusion se revalida aca aunque ya se haya filtrado antes
            if (ExclusionList.isProtected(ruta)) {
                bloqueados.add(ruta);
                continue;
            }
            if (!Files.exists(ruta)) {
                fallidos.put(ruta, "ya no existe");
                continue;
            }
            if (dryRun) {
                // simulacion: contabilizamos pero no tocamos el disco
                borrados.add(ruta);
                liberados += item.sizeBytes();
                continue;
            }
            if (!trashSupported()) {
                fallidos.put(ruta, "este sistema no soporta papelera");
                continue;
            }
            try {
                boolean ok = Desktop.getDesktop().moveToTrash(ruta.toFile());
                if (ok) {
                    borrados.add(ruta);
                    liberados += item.sizeBytes();
                } else {
                    fallidos.put(ruta, "el sistema rechazo el envio a papelera");
                }
            } catch (RuntimeException e) {
                fallidos.put(ruta, e.getClass().getSimpleName() + ": " + e.getMessage());
            }
        }
        return new DeletionResult(borrados, bloqueados, fallidos, liberados, dryRun);
    }
}
