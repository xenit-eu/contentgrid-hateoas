package com.contentgrid.hateoas.spring.embedded;

import com.contentgrid.hateoas.spring.server.TypedCollectionModel;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import lombok.NonNull;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.LinkRelation;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.EmbeddedWrapper;
import org.springframework.hateoas.server.core.EmbeddedWrappers;

/**
 * Helper for constructing multiple {@code _embedded} items
 */
final class EmbeddedImpl implements Embedded, EmbeddedBuilder {

    private static final EmbeddedWrappers EW = new EmbeddedWrappers(false);

    private final RepresentationModel<?> parent;

    private final boolean omitEmptyCollections;

    private final Map<Class<? extends RepresentationModel<?>>, EmbeddedWrapper> wrappers = new LinkedHashMap<>();

    EmbeddedImpl(@NonNull RepresentationModel<?> parent, boolean omitEmptyCollections) {
        this.parent = parent;
        this.omitEmptyCollections = omitEmptyCollections;

        if (parent instanceof CollectionModel<?>) {
            // We can't place _embedded in a collection model; otherwise we would get _embedded directly inside of _embedded; which is invalid
            throw new IllegalArgumentException("Parent of Embedded can not be a CollectionModel");
        }
    }

    @Override
    public EmbeddedBuilder add(CollectionModel<?> collectionModel) {
        if (collectionModel == null) {
            return this;
        }
        var content = collectionModel.getContent();
        var resolvedType = collectionModel.getResolvableType()
                .as(CollectionModel.class) // Resolve down to the collection model, so we can determine the item type based on the generic parameter
                .getGeneric(0) // First generic parameter of CollectionModel<T> is the type
                .resolve();
        if (content.isEmpty()) {
            if (!omitEmptyCollections && resolvedType != null) {
                addNew(EW.emptyCollectionOf(resolvedType));
            }
            return this;
        }
        var embeddedWrapper = EW.wrap(content);
        if (resolvedType != null) {
            embeddedWrapper = new TypedEmbeddedWrapper(embeddedWrapper, resolvedType);
        }
        addNew(embeddedWrapper);

        return this;
    }

    private void addNew(EmbeddedWrapper wrapper) {
        var targetType = (Class<? extends RepresentationModel<?>>) wrapper.getRelTargetType().asSubclass(RepresentationModel.class);
        if (wrappers.putIfAbsent(targetType, wrapper) != null) {
            throw new IllegalArgumentException("Only a single collection or item of %s can be added".formatted(targetType));
        }
    }

    @Override
    public EmbeddedBuilder add(RepresentationModel<?> representationModel) {
        if (representationModel instanceof CollectionModel<?> collectionModel) {
            return add(collectionModel);
        }

        if (representationModel != null) {
            addNew(EW.wrap(representationModel));
        }

        return this;
    }

    @Override
    public <T extends RepresentationModel<T>> CollectionModel<T> getCollection(@NonNull Class<T> type) {
        var wrapper = wrappers.get(type);
        if (wrapper == null) {
            return TypedCollectionModel.empty(type);
        }
        if (!wrapper.isCollectionValue()) {
            throw new IllegalArgumentException("Type %s is not present as a collection".formatted(type));
        }

        return TypedCollectionModel.of((Collection<T>)wrapper.getValue(), type);
    }

    @Override
    public <T extends RepresentationModel<T>> T getItem(@NonNull Class<T> type) {
        var wrapper = wrappers.get(type);
        if (wrapper == null) {
            return null;
        }
        if (wrapper.isCollectionValue()) {
            throw new IllegalArgumentException("Type %s is not present as an item".formatted(type));
        }
        return (T)wrapper.getValue();
    }

    public Embedded build() {
        return this;
    }

    /**
     * Internal method that is called by jackson to serialize the embedded data into {@code _embedded}
     */
    @JsonUnwrapped
    @JsonProperty
    CollectionModel<?> toCollectionModel()  {
        return new DelegatingCollectionModel(parent, wrappers.values());
    }

    /**
     * {@link EmbeddedWrapper} that uses a fixed rel target type, instead of deriving it from the wrapped value
     */
    private record TypedEmbeddedWrapper(
            @NonNull EmbeddedWrapper delegate,
            @NonNull Class<?> relTargetType
    ) implements EmbeddedWrapper {

        @Override
        public Optional<LinkRelation> getRel() {
            return delegate.getRel();
        }

        @Override
        public boolean hasRel(LinkRelation rel) {
            return delegate.hasRel(rel);
        }

        @Override
        public boolean isCollectionValue() {
            return delegate.isCollectionValue();
        }

        @Override
        public Object getValue() {
            return delegate.getValue();
        }

        @Override
        public Class<?> getRelTargetType() {
            return relTargetType;
        }
    }

    private static class DelegatingCollectionModel extends CollectionModel<EmbeddedWrapper> {

        private final RepresentationModel<?> parent;

        public DelegatingCollectionModel(@NonNull RepresentationModel<?> parent, Collection<EmbeddedWrapper> wrappers) {
            super(wrappers);
            this.parent = parent;
        }

        /**
         * Overriding this to make sure that the marker link added to signal the need for curie-ing is added to the
         * outer representation model.
         * <p>
         * Copied from {@code org.springframework.hateoas.mediatype.hal.HalModelBuilder.HalRepresentationModel}
         *
         * @see <a href=https://github.com/spring-projects/spring-hateoas/commit/08bc96493e074f345566522216594df48db380a9>https://github.com/spring-projects/spring-hateoas/commit/08bc96493e074f345566522216594df48db380a9</a>
         */
        @Override
        public CollectionModel<EmbeddedWrapper> add(Link link) {
            parent.add(link);
            return this;
        }
    }

}
