package com.cleanforge.core.scanners;

import com.cleanforge.core.config.ScanConfig;
import com.cleanforge.core.model.ScanResult;

// Interfaz base que implementa cada scanner de liberacion de espacio
public interface Scanner {
    String getCategory();
    ScanResult scan(ScanConfig config);
}
