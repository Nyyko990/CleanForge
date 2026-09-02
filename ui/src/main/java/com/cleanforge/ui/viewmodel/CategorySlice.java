package com.cleanforge.ui.viewmodel;

import com.cleanforge.ui.theme.Tokens;

// Una porcion del grafico de distribucion: cuanto ocupa una categoria sobre el total.
// Snapshot inmutable; la reactividad la da la ObservableList que las contiene.
public record CategorySlice(String categoria, long bytes, int archivos, double fraccion) {

    public String colorHex() {
        return Tokens.colorCategoria(categoria);
    }
}
