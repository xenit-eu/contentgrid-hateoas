package com.contentgrid.hateoas.spring.embedded;

import com.contentgrid.hateoas.spring.annotations.PublicApi;
import lombok.NonNull;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.RepresentationModel;

/**
 * Container for all {@code _embedded} items in a {@link RepresentationModel}
 */
@PublicApi
public sealed interface Embedded permits EmbeddedImpl {

    /**
     * Creates a new {@link EmbeddedBuilder} for creating embedded items in a parent representation model
     * <p>
     * By default, empty collections are omitted, and no empty list will be added.
     * @param parent The parent representation model that the collections will be embedded in
     * @return A new builder to construct the {@link Embedded} object
     */
    static EmbeddedBuilder in(@NonNull RepresentationModel<?> parent) {
        return in(parent, true);
    }

    /**
     * Creates a new {@link EmbeddedBuilder} for creating embedded items in the parent representation model
     * @param parent The parent representation model that the collections will be embedded in
     * @param omitEmptyCollections Whether to always omit empty collections
     * @return A new builder to construct the {@link Embedded} object
     */
    static EmbeddedBuilder in(@NonNull RepresentationModel<?> parent, boolean omitEmptyCollections) {
        return new EmbeddedImpl(parent, omitEmptyCollections);
    }

    /**
     * Gets the embedded collection for a type
     * @param type The exact type to retrieve the collection of
     * @return A collection model, potentially empty if the type is not present in the embedding at all
     * @throws IllegalArgumentException if the passed type is embedded as a single item instead of a collection
     * @param <T> The representation model type inside the collection
     */
    <T extends RepresentationModel<T>> CollectionModel<T> getCollection(@NonNull Class<T> type);

    /**
     * Gets the embedded item for a type
     * @param type The exact type of the item to retrieve
     * @return The embedded representation model, or null if no item of this type is present
     * @throws IllegalArgumentException if the passed type is embedded as a collection instead of a single item
     * @param <T> The representation model
     */
    <T extends RepresentationModel<T>> T getItem(@NonNull Class<T> type);
}
