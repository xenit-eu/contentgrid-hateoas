package com.contentgrid.hateoas.spring.embedded;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonIncludeProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.config.EnableHypermediaSupport;
import org.springframework.hateoas.config.EnableHypermediaSupport.HypermediaType;
import org.springframework.hateoas.mediatype.MediaTypeConfigurationCustomizer;
import org.springframework.hateoas.mediatype.hal.HalConfiguration;
import org.springframework.hateoas.mediatype.hal.forms.HalFormsConfiguration;
import org.springframework.hateoas.server.core.Relation;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

class EmbeddedJacksonAutoConfigurationTest {

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EnableHypermediaSupport(type = {HypermediaType.HAL, HypermediaType.HAL_FORMS})
    static class TestApplication {

        @RestController
        static class TestController {

            @GetMapping("/root")
            RootModel root() {
                return createRoot();
            }

            @GetMapping("/empty")
            RootModel empty() {
                return new RootModel("empty", null, null);
            }

            @GetMapping("/getters")
            GettersModel getters() {
                return new GettersModel(
                        "getters",
                        CollectionModel.of(List.of(new ItemModel("a1"))),
                        new SingleModel("s")
                );
            }

            @GetMapping("/explicit-embedded")
            ExplicitEmbeddedModel explicitEmbedded() {
                return new ExplicitEmbeddedModel(new SingleModel("s"));
            }

            @GetMapping("/no-embedded")
            NoEmbeddedModel noEmbedded() {
                return new NoEmbeddedModel(new SingleModel("s"));
            }

            @GetMapping("/empty-collection/{omit}")
            EmptyCollectionModel emptyCollection(@PathVariable boolean omit) {
                return new EmptyCollectionModel(omit);
            }

            @GetMapping("/ignore-properties")
            IgnorePropertiesModel ignoreProperties() {
                return new IgnorePropertiesModel("visible", "hidden", new SingleModel("s"), new ItemModel("e"));
            }

            @GetMapping("/include-properties")
            IncludePropertiesModel includeProperties() {
                return new IncludePropertiesModel("visible", "hidden", new SingleModel("s"), new ItemModel("e"));
            }

            @GetMapping("/inherited")
            ChildModel inherited() {
                return new ChildModel(
                        "the-child",
                        CollectionModel.of(List.of(new ItemModel("a1"), new ItemModel("a2"))),
                        new SingleModel("s"),
                        new ItemModel("e")
                );
            }
        }
    }

    /**
     * User-supplied customizers that replace the mapper customizer (instead of chaining to it).
     * They rename {@code name} to {@code title}, so it is visible that they are applied.
     */
    @Configuration(proxyBeanMethods = false)
    static class UserCustomizerConfiguration {

        @Bean
        MediaTypeConfigurationCustomizer<HalConfiguration> userHalCustomizer() {
            return config -> config.withMapperBuilderCustomizer(builder -> builder.addModule(renameModule()));
        }

        @Bean
        MediaTypeConfigurationCustomizer<HalFormsConfiguration> userHalFormsCustomizer() {
            return config -> config.withMapperBuilderCustomizer(builder -> builder.addModule(renameModule()));
        }

        private static SimpleModule renameModule() {
            return new SimpleModule("rename-name")
                    .setMixInAnnotation(RootModel.class, RenameNameMixin.class);
        }

        abstract static class RenameNameMixin {

            @JsonProperty("title")
            abstract String getName();
        }
    }

    @RequiredArgsConstructor
    static class RootModel extends RepresentationModel<RootModel> implements HasEmbeddedData {

        @Getter
        private final String name;

        // Private fields without getters: only picked up by HasEmbeddedData

        private final CollectionModel<ItemModel> items;

        private final SingleModel single;
    }

    /**
     * Representation models that are exposed with getters: only rendered as a regular property when explicitly included
     */
    @RequiredArgsConstructor
    @Getter
    static class GettersModel extends RepresentationModel<GettersModel> implements HasEmbeddedData {

        private final String name;

        private final CollectionModel<ItemModel> items;

        @JsonProperty
        private final SingleModel single;
    }

    /**
     * An {@link Embedded} property without implementing {@link HasEmbeddedData}
     */
    @Getter
    static class ExplicitEmbeddedModel extends RepresentationModel<ExplicitEmbeddedModel> {

        private final SingleModel single;

        @JsonUnwrapped
        private final Embedded embedded;

        ExplicitEmbeddedModel(SingleModel single) {
            this.single = single;
            this.embedded = Embedded.in(this).add(single).build();
        }
    }

    /**
     * No {@link Embedded} property, so representation models are regular properties
     */
    @RequiredArgsConstructor
    @Getter
    static class NoEmbeddedModel extends RepresentationModel<NoEmbeddedModel> {

        private final SingleModel single;
    }

    /**
     * Embeds a typed, but empty, collection
     */
    @Getter
    static class EmptyCollectionModel extends RepresentationModel<EmptyCollectionModel> {

        @JsonUnwrapped
        private final Embedded embedded;

        EmptyCollectionModel(boolean omitEmptyCollections) {
            this.embedded = Embedded.in(this, omitEmptyCollections)
                    .add(CollectionModel.empty(ItemModel.class))
                    .build();
        }
    }

    @JsonIgnoreProperties("secret")
    @RequiredArgsConstructor
    @Getter
    static class IgnorePropertiesModel extends RepresentationModel<IgnorePropertiesModel> implements HasEmbeddedData {

        private final String name;

        private final String secret;

        private final SingleModel single;

        @JsonProperty
        private final ItemModel explicit;
    }

    @JsonIncludeProperties({"name", "explicit", "embeddeds", "links"})
    @RequiredArgsConstructor
    @Getter
    static class IncludePropertiesModel extends RepresentationModel<IncludePropertiesModel> implements HasEmbeddedData {

        private final String name;

        private final String secret;

        private final SingleModel single;

        @JsonProperty
        private final ItemModel explicit;
    }

    /**
     * Parent model with a private field and a getter that both contain representation models
     */
    static class ParentModel extends RepresentationModel<ParentModel> implements HasEmbeddedData {

        @Getter
        private final String name;

        private final CollectionModel<ItemModel> items;

        @Getter
        private final SingleModel single;

        ParentModel(String name, CollectionModel<ItemModel> items, SingleModel single) {
            this.name = name;
            this.items = items;
            this.single = single;
        }
    }

    static class ChildModel extends ParentModel {

        @Getter
        @JsonProperty
        private final ItemModel explicit;

        ChildModel(String name, CollectionModel<ItemModel> items, SingleModel single, ItemModel explicit) {
            super(name, items, single);
            this.explicit = explicit;
        }
    }

    @Relation(collectionRelation = "items")
    @RequiredArgsConstructor
    @Getter
    static class ItemModel extends RepresentationModel<ItemModel> {

        private final String id;
    }

    @Relation(itemRelation = "single")
    @RequiredArgsConstructor
    @Getter
    static class SingleModel extends RepresentationModel<SingleModel> {

        private final String id;
    }

    static RootModel createRoot() {
        var root = new RootModel(
                "the-root",
                CollectionModel.of(List.of(new ItemModel("a1"), new ItemModel("a2"))),
                new SingleModel("s")
        );
        root.add(Link.of("/root"));
        return root;
    }

    @Nested
    @SpringBootTest(classes = TestApplication.class)
    @AutoConfigureMockMvc
    class DefaultConfiguration {

        @Autowired
        MockMvc mockMvc;

        @Autowired
        JsonMapper jsonMapper;

        @ParameterizedTest
        @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, MediaTypes.HAL_FORMS_JSON_VALUE})
        void embeddedDataIsRenderedAsHalEmbedded(String mediaType) throws Exception {
            mockMvc.perform(get("/root").accept(MediaType.parseMediaType(mediaType)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("the-root"))
                    .andExpect(jsonPath("$._links.self.href").value("/root"))
                    .andExpect(jsonPath("$._embedded.items.length()").value(2))
                    .andExpect(jsonPath("$._embedded.items[0].id").value("a1"))
                    .andExpect(jsonPath("$._embedded.single.id").value("s"))
                    .andExpect(jsonPath("$.embeddeds").doesNotExist())
                    .andExpect(jsonPath("$.items").doesNotExist())
                    .andExpect(jsonPath("$.single").doesNotExist());
        }

        @Test
        void noEmbeddedData() throws Exception {
            mockMvc.perform(get("/empty").accept(MediaTypes.HAL_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("empty"))
                    .andExpect(jsonPath("$._embedded").doesNotExist())
                    .andExpect(jsonPath("$.embeddeds").doesNotExist());
        }

        @ParameterizedTest
        @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, MediaTypes.HAL_FORMS_JSON_VALUE})
        void implicitRepresentationModelPropertiesAreRemoved(String mediaType) throws Exception {
            mockMvc.perform(get("/getters").accept(MediaType.parseMediaType(mediaType)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("getters"))
                    .andExpect(jsonPath("$._embedded.items[0].id").value("a1"))
                    .andExpect(jsonPath("$._embedded.single.id").value("s"))
                    // only a getter: removed
                    .andExpect(jsonPath("$.items").doesNotExist())
                    // explicitly included with @JsonProperty: kept
                    .andExpect(jsonPath("$.single.id").value("s"));
        }

        @ParameterizedTest
        @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, MediaTypes.HAL_FORMS_JSON_VALUE})
        void representationModelPropertiesAreRemovedNextToExplicitEmbeddedProperty(String mediaType) throws Exception {
            mockMvc.perform(get("/explicit-embedded").accept(MediaType.parseMediaType(mediaType)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.single.id").value("s"))
                    .andExpect(jsonPath("$.single").doesNotExist())
                    .andExpect(jsonPath("$.embedded").doesNotExist());
        }

        @ParameterizedTest
        @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, MediaTypes.HAL_FORMS_JSON_VALUE})
        void representationModelPropertiesAreKeptWithoutEmbeddedProperty(String mediaType) throws Exception {
            mockMvc.perform(get("/no-embedded").accept(MediaType.parseMediaType(mediaType)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.single.id").value("s"))
                    .andExpect(jsonPath("$._embedded").doesNotExist());
        }

        @ParameterizedTest
        @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, MediaTypes.HAL_FORMS_JSON_VALUE})
        void emptyCollectionIsRenderedWhenNotOmitted(String mediaType) throws Exception {
            mockMvc.perform(get("/empty-collection/false").accept(MediaType.parseMediaType(mediaType)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.items").isArray())
                    .andExpect(jsonPath("$._embedded.items").isEmpty());
        }

        @ParameterizedTest
        @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, MediaTypes.HAL_FORMS_JSON_VALUE})
        void emptyCollectionIsOmitted(String mediaType) throws Exception {
            mockMvc.perform(get("/empty-collection/true").accept(MediaType.parseMediaType(mediaType)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.items").doesNotExist());
        }

        @ParameterizedTest
        @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, MediaTypes.HAL_FORMS_JSON_VALUE})
        void jsonIgnorePropertiesIsCombinedWithEmbeddedData(String mediaType) throws Exception {
            mockMvc.perform(get("/ignore-properties").accept(MediaType.parseMediaType(mediaType)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("visible"))
                    .andExpect(jsonPath("$.secret").doesNotExist())
                    .andExpect(jsonPath("$.single").doesNotExist())
                    .andExpect(jsonPath("$._embedded.single.id").value("s"))
                    // explicitly included with @JsonProperty: kept
                    .andExpect(jsonPath("$.explicit.id").value("e"));
        }

        @ParameterizedTest
        @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, MediaTypes.HAL_FORMS_JSON_VALUE})
        void jsonIncludePropertiesIsCombinedWithEmbeddedData(String mediaType) throws Exception {
            mockMvc.perform(get("/include-properties").accept(MediaType.parseMediaType(mediaType)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("visible"))
                    .andExpect(jsonPath("$.secret").doesNotExist())
                    .andExpect(jsonPath("$.single").doesNotExist())
                    .andExpect(jsonPath("$._embedded.single.id").value("s"))
                    // explicitly included with @JsonProperty: kept
                    .andExpect(jsonPath("$.explicit.id").value("e"));
        }

        @ParameterizedTest
        @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, MediaTypes.HAL_FORMS_JSON_VALUE})
        void embeddedDataOfParentModelIsRendered(String mediaType) throws Exception {
            mockMvc.perform(get("/inherited").accept(MediaType.parseMediaType(mediaType)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("the-child"))
                    // private field of the parent: not included
                    .andExpect(jsonPath("$._embedded.items").doesNotExist())
                    // getter of the parent: only in _embedded
                    .andExpect(jsonPath("$._embedded.single.id").value("s"))
                    .andExpect(jsonPath("$.single").doesNotExist())
                    // explicitly included with @JsonProperty on the child: kept, but also embedded
                    .andExpect(jsonPath("$.explicit.id").value("e"))
                    .andExpect(jsonPath("$.embeddeds").doesNotExist());
        }

        @Test
        void embeddedDataIsIgnoredByDefaultMapper() {
            var json = jsonMapper.readTree(jsonMapper.writeValueAsString(createRoot()));

            assertThat(json.propertyNames()).containsExactlyInAnyOrder("name", "links");
        }
    }

    @Nested
    @SpringBootTest(classes = {TestApplication.class, UserCustomizerConfiguration.class})
    @AutoConfigureMockMvc
    class WithUserCustomizers {

        @Autowired
        MockMvc mockMvc;

        @ParameterizedTest
        @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, MediaTypes.HAL_FORMS_JSON_VALUE})
        void userCustomizerAndEmbeddedDataAreBothApplied(String mediaType) throws Exception {
            mockMvc.perform(get("/root").accept(MediaType.parseMediaType(mediaType)))
                    .andExpect(status().isOk())
                    // user customizer applied
                    .andExpect(jsonPath("$.title").value("the-root"))
                    .andExpect(jsonPath("$.name").doesNotExist())
                    // embedded data still rendered
                    .andExpect(jsonPath("$._embedded.items.length()").value(2))
                    .andExpect(jsonPath("$._embedded.single.id").value("s"))
                    .andExpect(jsonPath("$.embeddeds").doesNotExist());
        }
    }
}
