package com.cleanforge.ui;

import com.cleanforge.core.CleanForgeEngine;
import com.cleanforge.core.config.ScanConfig;
import com.cleanforge.core.model.OrganizationSuggestion;
import com.cleanforge.core.model.ScanResult;
import com.cleanforge.ui.viewmodel.DashboardModel;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.List;

// Estado compartido entre vistas. La UI observa esto, no llama al core directamente.
public final class AppState {

    private final ObservableList<ScanResult> results = FXCollections.observableArrayList();
    private final ObservableList<OrganizationSuggestion> plan = FXCollections.observableArrayList();

    // dry-run arranca en true por seguridad: no se toca nada hasta que el usuario lo desactive
    private final BooleanProperty dryRun = new SimpleBooleanProperty(true);
    private final BooleanProperty scanning = new SimpleBooleanProperty(false);
    private final StringProperty status = new SimpleStringProperty("Listo para escanear");

    private ScanConfig config = ScanConfig.defaults();

    // capa observable derivada de results(): es lo que bindea el dashboard
    private final DashboardModel model = new DashboardModel(results);

    public DashboardModel model() {
        return model;
    }

    public ObservableList<ScanResult> results() {
        return results;
    }

    public ObservableList<OrganizationSuggestion> plan() {
        return plan;
    }

    public BooleanProperty dryRunProperty() {
        return dryRun;
    }

    public boolean isDryRun() {
        return dryRun.get();
    }

    public BooleanProperty scanningProperty() {
        return scanning;
    }

    public StringProperty statusProperty() {
        return status;
    }

    public void setStatus(String texto) {
        status.set(texto);
    }

    public ScanConfig config() {
        return config;
    }

    public void setConfig(ScanConfig nueva) {
        this.config = nueva;
    }

    // el engine se construye con la config vigente en el momento de usarlo
    public CleanForgeEngine engine() {
        return new CleanForgeEngine(config.withDryRun(dryRun.get()));
    }

    public long totalDetectedBytes() {
        return results.stream().mapToLong(ScanResult::totalSpaceBytes).sum();
    }

    public int totalDetectedItems() {
        return results.stream().mapToInt(r -> r.items().size()).sum();
    }

    public List<ScanResult> resultsSnapshot() {
        return List.copyOf(results);
    }
}
