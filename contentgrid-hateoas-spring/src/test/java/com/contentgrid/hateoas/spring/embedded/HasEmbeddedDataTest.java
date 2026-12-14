package com.contentgrid.hateoas.spring.embedded;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import lombok.Builder;
import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.core.ResolvableType;
import org.springframework.hateoas.CollectionModel;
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
        var collectionA = CollectionModel.of(List.of(new EmbeddedARepresentationModel(), new EmbeddedARepresentationModel()));
        var collectionB = CollectionModel.of(List.of(new EmbeddedBRepresentationModel()));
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

    @Test
    void getEmbeddedData_noRepresentationModel() {
        var object = new HasEmbeddedData() {};
        assertThatThrownBy(object::getEmbeddeds)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Classes implementing %s must also extend %s", HasEmbeddedData.class, RepresentationModel.class);

    }
}