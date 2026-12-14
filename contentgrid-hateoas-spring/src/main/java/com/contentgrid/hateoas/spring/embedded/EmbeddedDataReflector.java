package com.contentgrid.hateoas.spring.embedded;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import lombok.NonNull;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;
import org.springframework.hateoas.RepresentationModel;

/**
 * Reflective access helper for {@link HasEmbeddedData}
 */
@UtilityClass
class EmbeddedDataReflector {

    record Accessor<T>(@NonNull MethodHandle handle) {

        public <U> Optional<Accessor<U>> asAssignableTo(Class<U> type) {
            if (isAssignableTo(type)) {
                return Optional.of((Accessor<U>)this);
            }
            return Optional.empty();
        }

        public boolean isAssignableTo(@NonNull Class<?> type) {
            return type.isAssignableFrom(handle.type().returnType());
        }

        @SneakyThrows
        public T get(RepresentationModel<?> model) {
            return (T)handle.invoke(model);
        }
    }

    private Stream<Class<?>> superClasses(Class<?> type) {
        return Stream.iterate(type, Objects::nonNull, Class::getSuperclass);
    }

    private Stream<Class<?>> superClassesAndInterfaces(Class<?> type) {
        return superClasses(type)
                .flatMap(t -> Stream.concat(
                        Stream.of(t),
                        Arrays.stream(t.getInterfaces())
                                .flatMap(EmbeddedDataReflector::superClassesAndInterfaces)
                ))
                .distinct(); // Make sure we don't accidentally hold duplicate interfaces
    }

    @SneakyThrows(IllegalAccessException.class)
    private Stream<Accessor<?>> getAccessors(Class<? extends RepresentationModel> type) {
        // The private lookup ensures all handles are resolved as if they were accessed by the RepresentationModel class itself
        var lookup = MethodHandles.privateLookupIn(type, MethodHandles.lookup());

        return Stream.concat(
                superClasses(type) // Fields are only present in classes, not interfaces. So we only need to read the parent classes (not their interfaces)
                        .flatMap(t -> Arrays.stream(t.getDeclaredFields()))
                        .flatMap(f -> unreflect(lookup, f).stream())  // Gain access to all the fields that our context class can access
                        .map(Accessor::new),
                superClassesAndInterfaces(type) // Methods are present in both classes and interfaces, so we need to read all of them
                        .flatMap(t -> Arrays.stream(t.getDeclaredMethods()))
                        .flatMap(m -> unreflect(lookup, m).stream()) // Gain access to all the methods that our context class can access
                        .distinct()
                        .map(Accessor::new)
        );
    }

    private static Optional<MethodHandle> unreflect(MethodHandles.Lookup lookup, Field field) {
        if (Modifier.isStatic(field.getModifiers())) {
            return Optional.empty();
        }
        try {
            return Optional.of(lookup.unreflectGetter(field));
        } catch (IllegalAccessException e) {
            return Optional.empty();
        }
    }

    private static Optional<MethodHandle> unreflect(MethodHandles.Lookup lookup, Method method) {
        if (Modifier.isStatic(method.getModifiers())) {
            return Optional.empty();
        }

        if (method.isSynthetic()) {
            // Don't touch compiler-generated methods
            return Optional.empty();
        }

        if (method.getParameterCount() != 0) {
            return Optional.empty();
        }

        if(method.getDeclaringClass() == RepresentationModel.class || method.getDeclaringClass() == Object.class) {
            // Exclude e.g. RepresentationModel#removeLinks(), which returns `this` and mutates the model
            return Optional.empty();
        }

        try {
            return Optional.of(lookup.unreflect(method));
        } catch (IllegalAccessException e) {
            return Optional.empty();
        }
    }

    private static final Map<Class<? extends RepresentationModel>, List<Accessor<RepresentationModel>>> RM_HANDLES_CACHE = new ConcurrentHashMap<>();

    /**
     * Obtain access to all fields & methods with a {@link RepresentationModel}
     * <p>
     * Reflective access is cached, so the expensive lookups only happen once for every {@code type}.
     * @param type The representation model to introspect
     * @return A list of accessors that result in {@link RepresentationModel}s
     */
    private List<Accessor<RepresentationModel>> getRepresentationModelAccessors(Class<? extends RepresentationModel> type) {
        return RM_HANDLES_CACHE.computeIfAbsent(type, t -> getAccessors(t)
                .flatMap(a -> a.asAssignableTo(RepresentationModel.class).stream())
                .toList());
    }

    /**
     * Obtain all {@link RepresentationModel}s that are referenced by a {@link RepresentationModel}
     * @param representationModel The representation model to introspect
     * @return A stream of all referenced {@link RepresentationModel}s that are a candidate for embedding
     */
    Stream<RepresentationModel<?>> getRepresentationModels(@NonNull RepresentationModel<?> representationModel) {
        var accessors = getRepresentationModelAccessors(representationModel.getClass());
        // The same object can be reachable through both a field and its getter; only return it once.
        // Deduplicate on identity: RepresentationModel#equals() compares links, so distinct models would collapse.
        var seen = Collections.newSetFromMap(new IdentityHashMap<RepresentationModel<?>, Boolean>(accessors.size()));
        return accessors.stream()
                .<RepresentationModel<?>>map(a -> a.get(representationModel))
                .filter(Objects::nonNull) // Null objects are never added to the embedded anyways
                .filter(seen::add);
    }

}
