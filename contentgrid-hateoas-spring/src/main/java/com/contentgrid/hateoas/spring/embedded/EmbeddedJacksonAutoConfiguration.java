package com.contentgrid.hateoas.spring.embedded;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.util.function.UnaryOperator;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.hateoas.mediatype.MediaTypeConfigurationCustomizer;
import org.springframework.hateoas.mediatype.hal.HalConfiguration;
import org.springframework.hateoas.mediatype.hal.forms.HalFormsConfiguration;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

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
        }

        /**
         * Inlines the embedded data into the representation model, instead of rendering an {@code embeddeds} property
         */
        interface HasEmbeddedDataUnwrapMixin {

            @JsonUnwrapped
            Embedded getEmbeddeds();
        }
    }
}
