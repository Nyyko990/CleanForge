// La UI depende de core y de JavaFX. core no sabe que la UI existe.
module cleanforge.ui {
    requires cleanforge.core;
    requires javafx.controls;

    exports com.cleanforge.ui;
    exports com.cleanforge.ui.views;
    exports com.cleanforge.ui.components;
    exports com.cleanforge.ui.theme;
    exports com.cleanforge.ui.viewmodel;
}
