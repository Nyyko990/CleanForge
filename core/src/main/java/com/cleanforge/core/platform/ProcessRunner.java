package com.cleanforge.core.platform;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

// Helper para consultar herramientas del SO (reg, mdls, dpkg...) sin colgar la app
final class ProcessRunner {

    private ProcessRunner() {}

    // corre un comando y devuelve sus lineas. Lista vacia si falla o si tarda demasiado.
    static List<String> run(int timeoutSeconds, String... comando) {
        List<String> salida = new ArrayList<>();
        Process proceso = null;
        try {
            ProcessBuilder pb = new ProcessBuilder(comando);
            pb.redirectErrorStream(true);
            proceso = pb.start();

            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(proceso.getInputStream(), Charset.defaultCharset()))) {
                String linea;
                while ((linea = br.readLine()) != null) {
                    salida.add(linea);
                }
            }
            if (!proceso.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                proceso.destroyForcibly();
                return List.of();
            }
        } catch (Exception e) {
            // si la herramienta no existe en este sistema devolvemos vacio, no rompemos el escaneo
            if (proceso != null) proceso.destroyForcibly();
            return List.of();
        }
        return salida;
    }
}
