package com.contentgrid.hateoas.spring.embedded;

import com.contentgrid.hateoas.spring.annotations.PublicApi;
import java.util.Collection;
import lombok.NonNull;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.RepresentationModel;

/**
 * Helper for constructing multiple {@code _embedded} items in a HAL {@link RepresentationModel}
 */
@PublicApi
public sealed interface EmbeddedBuilder permits EmbeddedImpl {

    /**
     * Creates a new helper for embedding in the parent representation model
     * <p>
     * By default, empty collections are omitted, and no empty list will be added.
     * @param parent The parent representation model that the collections will be embedded in
     * @return A new helper
     */
    static EmbeddedBuilder in(@NonNull RepresentationModel<?> parent) {
        return in(parent, true);
    }

    /**
     * Creates a new helper for embedding in the parent representation model
     * @param parent The parent representation model that the collections will be embedded in
     * @param omitEmptyCollections Whether to always omit empty collections
     * @return A new helper
     */
    static EmbeddedBuilder in(@NonNull RepresentationModel<?> parent, boolean omitEmptyCollections) {
        return new EmbeddedImpl(parent, omitEmptyCollections);
    }

    /**
     * Add a new embedded collection of representation models
     *
     * @param items The collection of items to embed
     * @param fallbackType Optionally, the type of the items in the collection for deriving the link relation in case
     * the collection is empty. If omitted and the collection is empty; no empty embedded list will be added
     * @return The helper, for chaining
     */
    default <T extends RepresentationModel<?>> EmbeddedBuilder add(@NonNull Collection<T> items, Class<T> fallbackType) {
        var cm = CollectionModel.of(items);
        if (items.isEmpty() && fallbackType != null) {
            cm = cm.withFallbackType(fallbackType);
        }
        return add(cm);
    }

    /**
     * Add a new embedded collection
     *
     * @param collectionModel The collection model to embed. The fallback type of the collection will be used in case it
     * is empty. If no fallback type is present; no empty embedded list will be added
     * @return The helper, for chaining
     */
    EmbeddedBuilder add(CollectionModel<?> collectionModel);

    /**
     * Add a new embedded item
     * <p>
     * If the embedded item is a {@link CollectionModel}, then {@link #add(CollectionModel)} will be used to add all items of the collection
     *
     * @param representationModel The item model to embed. It will be omitted when {@code null}
     * @return The helper, for chaining
     */
    EmbeddedBuilder add(RepresentationModel<?> representationModel);

    /**
     * @return The finished embedded object
     */
    Embedded build();
}
