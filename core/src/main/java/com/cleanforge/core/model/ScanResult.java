package com.cleanforge.core.model;

import java.util.List;

// Resultado de un escaneo: items encontrados + espacio total detectado
public record ScanResult(String category, List<DetectedItem> items, long totalSpaceBytes) {

    public ScanResult {
        items = List.copyOf(items);
    }

    // constructor de conveniencia: suma el espacio a partir de los items
    public static ScanResult of(String category, List<DetectedItem> items) {
        long total = items.stream().mapToLong(DetectedItem::sizeBytes).sum();
        return new ScanResult(category, items, total);
    }

    public static ScanResult empty(String category) {
        return new ScanResult(category, List.of(), 0L);
    }

    // items ordenados por score descendente, que es como los queremos mostrar
    public List<DetectedItem> itemsByPriority() {
        return items.stream()
                .sorted((a, b) -> Integer.compare(b.suggestionScore(), a.suggestionScore()))
                .toList();
    }
}
