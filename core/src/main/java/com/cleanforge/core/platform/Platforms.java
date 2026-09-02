package com.cleanforge.core.platform;

import java.util.Locale;

// Fabrica: devuelve la implementacion correcta para el SO actual
public final class Platforms {

    private Platforms() {}

    private static PlatformSupport instancia;

    public static synchronized PlatformSupport current() {
        if (instancia == null) {
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            if (os.contains("win")) {
                instancia = new WindowsPlatform();
            } else if (os.contains("mac") || os.contains("darwin")) {
                instancia = new MacPlatform();
            } else {
                instancia = new LinuxPlatform();
            }
        }
        return instancia;
    }

    // permite inyectar una implementacion falsa en los tests
    public static synchronized void override(PlatformSupport soporte) {
        instancia = soporte;
    }
}
