package com.cleanforge.core.safety;

// Resumen que se le muestra al usuario ANTES de ejecutar cualquier accion.
// "vas a liberar X GB" / "vas a mover N archivos"
public record ActionSummary(int fileCount, long totalBytes, int blockedCount, boolean dryRun) {

    public String humanSize() {
        return formatSize(totalBytes);
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        String[] u = {"KB", "MB", "GB", "TB"};
        double v = bytes;
        int i = -1;
        while (v >= 1024 && i < u.length - 1) { v /= 1024; i++; }
        return String.format("%.1f %s", v, u[i]);
    }

    // texto de confirmacion para el dialogo de la UI
    public String confirmText() {
        StringBuilder sb = new StringBuilder();
        if (dryRun) sb.append("[SIMULACION] ");
        sb.append("Vas a enviar a la papelera ").append(fileCount)
          .append(fileCount == 1 ? " elemento" : " elementos")
          .append(" y liberar ").append(humanSize()).append('.');
        if (blockedCount > 0) {
            sb.append(' ').append(blockedCount)
              .append(blockedCount == 1 ? " ruta protegida fue excluida." : " rutas protegidas fueron excluidas.");
        }
        return sb.toString();
    }
}
