package com.contentgrid.hateoas.spring.server;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;
import org.springframework.core.ResolvableType;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.Links;

/**
 * Helper for {@link CollectionModel} that always keeps the configured item type, also when the collection only contains items of one subtype
 * <p>
 * The spring-hateoas {@link CollectionModel} no longer uses its "fallback type" as an item type as soon as there is content,
 * instead falling back to the common ancestor class of all content items.
 * <p>
 * This is a problem when relying on the item type to determine the embedded link relation type, as it may vary based on which subclasses exactly are present in the content.
 * @param <T>
 */
@EqualsAndHashCode(onlyExplicitlyIncluded = true, callSuper = false)
@ToString(onlyExplicitlyIncluded = true)
public class TypedCollectionModel<T> extends CollectionModel<T> {
    @NonNull
    @ToString.Include(rank = 1)
    private final ResolvableType itemType;

    private TypedCollectionModel(
            @NonNull Iterable<T> content,
            @NonNull Iterable<Link> links,
            @NonNull ResolvableType fallbackType
    ) {
        super(content, links, fallbackType);
        itemType = fallbackType;
    }

    public static <T> TypedCollectionModel<T> empty(Class<T> itemType, Class<?>... generics) {
        return empty(ResolvableType.forClassWithGenerics(itemType, generics));
    }

    public static <T> TypedCollectionModel<T> empty(ResolvableType itemType) {
        return of(List.of(), itemType);
    }

    public static <T> TypedCollectionModel<T> of(Iterable<T> content, Class<T> itemType, Class<?>... generics) {
        return of(content, ResolvableType.forClassWithGenerics(itemType, generics));
    }

    public static <T> TypedCollectionModel<T> of(Iterable<T> content, ResolvableType itemType) {
        return new TypedCollectionModel<>(content, List.of(), itemType);
    }

    /**
     * Creates a new {@link TypedCollectionModel}, based on the contents of an existing collection model
     * @param collectionModel The collection model to upgrade to a {@link TypedCollectionModel}
     */
    public static <T> TypedCollectionModel<T> of(@NonNull CollectionModel<T> collectionModel) {
        if (collectionModel instanceof TypedCollectionModel<?> typedCollectionModel) {
            return (TypedCollectionModel<T>) typedCollectionModel;
        }
        return new TypedCollectionModel<>(
                collectionModel.getContent(),
                collectionModel.getLinks(),
                collectionModel.getResolvableType()
                        .as(CollectionModel.class)
                        .getGeneric(0)
        );
    }

    @Override
    public CollectionModel<T> withFallbackType(@NonNull ResolvableType itemType) {
        return new TypedCollectionModel<>(
                getContent(),
                getLinks(),
                itemType
        );
    }

    @Override
    @EqualsAndHashCode.Include(rank = 3)
    public ResolvableType getResolvableType() {
        return ResolvableType.forClassWithGenerics(getClass(), itemType);
    }

    @Override
    @ToString.Include(rank = 3, name = "content")
    public Collection<T> getContent() {
        return super.getContent();
    }

    /**
     * {@link CollectionModel#getContent()} returns an unmodifiable view, which only has identity equality.
     * Copy into a list, so the actual items are compared.
     */
    @EqualsAndHashCode.Include(rank = 1)
    private List<T> contentForEquality() {
        return new ArrayList<>(getContent());
    }

    @Override
    @EqualsAndHashCode.Include(rank = 2)
    @ToString.Include(rank = 2, name = "links")
    public Links getLinks() {
        return super.getLinks();
    }
}
