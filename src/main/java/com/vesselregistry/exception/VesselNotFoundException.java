package com.vesselregistry.exception;

import com.vesselregistry.domain.ImoNumber;
import java.util.Objects;

/**
 * Unchecked exception thrown when a referenced vessel cannot be found in the registry.
 */
public class VesselNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient ImoNumber imoNumber;

    public VesselNotFoundException(ImoNumber imoNumber) {
        this(imoNumber, "Vessel not found for " + Objects.requireNonNull(imoNumber, "imoNumber must not be null"));
    }

    public VesselNotFoundException(ImoNumber imoNumber, String message) {
        super(message);
        this.imoNumber = Objects.requireNonNull(imoNumber, "imoNumber must not be null");
    }

    public ImoNumber getImoNumber() {
        return imoNumber;
    }
}
