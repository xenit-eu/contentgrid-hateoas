package com.contentgrid.hateoas.spring.embedded;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Member;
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

    @SneakyThrows(IllegalAccessException.class)
    private Stream<Accessor<?>> getAccessors(Class<? extends RepresentationModel> type) {
        // The private lookup ensures all handles are resolved as if they were accessed by the RepresentationModel class itself
        var lookup = MethodHandles.privateLookupIn(type, MethodHandles.lookup());

        return Stream.concat(
                Arrays.stream(type.getDeclaredFields())
                        .flatMap(f -> unreflect(lookup, f).stream())  // Gain access to all the fields that our context class can access
                        .map(Accessor::new),
                Arrays.stream(type.getMethods())
                        .flatMap(m -> unreflect(lookup, m).stream()) // Gain access to all the methods that our context class can access
                        .distinct()
                        .map(Accessor::new)
        );
    }

    private static Optional<MethodHandle> unreflect(MethodHandles.Lookup lookup, Field field) {
        if (!isAllowed(field)) {
            return Optional.empty();
        }
        try {
            return Optional.of(lookup.unreflectGetter(field));
        } catch (IllegalAccessException e) {
            return Optional.empty();
        }
    }

    private static Optional<MethodHandle> unreflect(MethodHandles.Lookup lookup, Method method) {
        if (!isAllowed(method)) {
            return Optional.empty();
        }

        if (method.getParameterCount() != 0) {
            // Only getter functions without any parameters are supported
            return Optional.empty();
        }

        try {
            // Exclude methods from RepresentationModel, even when they are overridden by a subclass
            RepresentationModel.class.getMethod(method.getName(), method.getParameterTypes());
            return Optional.empty();
        } catch (NoSuchMethodException ignored) {
            // Model-specific methods remain candidates for embedding.
        }

        try {
            return Optional.of(lookup.unreflect(method));
        } catch (IllegalAccessException e) {
            return Optional.empty();
        }
    }

    private boolean isAllowed(Member member) {
        if (Modifier.isStatic(member.getModifiers())) {
            return false;
        }

        if (member.isSynthetic()) {
            // Don't touch compiler-generated class members
            return false;
        }

        return true;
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
