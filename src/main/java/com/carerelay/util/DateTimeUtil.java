package com.carerelay.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public final class DateTimeUtil {
    public static final DateTimeFormatter ISO_DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    public static final DateTimeFormatter DISPLAY_DATE_TIME = DateTimeFormatter.ofPattern("MMM d, yyyy 'at' h:mm a");
    public static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("h:mm a");
    public static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("MMM d, yyyy");
    public static final DateTimeFormatter DISPLAY_DATE_DOW = DateTimeFormatter.ofPattern("MMM d (EEE)");

    private DateTimeUtil() {
    }

    public static String nowIso() {
        return LocalDateTime.now().format(ISO_DATE_TIME);
    }

    public static LocalDate today() {
        return LocalDate.now();
    }

    public static String formatIso(LocalDateTime dt) {
        return dt == null ? "" : dt.format(ISO_DATE_TIME);
    }

    public static LocalDateTime parseIsoDateTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim(), ISO_DATE_TIME);
        } catch (DateTimeParseException ex) {
            try {
                return LocalDateTime.parse(value.trim());
            } catch (DateTimeParseException ignored) {
                return null;
            }
        }
    }

    public static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    public static String formatDisplayDateTime(String iso) {
        LocalDateTime dt = parseIsoDateTime(iso);
        return dt == null ? (iso == null ? "" : iso) : dt.format(DISPLAY_DATE_TIME);
    }

    public static String formatDisplayTime(String iso) {
        LocalDateTime dt = parseIsoDateTime(iso);
        return dt == null ? "" : dt.format(DISPLAY_TIME);
    }

    public static String formatDisplayDate(String iso) {
        LocalDateTime dt = parseIsoDateTime(iso);
        if (dt != null) {
            return dt.format(DISPLAY_DATE);
        }
        LocalDate d = parseDate(iso);
        return d == null ? (iso == null ? "" : iso) : d.format(DISPLAY_DATE);
    }

    public static String formatDisplayDate(LocalDate date) {
        return date == null ? "No date" : date.format(DISPLAY_DATE);
    }

    public static String formatDisplayDateDow(LocalDate date) {
        return date == null ? "No date" : date.format(DISPLAY_DATE_DOW);
    }

    public static boolean isToday(String iso) {
        LocalDateTime dt = parseIsoDateTime(iso);
        return dt != null && dt.toLocalDate().equals(LocalDate.now());
    }

    public static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(fieldName + " is required.");
        }
        return value.trim();
    }

    public static String safeTrim(String value) {
        return value == null ? "" : value.trim();
    }
}
