package com.contentgrid.hateoas.spring.embedded;

import com.contentgrid.hateoas.spring.annotations.PublicApi;
import org.springframework.hateoas.RepresentationModel;

/**
 * Automatically adds all embedded {@link RepresentationModel} and {@link org.springframework.hateoas.CollectionModel} of the implementing class in a {@link Embedded}
 * <p>
 * By implementing this interface on a class that extends {@link RepresentationModel}, all locally-defined fields and all public getter methods that contain a {@link RepresentationModel} (including {@link org.springframework.hateoas.CollectionModel}) will
 * automatically be added to the {@link Embedded} helper object, which will turn into a HAL {@code _embedded} field.
 */
@PublicApi
public interface HasEmbeddedData {

    default Embedded getEmbeddeds() {
        if (!(this instanceof RepresentationModel<?> representationModel)) {
            throw new IllegalStateException("Classes implementing %s must also extend %s".formatted(HasEmbeddedData.class, RepresentationModel.class));
        }
        var builder = Embedded.in(representationModel);
        EmbeddedDataReflector.getRepresentationModels(representationModel)
                .forEach(builder::add);

        return builder.build();
    }
}
