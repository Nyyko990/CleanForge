package com.cleanforge.ui.viewmodel;

import com.cleanforge.core.model.DetectedItem;
import com.cleanforge.core.model.ScanResult;
import com.cleanforge.core.scoring.Categories;
import com.cleanforge.ui.components.SelectableItem;
import com.cleanforge.ui.theme.HeatScale;

import javafx.beans.property.IntegerProperty;
import javafx.beans.property.LongProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Capa observable entre el dominio y la vista.
//
// Los records del core (ScanResult, DetectedItem, OrganizationSuggestion) son inmutables
// y asi se quedan: envolverlos aca es lo que permite que el dashboard se redibuje solo
// sin volver mutable el dominio. Todo lo que la vista bindea vive en esta clase.
//
// Se recalcula cuando cambia la lista de resultados, y tambien cuando el usuario borra
// u organiza archivos dentro de la app (registrarBorrado / registrarMovimiento), que es
// lo que hace que el dashboard quede al dia sin reiniciar ni re-escanear.
public final class DashboardModel {

    private static final int TOP_IMPACTO = 6;

    private final ObservableList<ScanResult> origen;

    // ---- colecciones derivadas que las vistas observan ----
    private final ObservableList<CategorySlice> distribucion = FXCollections.observableArrayList();
    private final ObservableList<ImpactEntry> impacto = FXCollections.observableArrayList();
    private final ObservableList<SelectableItem> sugerencias = FXCollections.observableArrayList();

    // ---- metricas ----
    private final LongProperty espacioDetectado = new SimpleLongProperty(0);
    private final IntegerProperty archivosDetectados = new SimpleIntegerProperty(0);
    private final LongProperty espacioLiberado = new SimpleLongProperty(0);
    private final IntegerProperty archivosLiberados = new SimpleIntegerProperty(0);
    private final LongProperty duplicadosBytes = new SimpleLongProperty(0);
    private final IntegerProperty duplicadosArchivos = new SimpleIntegerProperty(0);
    private final IntegerProperty sugerenciasPendientes = new SimpleIntegerProperty(0);
    private final IntegerProperty altaPrioridad = new SimpleIntegerProperty(0);
    private final IntegerProperty archivosOrganizados = new SimpleIntegerProperty(0);
    private final ObjectProperty<LocalDateTime> ultimoEscaneo = new SimpleObjectProperty<>(null);

    public DashboardModel(ObservableList<ScanResult> origen) {
        this.origen = origen;
        origen.addListener((ListChangeListener<ScanResult>) c -> recalcular());
        recalcular();
    }

    // ---- recalculo completo a partir de los resultados vigentes ----

    private void recalcular() {
        long totalBytes = 0;
        int totalItems = 0;
        for (ScanResult r : origen) {
            totalBytes += r.totalSpaceBytes();
            totalItems += r.items().size();
        }
        espacioDetectado.set(totalBytes);
        archivosDetectados.set(totalItems);

        // distribucion por categoria (solo las que tienen algo)
        List<CategorySlice> porcion = new ArrayList<>();
        for (ScanResult r : origen) {
            if (r.totalSpaceBytes() <= 0) continue;
            double fraccion = totalBytes == 0 ? 0 : r.totalSpaceBytes() / (double) totalBytes;
            porcion.add(new CategorySlice(r.category(), r.totalSpaceBytes(), r.items().size(), fraccion));
        }
        porcion.sort(Comparator.comparingLong(CategorySlice::bytes).reversed());
        distribucion.setAll(porcion);

        // duplicados: metrica propia porque tiene su tarjeta
        ScanResult dup = buscarCategoria(Categories.DUPLICADOS);
        duplicadosArchivos.set(dup == null ? 0 : dup.items().size());
        duplicadosBytes.set(dup == null ? 0 : dup.totalSpaceBytes());

        // ranking de impacto: los mas pesados de todas las categorias juntas
        List<DetectedItem> top = origen.stream()
                .flatMap(r -> r.items().stream())
                .sorted(Comparator.comparingLong(DetectedItem::sizeBytes).reversed())
                .limit(TOP_IMPACTO)
                .toList();
        long mayor = top.isEmpty() ? 0 : top.get(0).sizeBytes();
        impacto.setAll(top.stream()
                .map(i -> new ImpactEntry(i.displayName(), i.path(), i.sizeBytes(),
                        mayor == 0 ? 0 : i.sizeBytes() / (double) mayor))
                .toList());

        // sugerencias ordenadas por prioridad, que es como se muestran
        List<SelectableItem> filas = new ArrayList<>();
        for (ScanResult r : origen) {
            for (DetectedItem item : r.itemsByPriority()) {
                filas.add(new SelectableItem(item, r.category()));
            }
        }
        filas.sort(Comparator.comparingInt(SelectableItem::getScore).reversed());
        sugerencias.setAll(filas);

        sugerenciasPendientes.set(filas.size());
        altaPrioridad.set((int) filas.stream()
                .filter(f -> HeatScale.porScore(f.getScore()) == HeatScale.ALTA)
                .count());
    }

    private ScanResult buscarCategoria(String categoria) {
        return origen.stream().filter(r -> categoria.equals(r.category())).findFirst().orElse(null);
    }

    // ---- eventos que llegan desde las vistas ----

    // Un escaneo termino: reemplaza los resultados y marca la hora.
    public void registrarEscaneo(List<ScanResult> resultados) {
        ultimoEscaneo.set(LocalDateTime.now());
        origen.setAll(resultados); // dispara recalcular()
    }

    // El usuario mando archivos a la papelera: dejan de estar detectados y suman a liberado.
    public void registrarBorrado(Collection<Path> borradas, long bytesLiberados) {
        espacioLiberado.set(espacioLiberado.get() + bytesLiberados);
        archivosLiberados.set(archivosLiberados.get() + borradas.size());
        quitarRutas(borradas);
    }

    // El usuario aplico un plan de organizacion: los archivos cambiaron de lugar,
    // asi que las rutas viejas que teniamos detectadas ya no valen.
    public void registrarMovimiento(Collection<Path> movidas) {
        archivosOrganizados.set(archivosOrganizados.get() + movidas.size());
        quitarRutas(movidas);
    }

    // Saca esas rutas de todos los ScanResult reconstruyendolos (los records no se tocan).
    private void quitarRutas(Collection<Path> rutas) {
        if (rutas == null || rutas.isEmpty()) return;
        Set<Path> fuera = new HashSet<>(rutas);

        List<ScanResult> nuevos = new ArrayList<>();
        boolean cambio = false;
        for (ScanResult r : origen) {
            List<DetectedItem> quedan = r.items().stream()
                    .filter(i -> !fuera.contains(i.path()))
                    .toList();
            if (quedan.size() != r.items().size()) cambio = true;
            nuevos.add(ScanResult.of(r.category(), quedan));
        }
        if (cambio) origen.setAll(nuevos); // dispara recalcular()
    }

    // ---- lo que consumen las vistas ----

    public ObservableList<CategorySlice> distribucion() { return distribucion; }
    public ObservableList<ImpactEntry> impacto() { return impacto; }
    public ObservableList<SelectableItem> sugerencias() { return sugerencias; }

    public LongProperty espacioDetectadoProperty() { return espacioDetectado; }
    public IntegerProperty archivosDetectadosProperty() { return archivosDetectados; }
    public LongProperty espacioLiberadoProperty() { return espacioLiberado; }
    public IntegerProperty archivosLiberadosProperty() { return archivosLiberados; }
    public LongProperty duplicadosBytesProperty() { return duplicadosBytes; }
    public IntegerProperty duplicadosArchivosProperty() { return duplicadosArchivos; }
    public IntegerProperty sugerenciasPendientesProperty() { return sugerenciasPendientes; }
    public IntegerProperty altaPrioridadProperty() { return altaPrioridad; }
    public IntegerProperty archivosOrganizadosProperty() { return archivosOrganizados; }
    public ObjectProperty<LocalDateTime> ultimoEscaneoProperty() { return ultimoEscaneo; }

    public boolean sinDatos() {
        return origen.isEmpty();
    }
}
