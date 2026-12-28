package com.vesselregistry.io;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Thrown when a fleet CSV fails structural, field-level, or cross-record validation.
 */
public class CsvValidationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final ArrayList<String> errors;

    public CsvValidationException(List<String> errors) {
        super(formatMessage(errors));
        this.errors = errors == null ? new ArrayList<>() : new ArrayList<>(errors);
    }

    public List<String> getErrors() {
        return Collections.unmodifiableList(errors);
    }

    private static String formatMessage(List<String> errors) {
        if (errors == null || errors.isEmpty()) {
            return "CSV validation failed";
        }
        return "CSV validation failed with %d error(s): %s"
                .formatted(errors.size(), String.join("; ", errors));
    }
}
