package com.cleanforge.core.organizer;

import com.cleanforge.core.model.OrganizationSuggestion;
import com.cleanforge.core.safety.ExclusionList;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Aplica un plan de reorganizacion. Solo mueve: nunca copia ni borra.
// Se ejecuta unicamente despues de que el usuario confirma el plan completo.
public final class OrganizationExecutor {

    public MoveResult apply(List<OrganizationSuggestion> plan, boolean dryRun) {
        List<Path> movidos = new ArrayList<>();
        List<Path> bloqueados = new ArrayList<>();
        Map<Path, String> fallidos = new LinkedHashMap<>();

        for (OrganizationSuggestion sugerencia : plan) {
            Path origen = sugerencia.currentPath();
            Path destino = sugerencia.suggestedPath();

            // ninguna punta del movimiento puede tocar una ruta protegida
            if (ExclusionList.isProtected(origen) || ExclusionList.isProtected(destino)) {
                bloqueados.add(origen);
                continue;
            }
            if (!Files.exists(origen)) {
                fallidos.put(origen, "ya no existe");
                continue;
            }
            if (dryRun) {
                movidos.add(origen);
                continue;
            }

            try {
                Path carpetaDestino = destino.getParent();
                if (carpetaDestino != null) Files.createDirectories(carpetaDestino);

                // si ya hay un archivo con ese nombre le agregamos un sufijo, no lo pisamos
                Path destinoFinal = resolverColision(destino);
                Files.move(origen, destinoFinal);
                movidos.add(origen);
            } catch (Exception e) {
                fallidos.put(origen, e.getClass().getSimpleName() + ": " + e.getMessage());
            }
        }
        return new MoveResult(movidos, bloqueados, fallidos, dryRun);
    }

    // nunca sobreescribimos: archivo.txt -> archivo (2).txt
    static Path resolverColision(Path destino) {
        if (!Files.exists(destino)) return destino;

        Path carpeta = destino.getParent();
        Path nombrePath = destino.getFileName();
        if (carpeta == null || nombrePath == null) return destino;

        String nombre = nombrePath.toString();
        String base = nombre;
        String extension = "";
        int punto = nombre.lastIndexOf('.');
        if (punto > 0) {
            base = nombre.substring(0, punto);
            extension = nombre.substring(punto);
        }

        for (int i = 2; i < 1000; i++) {
            Path candidato = carpeta.resolve(base + " (" + i + ")" + extension);
            if (!Files.exists(candidato)) return candidato;
        }
        return destino;
    }

    // cuenta cuantos archivos toca el plan, para el dialogo de confirmacion
    public static String confirmText(List<OrganizationSuggestion> plan, boolean dryRun) {
        long bloqueados = plan.stream()
                .filter(s -> ExclusionList.isProtected(s.currentPath())
                          || ExclusionList.isProtected(s.suggestedPath()))
                .count();
        long movibles = plan.size() - bloqueados;

        StringBuilder sb = new StringBuilder();
        if (dryRun) sb.append("[SIMULACION] ");
        sb.append("Vas a mover ").append(movibles)
          .append(movibles == 1 ? " archivo." : " archivos.");
        if (bloqueados > 0) sb.append(' ').append(bloqueados).append(" quedan excluidos por seguridad.");
        sb.append(" No se borra nada.");
        return sb.toString();
    }
}
