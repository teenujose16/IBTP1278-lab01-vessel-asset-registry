package com.vesselregistry.exception;

/**
 * Checked exception thrown when an IMO ship identification number fails format
 * or weighted check-digit validation.
 */
public class InvalidImoNumberException extends Exception {

    private static final long serialVersionUID = 1L;

    private final String invalidValue;

    public InvalidImoNumberException(String invalidValue, String message) {
        super(message);
        this.invalidValue = invalidValue;
    }

    public InvalidImoNumberException(String invalidValue, String message, Throwable cause) {
        super(message, cause);
        this.invalidValue = invalidValue;
    }

    public String getInvalidValue() {
        return invalidValue;
    }
}
