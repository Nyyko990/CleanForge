// core no depende de JavaFX: solo del JDK. java.desktop es por Desktop.moveToTrash().
module cleanforge.core {
    requires java.desktop;

    exports com.cleanforge.core;
    exports com.cleanforge.core.config;
    exports com.cleanforge.core.model;
    exports com.cleanforge.core.organizer;
    exports com.cleanforge.core.platform;
    exports com.cleanforge.core.safety;
    exports com.cleanforge.core.scanners;
    exports com.cleanforge.core.scoring;
}
