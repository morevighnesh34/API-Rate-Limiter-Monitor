package com.ratelimiter.util;

import com.ratelimiter.model.TrafficLog;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public final class TrafficLogAnalytics {

    private TrafficLogAnalytics() {
    }

    public static <T extends TrafficLog> long countMatching(
            List<? extends T> logs,
            Predicate<? super T> predicate) {
        if (logs == null || predicate == null) {
            return 0L;
        }
        return logs.stream()
                .filter(Objects::nonNull)
                .map(log -> (T) log)
                .filter(predicate)
                .count();
    }

    public static <T extends TrafficLog> List<T> filterMatching(
            List<? extends T> logs,
            Predicate<? super T> predicate) {
        if (logs == null || predicate == null) {
            return List.of();
        }
        return logs.stream()
                .filter(Objects::nonNull)
                .map(log -> (T) log)
                .filter(predicate)
                .toList();
    }

    public static <T extends TrafficLog> List<T> sortNewestFirst(List<? extends T> logs) {
        if (logs == null) {
            return List.of();
        }
        Comparator<T> newestFirst = Comparator.comparing(
                (T log) -> log.getCreatedAt(),
                Comparator.nullsLast(Comparator.reverseOrder())
        );
        return logs.stream()
                .filter(Objects::nonNull)
                .map(log -> (T) log)
                .sorted(newestFirst)
                .toList();
    }

    public static <T extends TrafficLog> Map<String, Long> countByStatus(List<? extends T> logs) {
        if (logs == null) {
            return Map.of();
        }
        return logs.stream()
                .filter(Objects::nonNull)
                .map(log -> (T) log)
                .filter(log -> log.getStatus() != null && !log.getStatus().isBlank())
                .collect(Collectors.groupingBy(
                        log -> log.getStatus().trim().toUpperCase(Locale.ROOT),
                        TreeMap::new,
                        Collectors.counting()
                ));
    }

    public static <T extends TrafficLog> Map<String, Long> countByEndpoint(List<? extends T> logs) {
        if (logs == null) {
            return Map.of();
        }
        return logs.stream()
                .filter(Objects::nonNull)
                .map(log -> (T) log)
                .filter(log -> log.getEndpoint() != null && !log.getEndpoint().isBlank())
                .collect(Collectors.groupingBy(
                        log -> log.getEndpoint().trim(),
                        TreeMap::new,
                        Collectors.counting()
                ));
    }
}