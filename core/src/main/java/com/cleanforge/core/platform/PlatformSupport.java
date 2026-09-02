package com.cleanforge.core.platform;

import java.nio.file.Path;
import java.util.List;

// Todo el branching por SO vive detras de esta interfaz.
// Los scanners no deben consultar os.name nunca.
public interface PlatformSupport {

    String name();

    // rutas de temporales y cache propias del SO y de los navegadores
    List<Path> tempDirectories();

    // programas instalados con su ultima fecha de uso real
    List<InstalledProgram> installedPrograms();
}
