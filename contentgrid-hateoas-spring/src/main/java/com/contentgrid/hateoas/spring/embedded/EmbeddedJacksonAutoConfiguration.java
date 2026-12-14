package com.contentgrid.hateoas.spring.embedded;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.mediatype.MediaTypeConfigurationCustomizer;
import org.springframework.hateoas.mediatype.hal.HalConfiguration;
import org.springframework.hateoas.mediatype.hal.forms.HalFormsConfiguration;
import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.SerializationConfig;
import tools.jackson.databind.introspect.BeanPropertyDefinition;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.BeanPropertyWriter;
import tools.jackson.databind.ser.ValueSerializerModifier;

/**
 * Configures Jackson serialization of {@link HasEmbeddedData}:
 * <ul>
 *     <li>The application {@code JsonMapper} ignores the embedded data</li>
 *     <li>The HAL and HAL-FORMS mappers render the embedded data as {@code _embedded}</li>
 * </ul>
 */
@AutoConfiguration
@ConditionalOnClass(JacksonModule.class)
public class EmbeddedJacksonAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    EmbeddedDataIgnoringJacksonModule contentgridEmbeddedDataIgnoringJacksonModule() {
        return new EmbeddedDataIgnoringJacksonModule();
    }

    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE) // must run after user-supplied customizers, so they can't accidentally override the mapperBuilderCustomizer to a version that doesn't add our module
    MediaTypeConfigurationCustomizer<HalConfiguration> contentgridHalEmbeddedDataCustomizer() {
        return config -> config.withMapperBuilderCustomizer(addingHalModule(config::customize));
    }

    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE) // must run after user-supplied customizers, so they can't accidentally override the mapperBuilderCustomizer to a version that doesn't add our module
    MediaTypeConfigurationCustomizer<HalFormsConfiguration> contentgridHalFormsEmbeddedDataCustomizer() {
        return config -> config.withMapperBuilderCustomizer(addingHalModule(config::customize));
    }

    private static UnaryOperator<JsonMapper.Builder> addingHalModule(UnaryOperator<JsonMapper.Builder> original) {
        // withMapperBuilderCustomizer replaces an existing customizer, so we first need to apply the original customizer before adding our module
        return builder -> original.apply(builder).addModule(new HalEmbeddedDataJacksonModule());
    }

    /**
     * Leaves {@link HasEmbeddedData#getEmbeddeds()} out of the serialized output, for non-HAL mappers
     */
    static class EmbeddedDataIgnoringJacksonModule extends SimpleModule {

        EmbeddedDataIgnoringJacksonModule() {
            setMixInAnnotation(HasEmbeddedData.class, HasEmbeddedDataIgnoreMixin.class);
        }

        interface HasEmbeddedDataIgnoreMixin {

            @JsonIgnore
            Embedded getEmbeddeds();
        }
    }

    /**
     * Renders {@link HasEmbeddedData#getEmbeddeds()} as {@code _embedded}, for HAL/HAL-FORMS mappers
     */
    static class HalEmbeddedDataJacksonModule extends SimpleModule {

        HalEmbeddedDataJacksonModule() {
            setMixInAnnotation(HasEmbeddedData.class, HasEmbeddedDataUnwrapMixin.class);
            setSerializerModifier(new ImplicitRepresentationModelPropertyRemover());
        }

        /**
         * Inlines the embedded data into the representation model, instead of rendering an {@code embeddeds} property
         */
        interface HasEmbeddedDataUnwrapMixin {

            @JsonUnwrapped
            Embedded getEmbeddeds();
        }

        /**
         * For objects that have an {@link Embedded} property, removes all {@link RepresentationModel} properties that
         * are not explicitly included (e.g. with {@link com.fasterxml.jackson.annotation.JsonProperty @JsonProperty}).
         * <p>
         * Those representation models are rendered in {@code _embedded} already, so by default they should not be
         * rendered a second time as a regular property.
         * <p>
         * Only the declared type of a property is checked: properties that are declared as a supertype of
         * {@link RepresentationModel} (e.g. {@link Object}) are never removed.
         */
        static class ImplicitRepresentationModelPropertyRemover extends ValueSerializerModifier {

            @Override
            public List<BeanPropertyWriter> changeProperties(SerializationConfig config,
                    BeanDescription.Supplier beanDesc, List<BeanPropertyWriter> beanProperties) {
                var hasEmbedded = beanProperties.stream()
                        .anyMatch(property -> property.getType().isTypeOrSubTypeOf(Embedded.class));

                if (!hasEmbedded) {
                    return beanProperties;
                }

                var explicitlyIncluded = beanDesc.get().findProperties().stream()
                        .filter(BeanPropertyDefinition::isExplicitlyIncluded)
                        .map(BeanPropertyDefinition::getName)
                        .collect(Collectors.toSet());

                var iterator = beanProperties.iterator();
                while(iterator.hasNext()) {
                    var property = iterator.next();
                    if (explicitlyIncluded.contains(property.getName())) {
                        continue; // Keep explicitly included properties
                    }
                    if (property.getType().isTypeOrSubTypeOf(RepresentationModel.class)) {
                        iterator.remove();
                    }
                }

                return beanProperties;
            }
        }
    }
}
