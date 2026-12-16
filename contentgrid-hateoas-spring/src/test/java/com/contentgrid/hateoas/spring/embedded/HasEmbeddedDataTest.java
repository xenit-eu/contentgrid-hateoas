package com.contentgrid.hateoas.spring.embedded;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.contentgrid.hateoas.spring.server.TypedCollectionModel;
import java.util.List;
import lombok.Builder;
import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.core.ResolvableType;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.RepresentationModel;

class HasEmbeddedDataTest {

    @RequiredArgsConstructor
    @Builder
    private static class RootRepresentationModel extends RepresentationModel<RootRepresentationModel> implements
            HasEmbeddedData {
        private final CollectionModel<EmbeddedARepresentationModel> collectionOfAs;

        @Getter
        private final CollectionModel<EmbeddedBRepresentationModel> collectionOfBs;

        private final EmbeddedCRepresentationModel singleC;

        public EmbeddedECollectionModel getECollection() {
            return new EmbeddedECollectionModel(List.of(new EmbeddedERepresentationModel()));
        }
    }

    private static class EmbeddedARepresentationModel extends RepresentationModel<EmbeddedARepresentationModel> {
    }

    private static class EmbeddedBRepresentationModel extends RepresentationModel<EmbeddedBRepresentationModel> {
    }

    private static class EmbeddedCRepresentationModel extends RepresentationModel<EmbeddedCRepresentationModel> {
    }

    private static class EmbeddedDRepresentationModel extends RepresentationModel<EmbeddedDRepresentationModel> {
    }

    private static class EmbeddedERepresentationModel extends RepresentationModel<EmbeddedERepresentationModel> {

    }

    private static class EmbeddedECollectionModel extends CollectionModel<EmbeddedERepresentationModel> {
        EmbeddedECollectionModel(@NonNull Iterable<EmbeddedERepresentationModel> items) {
            super(items, List.of(), ResolvableType.forClass(EmbeddedERepresentationModel.class));
        }
    }

    @Test
    void getEmbeddedData() {
        var collectionA = TypedCollectionModel.of(List.of(new EmbeddedARepresentationModel(), new EmbeddedARepresentationModel()), EmbeddedARepresentationModel.class);
        var collectionB = TypedCollectionModel.of(List.of(new EmbeddedBRepresentationModel()), EmbeddedBRepresentationModel.class);
        var singleC = new EmbeddedCRepresentationModel();

        var root = RootRepresentationModel.builder()
                .collectionOfAs(collectionA)
                .collectionOfBs(collectionB)
                .singleC(singleC)
                .build();

        var embeddeds = root.getEmbeddeds();

        assertThat(embeddeds.getCollection(EmbeddedARepresentationModel.class)).isEqualTo(collectionA);
        assertThat(embeddeds.getCollection(EmbeddedBRepresentationModel.class)).isEqualTo(collectionB);
        assertThat(embeddeds.getItem(EmbeddedCRepresentationModel.class)).isEqualTo(singleC);
        assertThat(embeddeds.getCollection(EmbeddedERepresentationModel.class)).size().isEqualTo(1);
        assertThat(embeddeds.getItem(EmbeddedDRepresentationModel.class)).isNull();
        assertThat(embeddeds.getItem(RootRepresentationModel.class)).isNull();
    }

    private static class EmbeddedBaseRepresentationModel extends RepresentationModel<EmbeddedBaseRepresentationModel> {
    }

    private static class EmbeddedSubARepresentationModel extends EmbeddedBaseRepresentationModel {
    }

    private static class EmbeddedSubBRepresentationModel extends EmbeddedBaseRepresentationModel {
    }

    @RequiredArgsConstructor
    private static class BaseTypedFieldModel extends RepresentationModel<BaseTypedFieldModel> implements HasEmbeddedData {
        private final CollectionModel<EmbeddedBaseRepresentationModel> items;
    }

    @RequiredArgsConstructor
    private static class BaseTypedGetterModel extends RepresentationModel<BaseTypedGetterModel> implements HasEmbeddedData {
        private final List<EmbeddedBaseRepresentationModel> items;

        public CollectionModel<EmbeddedBaseRepresentationModel> getItems() {
            return CollectionModel.of(items);
        }
    }

    /**
     * When the collection is declared with a base class, but only a single subclass is present in the collection,
     * the collection must still be registered with the declared base class (and not with the subclass).
     */
    @Test
    void getEmbeddedData_fieldWithSingleSubclass_usesDeclaredBaseType() {
        List<EmbeddedBaseRepresentationModel> items = List.of(new EmbeddedSubARepresentationModel(), new EmbeddedSubARepresentationModel());

        var embeddeds = new BaseTypedFieldModel(CollectionModel.of(items)).getEmbeddeds();

        assertThat(embeddeds.getCollection(EmbeddedBaseRepresentationModel.class))
                .isEqualTo(TypedCollectionModel.of(items, EmbeddedBaseRepresentationModel.class));
    }

    @Test
    void getEmbeddedData_getterWithSingleSubclass_usesDeclaredBaseType() {
        List<EmbeddedBaseRepresentationModel> items = List.of(new EmbeddedSubARepresentationModel());

        var embeddeds = new BaseTypedGetterModel(items).getEmbeddeds();

        assertThat(embeddeds.getCollection(EmbeddedBaseRepresentationModel.class))
                .isEqualTo(TypedCollectionModel.of(items, EmbeddedBaseRepresentationModel.class));
    }

    @Test
    void getEmbeddedData_fieldWithMultipleSubclasses_usesDeclaredBaseType() {
        List<EmbeddedBaseRepresentationModel> items = List.of(new EmbeddedSubARepresentationModel(), new EmbeddedSubBRepresentationModel());

        var embeddeds = new BaseTypedFieldModel(CollectionModel.of(items)).getEmbeddeds();

        assertThat(embeddeds.getCollection(EmbeddedBaseRepresentationModel.class))
                .isEqualTo(TypedCollectionModel.of(items, EmbeddedBaseRepresentationModel.class));
    }

    /**
     * Generic getter in a parent class, where the generic type is only specialized in the child class
     */
    @RequiredArgsConstructor
    private static abstract class GenericParentModel<E extends RepresentationModel<E>>
            extends RepresentationModel<GenericParentModel<E>> implements HasEmbeddedData {
        private final List<E> items;

        public CollectionModel<E> getItems() {
            return CollectionModel.of(items);
        }
    }

    private static class SpecializedChildModel extends GenericParentModel<EmbeddedBaseRepresentationModel> {
        SpecializedChildModel(List<EmbeddedBaseRepresentationModel> items) {
            super(items);
        }
    }

    /**
     * The item type of an inherited getter must be resolved against the concrete model class,
     * instead of only against the declaring (parent) class.
     */
    @Test
    void getEmbeddedData_inheritedGenericGetter_resolvesTypeAgainstConcreteClass() {
        List<EmbeddedBaseRepresentationModel> items = List.of(new EmbeddedSubARepresentationModel(), new EmbeddedSubARepresentationModel());

        var embeddeds = new SpecializedChildModel(items).getEmbeddeds();

        assertThat(embeddeds.getCollection(EmbeddedBaseRepresentationModel.class))
                .isEqualTo(TypedCollectionModel.of(items, EmbeddedBaseRepresentationModel.class));
    }

    @RequiredArgsConstructor
    private static class UntypedFieldModel extends RepresentationModel<UntypedFieldModel> implements HasEmbeddedData {
        private final RepresentationModel<?> items;
    }

    @RequiredArgsConstructor
    private static class UntypedGetterModel extends RepresentationModel<UntypedGetterModel> implements HasEmbeddedData {
        private final List<EmbeddedBaseRepresentationModel> items;

        public RepresentationModel<?> getItems() {
            return TypedCollectionModel.of(items, EmbeddedBaseRepresentationModel.class);
        }
    }

    /**
     * When the declared type has no collection item type (e.g. {@code RepresentationModel<?>}),
     * the type information of the {@link TypedCollectionModel} itself must be kept.
     */
    @Test
    void getEmbeddedData_untypedField_keepsTypedCollectionModelType() {
        List<EmbeddedBaseRepresentationModel> items = List.of(new EmbeddedSubARepresentationModel(), new EmbeddedSubARepresentationModel());
        var collection = TypedCollectionModel.of(items, EmbeddedBaseRepresentationModel.class);

        var embeddeds = new UntypedFieldModel(collection).getEmbeddeds();

        assertThat(embeddeds.getCollection(EmbeddedBaseRepresentationModel.class)).isEqualTo(collection);
    }

    @Test
    void getEmbeddedData_untypedGetter_keepsTypedCollectionModelType() {
        List<EmbeddedBaseRepresentationModel> items = List.of(new EmbeddedSubARepresentationModel());

        var embeddeds = new UntypedGetterModel(items).getEmbeddeds();

        assertThat(embeddeds.getCollection(EmbeddedBaseRepresentationModel.class))
                .isEqualTo(TypedCollectionModel.of(items, EmbeddedBaseRepresentationModel.class));
    }

    @Test
    void getEmbeddedData_noRepresentationModel() {
        var object = new HasEmbeddedData() {};
        assertThatThrownBy(object::getEmbeddeds)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Classes implementing %s must also extend %s", HasEmbeddedData.class, RepresentationModel.class);

    }

    /**
     * Static members can not be invoked with the model as receiver, and methods with parameters are not getters
     */
    @RequiredArgsConstructor
    private static class StaticAndParameterizedMembersModel extends RepresentationModel<StaticAndParameterizedMembersModel>
            implements HasEmbeddedData {

        static final EmbeddedARepresentationModel STATIC_A = new EmbeddedARepresentationModel();

        private final EmbeddedCRepresentationModel singleC;

        public static EmbeddedBRepresentationModel staticB() {
            return new EmbeddedBRepresentationModel();
        }

        public EmbeddedDRepresentationModel withD(EmbeddedDRepresentationModel d) {
            return d;
        }
    }

    @Test
    void getEmbeddedData_ignoresStaticAndParameterizedMembers() {
        var singleC = new EmbeddedCRepresentationModel();
        var embeddeds = new StaticAndParameterizedMembersModel(singleC).getEmbeddeds();

        assertThat(embeddeds.getItem(EmbeddedCRepresentationModel.class)).isSameAs(singleC);
        assertThat(embeddeds.getItem(EmbeddedARepresentationModel.class)).isNull();
        assertThat(embeddeds.getItem(EmbeddedBRepresentationModel.class)).isNull();
        assertThat(embeddeds.getItem(EmbeddedDRepresentationModel.class)).isNull();
    }

    /**
     * Computed getters that return a new collection on every invocation
     */
    private static class ComputedBaseModel extends RepresentationModel<ComputedBaseModel> implements HasEmbeddedData {

        public CollectionModel<EmbeddedARepresentationModel> getAs() {
            return CollectionModel.of(List.of(new EmbeddedARepresentationModel()));
        }

        public RepresentationModel<?> getC() {
            return new EmbeddedCRepresentationModel();
        }
    }

    private interface ProvidesBs {

        default CollectionModel<EmbeddedBRepresentationModel> getBs() {
            return CollectionModel.of(List.of(new EmbeddedBRepresentationModel()));
        }
    }

    private static class ComputedOverridingModel extends ComputedBaseModel implements ProvidesBs {

        @Override
        public CollectionModel<EmbeddedARepresentationModel> getAs() {
            return CollectionModel.of(List.of(new EmbeddedARepresentationModel(), new EmbeddedARepresentationModel()));
        }

        @Override
        public CollectionModel<EmbeddedBRepresentationModel> getBs() {
            return CollectionModel.of(List.of(new EmbeddedBRepresentationModel(), new EmbeddedBRepresentationModel()));
        }

        // Covariant return type
        @Override
        public EmbeddedCRepresentationModel getC() {
            return new EmbeddedCRepresentationModel();
        }
    }

    @Test
    void getEmbeddedData_overriddenMethodsAreOnlyInvokedOnce() {
        var embeddeds = new ComputedOverridingModel().getEmbeddeds();

        assertThat(embeddeds.getCollection(EmbeddedARepresentationModel.class)).hasSize(2);
        assertThat(embeddeds.getCollection(EmbeddedBRepresentationModel.class)).hasSize(2);
        assertThat(embeddeds.getItem(EmbeddedCRepresentationModel.class)).isNotNull();
    }

    /**
     * Overrides methods of {@link RepresentationModel} with a covariant return type, so they are declared on the subclass
     */
    private static class OverridingRepresentationModelMethodsModel
            extends RepresentationModel<OverridingRepresentationModelMethodsModel> implements HasEmbeddedData {

        @Override
        public OverridingRepresentationModelMethodsModel removeLinks() {
            return super.removeLinks();
        }
    }

    @Test
    void getEmbeddedData_ignoresOverriddenRepresentationModelMethods() {
        var model = new OverridingRepresentationModelMethodsModel();
        model.add(Link.of("/self"));

        var embeddeds = model.getEmbeddeds();

        assertThat(embeddeds.getItem(OverridingRepresentationModelMethodsModel.class)).isNull();
        assertThat(model.getLinks()).containsExactly(Link.of("/self"));
    }

    private static class OuterModel extends RepresentationModel<OuterModel> {

        private final String name = "outer";

        /**
         * Non-static inner class, which has a synthetic {@code this$0} field referring to the enclosing {@link OuterModel}
         */
        private class InnerModel extends RepresentationModel<InnerModel> implements HasEmbeddedData {

            private String outerName() {
                // Make sure the compiler can not leave out the reference to the outer instance
                return name;
            }
        }
    }

    @Test
    void getEmbeddedData_ignoresSyntheticFields() {
        var inner = new OuterModel().new InnerModel();
        // Sanity check: the outer reference is really present
        assertThat(OuterModel.InnerModel.class.getDeclaredFields())
                .anySatisfy(field -> {
                    assertThat(field.isSynthetic()).isTrue();
                    assertThat(field.getType()).isEqualTo(OuterModel.class);
                });
        assertThat(inner.outerName()).isEqualTo("outer");

        assertThat(inner.getEmbeddeds().getItem(OuterModel.class)).isNull();
    }

    private static class CollectionWithEmbeddedData extends CollectionModel<EmbeddedARepresentationModel>
            implements HasEmbeddedData {

        private final EmbeddedCRepresentationModel extra = new EmbeddedCRepresentationModel();

        CollectionWithEmbeddedData() {
            super(List.of(new EmbeddedARepresentationModel()), List.of(), null);
        }
    }

    @Test
    void getEmbeddedData_collectionModelIsRejected() {
        var model = new CollectionWithEmbeddedData();

        assertThatThrownBy(model::getEmbeddeds)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Parent of Embedded can not be a CollectionModel");
    }

    /**
     * A parent model that holds representation models in private fields (without getters) and in a public getter
     */
    @RequiredArgsConstructor
    private static class ParentModel<T extends ParentModel<T>> extends RepresentationModel<T> implements HasEmbeddedData {

        private final CollectionModel<EmbeddedARepresentationModel> parentAs;

        @Getter
        private final EmbeddedBRepresentationModel parentB;

        public EmbeddedERepresentationModel getParentE() {
            return new EmbeddedERepresentationModel();
        }
    }

    private static class ChildModel extends ParentModel<ChildModel> {

        private final EmbeddedCRepresentationModel childC;

        @Getter
        private final EmbeddedDRepresentationModel childD;

        ChildModel(CollectionModel<EmbeddedARepresentationModel> parentAs, EmbeddedBRepresentationModel parentB,
                EmbeddedCRepresentationModel childC, EmbeddedDRepresentationModel childD) {
            super(parentAs, parentB);
            this.childC = childC;
            this.childD = childD;
        }
    }

    @Test
    void getEmbeddedData_inheritedFromParentModel() {
        var parentAs = TypedCollectionModel.of(List.of(new EmbeddedARepresentationModel()), EmbeddedARepresentationModel.class);
        var parentB = new EmbeddedBRepresentationModel();
        var childC = new EmbeddedCRepresentationModel();
        var childD = new EmbeddedDRepresentationModel();

        var embeddeds = new ChildModel(parentAs, parentB, childC, childD).getEmbeddeds();

        // Members declared on the child
        assertThat(embeddeds.getItem(EmbeddedCRepresentationModel.class)).isSameAs(childC);
        assertThat(embeddeds.getItem(EmbeddedDRepresentationModel.class)).isSameAs(childD);
        // Members declared on the parent
        assertThat(embeddeds.getCollection(EmbeddedARepresentationModel.class)).isEmpty(); // Not present: private field from parent is not taken
        assertThat(embeddeds.getItem(EmbeddedBRepresentationModel.class)).isSameAs(parentB); // Present: public getter from parent is taken
        assertThat(embeddeds.getItem(EmbeddedERepresentationModel.class)).isNotNull(); // Present: public getter from parent is taken
    }

    /**
     * A child model of a plain representation model that does not implement {@link HasEmbeddedData} itself
     */
    private static class PlainParentModel extends RepresentationModel<PlainParentModel> {

        private final EmbeddedARepresentationModel parentA = new EmbeddedARepresentationModel();

        EmbeddedARepresentationModel parentA() {
            return parentA;
        }
    }

    private static class HasEmbeddedDataChildModel extends PlainParentModel implements HasEmbeddedData {

        private final EmbeddedBRepresentationModel childB = new EmbeddedBRepresentationModel();
    }

    @Test
    void getEmbeddedData_childOfPlainRepresentationModel() {
        var model = new HasEmbeddedDataChildModel();

        var embeddeds = model.getEmbeddeds();

        assertThat(embeddeds.getItem(EmbeddedBRepresentationModel.class)).isSameAs(model.childB);
        assertThat(embeddeds.getItem(EmbeddedARepresentationModel.class)).isNull(); // Not present: private field and package-private method on parent
    }
}
