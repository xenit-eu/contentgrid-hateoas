package com.contentgrid.hateoas.spring.embedded;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.contentgrid.hateoas.spring.server.TypedCollectionModel;
import java.util.List;
import lombok.NonNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.ResolvableType;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.PagedModel;
import org.springframework.hateoas.RepresentationModel;

class EmbeddedImplTest {

    private static class RootRepresentationModel extends RepresentationModel<RootRepresentationModel> {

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

    private static class EmbeddedBaseRepresentationModel extends RepresentationModel<EmbeddedBaseRepresentationModel> {
    }

    private static class EmbeddedSubARepresentationModel extends EmbeddedBaseRepresentationModel {
    }

    private static class EmbeddedSubBRepresentationModel extends EmbeddedBaseRepresentationModel {
    }

    private static class EmbeddedECollectionModel extends CollectionModel<EmbeddedERepresentationModel> {
        EmbeddedECollectionModel(@NonNull Iterable<EmbeddedERepresentationModel> items) {
            super(items, List.of(), ResolvableType.forClass(EmbeddedERepresentationModel.class));
        }

    }

    @ParameterizedTest
    @ValueSource(booleans =  {true, false})
    void createAndAddCollectionModel(boolean omitCollections) {
        var root = new RootRepresentationModel();

        var collectionA = TypedCollectionModel.of(List.of(new EmbeddedARepresentationModel(), new EmbeddedARepresentationModel()), EmbeddedARepresentationModel.class);
        var collectionB = TypedCollectionModel.of(List.of(new EmbeddedBRepresentationModel()), EmbeddedBRepresentationModel.class);
        var collectionD = TypedCollectionModel.empty(EmbeddedDRepresentationModel.class);
        var collectionE = new EmbeddedECollectionModel(List.of());

        var embedded = Embedded.in(root, omitCollections)
                .add(collectionA)
                .add(collectionB)
                .add((RepresentationModel) collectionD)
                .add(collectionE)
                .build();

        assertThat(embedded.getCollection(EmbeddedARepresentationModel.class)).isEqualTo(collectionA);
        assertThat(embedded.getCollection(EmbeddedBRepresentationModel.class)).isEqualTo(collectionB);
        assertThat(embedded.getCollection(EmbeddedCRepresentationModel.class))
                .isInstanceOfSatisfying(TypedCollectionModel.class, cm -> {
                    var expectedType = ResolvableType.forClassWithGenerics(TypedCollectionModel.class, ResolvableType.forClassWithGenerics(EmbeddedCRepresentationModel.class, new Class[0]));
                    assertThat(expectedType.equalsType(cm.getResolvableType()))
                            .withFailMessage("Expected type %s to equal %s", expectedType, cm.getResolvableType())
                            .isTrue();
                })
                .isEmpty();
        assertThat(embedded.getCollection(EmbeddedDRepresentationModel.class)).isEqualTo(collectionD);
        assertThat(embedded.getCollection(EmbeddedERepresentationModel.class))
                .isNotInstanceOf(EmbeddedECollectionModel.class) // The collection model is unwrapped
                .isEmpty();

        assertThatThrownBy(() -> embedded.getItem(EmbeddedARepresentationModel.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Type %s is not present as an item", EmbeddedARepresentationModel.class);

        assertThat(embedded.getItem(EmbeddedCRepresentationModel.class))
                .isNull();
    }

    @ParameterizedTest
    @ValueSource(booleans =  {true, false})
    void createAndAddRawCollection(boolean omitCollections) {
        var root = new RootRepresentationModel();

        var collectionA = List.of(new EmbeddedARepresentationModel(), new EmbeddedARepresentationModel());
        var collectionB = List.of(new EmbeddedBRepresentationModel());
        var collectionD = List.<EmbeddedDRepresentationModel>of();

        var embedded = Embedded.in(root, omitCollections)
                .add(collectionA, EmbeddedARepresentationModel.class)
                .add(collectionB, EmbeddedBRepresentationModel.class)
                .add(collectionD, EmbeddedDRepresentationModel.class)
                .build();

        assertThat(embedded.getCollection(EmbeddedARepresentationModel.class)).isEqualTo(TypedCollectionModel.of(collectionA, EmbeddedARepresentationModel.class));
        assertThat(embedded.getCollection(EmbeddedBRepresentationModel.class)).isEqualTo(TypedCollectionModel.of(collectionB, EmbeddedBRepresentationModel.class));
        assertThat(embedded.getCollection(EmbeddedCRepresentationModel.class))
                .isInstanceOfSatisfying(TypedCollectionModel.class, cm -> {
                    var expectedType = ResolvableType.forClassWithGenerics(TypedCollectionModel.class, ResolvableType.forClassWithGenerics(EmbeddedCRepresentationModel.class, new Class[0]));
                    assertThat(expectedType.equalsType(cm.getResolvableType()))
                            .withFailMessage("Expected type %s to equal %s", expectedType, cm.getResolvableType())
                            .isTrue();
                })
                .isEmpty();
        assertThat(embedded.getCollection(EmbeddedDRepresentationModel.class)).isEqualTo(TypedCollectionModel.empty(EmbeddedDRepresentationModel.class));

        assertThatThrownBy(() -> embedded.getItem(EmbeddedARepresentationModel.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Type %s is not present as an item", EmbeddedARepresentationModel.class);

        assertThat(embedded.getItem(EmbeddedCRepresentationModel.class))
                .isNull();
    }

    /**
     * When the collection is declared with a base class, but only a single subclass is present in the collection,
     * the collection must still be registered with the base class (and not with the subclass).
     */
    @ParameterizedTest
    @ValueSource(booleans =  {true, false})
    void collectionOfSingleSubclass_usesDeclaredBaseType(boolean omitCollections) {
        var root = new RootRepresentationModel();

        List<EmbeddedBaseRepresentationModel> items = List.of(new EmbeddedSubARepresentationModel(), new EmbeddedSubARepresentationModel());

        var fromRawCollection = Embedded.in(root, omitCollections)
                .add(items, EmbeddedBaseRepresentationModel.class)
                .build();

        assertThat(fromRawCollection.getCollection(EmbeddedBaseRepresentationModel.class))
                .isEqualTo(TypedCollectionModel.of(items, EmbeddedBaseRepresentationModel.class));

        var fromTypedCollectionModel = Embedded.in(root, omitCollections)
                .add(TypedCollectionModel.of(items, EmbeddedBaseRepresentationModel.class))
                .build();

        assertThat(fromTypedCollectionModel.getCollection(EmbeddedBaseRepresentationModel.class))
                .isEqualTo(TypedCollectionModel.of(items, EmbeddedBaseRepresentationModel.class));
    }

    @ParameterizedTest
    @ValueSource(booleans =  {true, false})
    void collectionOfMultipleSubclasses_usesDeclaredBaseType(boolean omitCollections) {
        var root = new RootRepresentationModel();

        List<EmbeddedBaseRepresentationModel> items = List.of(new EmbeddedSubARepresentationModel(), new EmbeddedSubBRepresentationModel());

        var embedded = Embedded.in(root, omitCollections)
                .add(items, EmbeddedBaseRepresentationModel.class)
                .build();

        assertThat(embedded.getCollection(EmbeddedBaseRepresentationModel.class))
                .isEqualTo(TypedCollectionModel.of(items, EmbeddedBaseRepresentationModel.class));
    }

    @Test
    void createAndAddItems() {
        var root = new RootRepresentationModel();

        var itemA = new EmbeddedARepresentationModel();
        var itemB = new EmbeddedBRepresentationModel();

        var embedded = Embedded.in(root)
                .add(itemA)
                .add(itemB)
                .add(null)
                .add((EmbeddedDRepresentationModel)null)
                .build();

        assertThat(embedded.getItem(EmbeddedARepresentationModel.class)).isEqualTo(itemA);
        assertThat(embedded.getItem(EmbeddedBRepresentationModel.class)).isEqualTo(itemB);
        assertThat(embedded.getItem(EmbeddedCRepresentationModel.class)).isNull();

        assertThatThrownBy(() -> embedded.getCollection(EmbeddedARepresentationModel.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Type %s is not present as a collection", EmbeddedARepresentationModel.class);

        assertThat(embedded.getCollection(EmbeddedCRepresentationModel.class)).isEmpty();
    }

    @Test
    void addDuplicate() {
        var root = new RootRepresentationModel();
        var builder = Embedded.in(root)
                .add(new EmbeddedARepresentationModel());

        assertThatThrownBy(() -> builder.add(new EmbeddedARepresentationModel()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Only a single collection or item of %s can be added", EmbeddedARepresentationModel.class);

        assertThatThrownBy(() -> builder.add(List.of(new EmbeddedARepresentationModel()), EmbeddedARepresentationModel.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Only a single collection or item of %s can be added", EmbeddedARepresentationModel.class);

        assertThatThrownBy(() -> builder.add(CollectionModel.of(List.of(new EmbeddedARepresentationModel()))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Only a single collection or item of %s can be added", EmbeddedARepresentationModel.class);
    }

    @Test
    void parentCanNotBeCollectionModel() {
        assertThatThrownBy(() -> Embedded.in(CollectionModel.empty(EmbeddedARepresentationModel.class)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Parent of Embedded can not be a CollectionModel");

        assertThatThrownBy(() -> Embedded.in(PagedModel.empty(EmbeddedARepresentationModel.class)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Parent of Embedded can not be a CollectionModel");

        assertThatThrownBy(() -> Embedded.in(new EmbeddedECollectionModel(List.of())))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Parent of Embedded can not be a CollectionModel");
    }

}
