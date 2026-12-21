package com.vesselregistry.repository;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Thread-safe, in-memory implementation of {@link Repository}.
 *
 * <p>Uses a caller-supplied {@code idExtractor} so any entity type can be stored without
 * coupling domain classes to a repository-specific base type or interface.
 *
 * @param <T>  the entity type
 * @param <ID> the identifier type
 */
public class InMemoryRepository<T, ID> implements Repository<T, ID> {

    private final Map<ID, T> store = new ConcurrentHashMap<>();
    private final Function<T, ID> idExtractor;

    public InMemoryRepository(Function<T, ID> idExtractor) {
        this.idExtractor = Objects.requireNonNull(idExtractor, "idExtractor must not be null");
    }

    @Override
    public T save(T entity) {
        Objects.requireNonNull(entity, "entity must not be null");
        ID id = Objects.requireNonNull(idExtractor.apply(entity), "extracted entity id must not be null");
        store.put(id, entity);
        return entity;
    }

    @Override
    public Optional<T> findById(ID id) {
        Objects.requireNonNull(id, "id must not be null");
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<T> findAll() {
        return List.copyOf(store.values());
    }

    @Override
    public boolean existsById(ID id) {
        Objects.requireNonNull(id, "id must not be null");
        return store.containsKey(id);
    }

    @Override
    public boolean deleteById(ID id) {
        Objects.requireNonNull(id, "id must not be null");
        return store.remove(id) != null;
    }

    @Override
    public long count() {
        return store.size();
    }
}
