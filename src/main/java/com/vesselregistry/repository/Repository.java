package com.vesselregistry.repository;

import java.util.List;
import java.util.Optional;

/**
 * Generic persistence contract for domain entities keyed by an identifier.
 *
 * @param <T>  the entity type
 * @param <ID> the identifier type
 */
public interface Repository<T, ID> {

    /**
     * Persists the given entity, inserting it if new or replacing the existing entry with the same ID.
     *
     * @param entity the entity to save (must not be {@code null})
     * @return the saved entity
     */
    T save(T entity);

    /**
     * Finds an entity by its identifier.
     *
     * @param id the identifier to look up (must not be {@code null})
     * @return an {@link Optional} containing the entity if present, or empty otherwise
     */
    Optional<T> findById(ID id);

    /**
     * Returns an unmodifiable snapshot of all stored entities.
     *
     * @return all entities currently in the repository
     */
    List<T> findAll();

    /**
     * Returns whether an entity with the given identifier exists.
     *
     * @param id the identifier to check (must not be {@code null})
     * @return {@code true} if present, {@code false} otherwise
     */
    boolean existsById(ID id);

    /**
     * Removes the entity with the given identifier if present.
     *
     * @param id the identifier of the entity to delete (must not be {@code null})
     * @return {@code true} if an entity was removed, {@code false} otherwise
     */
    boolean deleteById(ID id);

    /**
     * Returns the number of entities stored in the repository.
     *
     * @return entity count
     */
    long count();
}
