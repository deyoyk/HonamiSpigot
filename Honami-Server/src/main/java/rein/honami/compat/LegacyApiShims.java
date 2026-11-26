package rein.honami.compat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Serializable;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BinaryOperator;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import java.util.stream.Collector;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Java 8 implementations of the Java 9+ methods that plugins commonly use.
 * The bytecode translator rewrites calls to these helpers when it has to run a
 * newer plugin on a Java 8 JVM.
 */
public final class LegacyApiShims {

    private static final OutputStream NULL_OUTPUT_STREAM = new OutputStream() {
        @Override
        public void write(int b) {
        }

        @Override
        public void write(byte[] b, int off, int len) {
        }
    };

    private LegacyApiShims() {
    }

    /* ------------------------------------------------------------ List */

    public static final class ListShim {

    public static <E> List<E> of() {
        return Collections.emptyList();
    }

    public static <E> List<E> of(E e1) {
        return listOf(e1);
    }

    public static <E> List<E> of(E e1, E e2) {
        return listOf(e1, e2);
    }

    public static <E> List<E> of(E e1, E e2, E e3) {
        return listOf(e1, e2, e3);
    }

    public static <E> List<E> of(E e1, E e2, E e3, E e4) {
        return listOf(e1, e2, e3, e4);
    }

    public static <E> List<E> of(E e1, E e2, E e3, E e4, E e5) {
        return listOf(e1, e2, e3, e4, e5);
    }

    public static <E> List<E> of(E e1, E e2, E e3, E e4, E e5, E e6) {
        return listOf(e1, e2, e3, e4, e5, e6);
    }

    public static <E> List<E> of(E e1, E e2, E e3, E e4, E e5, E e6, E e7) {
        return listOf(e1, e2, e3, e4, e5, e6, e7);
    }

    public static <E> List<E> of(E e1, E e2, E e3, E e4, E e5, E e6, E e7, E e8) {
        return listOf(e1, e2, e3, e4, e5, e6, e7, e8);
    }

    public static <E> List<E> of(E e1, E e2, E e3, E e4, E e5, E e6, E e7, E e8, E e9) {
        return listOf(e1, e2, e3, e4, e5, e6, e7, e8, e9);
    }

    public static <E> List<E> of(E e1, E e2, E e3, E e4, E e5, E e6, E e7, E e8, E e9, E e10) {
        return listOf(e1, e2, e3, e4, e5, e6, e7, e8, e9, e10);
    }

    public static <E> List<E> of(E... elements) {
        return listOf((Object[]) elements);
    }

    public static <E> List<E> copyOf(Collection<? extends E> collection) {
        Objects.requireNonNull(collection, "collection");
        List<E> copy = new ArrayList<E>(collection.size());
        for (E element : collection) {
            copy.add(Objects.requireNonNull(element, "element"));
        }
        return Collections.unmodifiableList(copy);
    }

    @SuppressWarnings("unchecked")
    private static <E> List<E> listOf(Object... elements) {
        if (elements.length == 0) {
            return Collections.emptyList();
        }
        List<E> list = new ArrayList<E>(elements.length);
        for (Object element : elements) {
            list.add((E) Objects.requireNonNull(element, "element"));
        }
        return Collections.unmodifiableList(list);
    }

    }

    /* ------------------------------------------------------------- Set */

    public static final class SetShim {

    public static <E> Set<E> of() {
        return Collections.emptySet();
    }

    public static <E> Set<E> of(E e1) {
        return setOf(e1);
    }

    public static <E> Set<E> of(E e1, E e2) {
        return setOf(e1, e2);
    }

    public static <E> Set<E> of(E e1, E e2, E e3) {
        return setOf(e1, e2, e3);
    }

    public static <E> Set<E> of(E e1, E e2, E e3, E e4) {
        return setOf(e1, e2, e3, e4);
    }

    public static <E> Set<E> of(E e1, E e2, E e3, E e4, E e5) {
        return setOf(e1, e2, e3, e4, e5);
    }

    public static <E> Set<E> of(E e1, E e2, E e3, E e4, E e5, E e6) {
        return setOf(e1, e2, e3, e4, e5, e6);
    }

    public static <E> Set<E> of(E e1, E e2, E e3, E e4, E e5, E e6, E e7) {
        return setOf(e1, e2, e3, e4, e5, e6, e7);
    }

    public static <E> Set<E> of(E e1, E e2, E e3, E e4, E e5, E e6, E e7, E e8) {
        return setOf(e1, e2, e3, e4, e5, e6, e7, e8);
    }

    public static <E> Set<E> of(E e1, E e2, E e3, E e4, E e5, E e6, E e7, E e8, E e9) {
        return setOf(e1, e2, e3, e4, e5, e6, e7, e8, e9);
    }

    public static <E> Set<E> of(E e1, E e2, E e3, E e4, E e5, E e6, E e7, E e8, E e9, E e10) {
        return setOf(e1, e2, e3, e4, e5, e6, e7, e8, e9, e10);
    }

    public static <E> Set<E> of(E... elements) {
        return setOf((Object[]) elements);
    }

    public static <E> Set<E> copyOf(Collection<? extends E> collection) {
        Objects.requireNonNull(collection, "collection");
        LinkedHashSet<E> copy = new LinkedHashSet<E>(Math.max(1, collection.size()));
        for (E element : collection) {
            copy.add(Objects.requireNonNull(element, "element"));
        }
        return Collections.unmodifiableSet(copy);
    }

    @SuppressWarnings("unchecked")
    private static <E> Set<E> setOf(Object... elements) {
        if (elements.length == 0) {
            return Collections.emptySet();
        }
        LinkedHashSet<E> set = new LinkedHashSet<E>(Math.max(1, elements.length));
        for (Object element : elements) {
            if (!set.add((E) Objects.requireNonNull(element, "element"))) {
                throw new IllegalArgumentException("duplicate element: " + element);
            }
        }
        return Collections.unmodifiableSet(set);
    }

    }

    /* ------------------------------------------------------------- Map */

    public static final class MapShim {

    public static <K, V> Map<K, V> of() {
        return Collections.emptyMap();
    }

    public static <K, V> Map<K, V> of(K k1, V v1) {
        return mapOf(k1, v1);
    }

    public static <K, V> Map<K, V> of(K k1, V v1, K k2, V v2) {
        return mapOf(k1, v1, k2, v2);
    }

    public static <K, V> Map<K, V> of(K k1, V v1, K k2, V v2, K k3, V v3) {
        return mapOf(k1, v1, k2, v2, k3, v3);
    }

    public static <K, V> Map<K, V> of(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4) {
        return mapOf(k1, v1, k2, v2, k3, v3, k4, v4);
    }

    public static <K, V> Map<K, V> of(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5) {
        return mapOf(k1, v1, k2, v2, k3, v3, k4, v4, k5, v5);
    }

    public static <K, V> Map<K, V> of(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5,
            K k6, V v6) {
        return mapOf(k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k6, v6);
    }

    public static <K, V> Map<K, V> of(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5,
            K k6, V v6, K k7, V v7) {
        return mapOf(k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k6, v6, k7, v7);
    }

    public static <K, V> Map<K, V> of(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5,
            K k6, V v6, K k7, V v7, K k8, V v8) {
        return mapOf(k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k6, v6, k7, v7, k8, v8);
    }

    public static <K, V> Map<K, V> of(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5,
            K k6, V v6, K k7, V v7, K k8, V v8, K k9, V v9) {
        return mapOf(k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k6, v6, k7, v7, k8, v8, k9, v9);
    }

    public static <K, V> Map<K, V> of(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5,
            K k6, V v6, K k7, V v7, K k8, V v8, K k9, V v9, K k10, V v10) {
        return mapOf(k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k6, v6, k7, v7, k8, v8, k9, v9, k10, v10);
    }

    public static <K, V> Map<K, V> ofEntries(Map.Entry<? extends K, ? extends V>... entries) {
        Objects.requireNonNull(entries, "entries");
        LinkedHashMap<K, V> map = new LinkedHashMap<K, V>(Math.max(1, entries.length));
        for (Map.Entry<? extends K, ? extends V> entry : entries) {
            Objects.requireNonNull(entry, "entry");
            putUnique(map, entry.getKey(), entry.getValue());
        }
        return Collections.unmodifiableMap(map);
    }

    public static <K, V> Map.Entry<K, V> entry(K key, V value) {
        return new ImmutableEntry<K, V>(key, value);
    }

    public static <K, V> Map<K, V> copyOf(Map<? extends K, ? extends V> map) {
        Objects.requireNonNull(map, "map");
        LinkedHashMap<K, V> copy = new LinkedHashMap<K, V>(Math.max(1, map.size()));
        for (Map.Entry<? extends K, ? extends V> entry : map.entrySet()) {
            putUnique(copy, entry.getKey(), entry.getValue());
        }
        return Collections.unmodifiableMap(copy);
    }

    @SuppressWarnings("unchecked")
    private static <K, V> Map<K, V> mapOf(Object... keyValues) {
        if ((keyValues.length & 1) != 0) {
            throw new IllegalArgumentException("odd number of arguments");
        }
        LinkedHashMap<K, V> map = new LinkedHashMap<K, V>(Math.max(1, keyValues.length / 2));
        for (int i = 0; i < keyValues.length; i += 2) {
            putUnique(map, (K) keyValues[i], (V) keyValues[i + 1]);
        }
        return Collections.unmodifiableMap(map);
    }

    private static <K, V> void putUnique(Map<K, V> map, K key, V value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        if (map.containsKey(key)) {
            throw new IllegalArgumentException("duplicate key: " + key);
        }
        map.put(key, value);
    }

    private static final class ImmutableEntry<K, V> extends AbstractMap.SimpleImmutableEntry<K, V>
            implements Serializable {
        private static final long serialVersionUID = 1L;

        ImmutableEntry(K key, V value) {
            super(Objects.requireNonNull(key, "key"), Objects.requireNonNull(value, "value"));
        }

        @Override
        public V setValue(V value) {
            throw new UnsupportedOperationException();
        }
    }

    }

    /* --------------------------------------------------------- Objects */

    public static <T> T requireNonNullElse(T object, T defaultObject) {
        return object != null ? object : Objects.requireNonNull(defaultObject, "defaultObj");
    }

    public static <T> T requireNonNullElseGet(T object, Supplier<? extends T> supplier) {
        return object != null ? object : Objects.requireNonNull(supplier.get(), "supplier.get()");
    }

    public static int checkIndex(int index, int length) {
        if (index < 0 || index >= length) {
            throw new IndexOutOfBoundsException("Index " + index + " out of bounds for length " + length);
        }
        return index;
    }

    public static int checkFromToIndex(int fromIndex, int toIndex, int length) {
        if (fromIndex < 0 || fromIndex > toIndex || toIndex > length) {
            throw new IndexOutOfBoundsException(
                    "Range [" + fromIndex + ", " + toIndex + ") out of bounds for length " + length);
        }
        return fromIndex;
    }

    public static int checkFromIndexSize(int fromIndex, int size, int length) {
        if (fromIndex < 0 || size < 0 || fromIndex > length - size) {
            throw new IndexOutOfBoundsException(
                    "Range [" + fromIndex + ", " + fromIndex + " + " + size + ") out of bounds for length " + length);
        }
        return fromIndex;
    }

    /* ---------------------------------------------------------- String */

    public static boolean isBlank(String value) {
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isWhitespace(value.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    public static String strip(String value) {
        int start = 0;
        int end = value.length();
        while (start < end && Character.isWhitespace(value.charAt(start))) {
            start++;
        }
        while (end > start && Character.isWhitespace(value.charAt(end - 1))) {
            end--;
        }
        return value.substring(start, end);
    }

    public static String stripLeading(String value) {
        int start = 0;
        while (start < value.length() && Character.isWhitespace(value.charAt(start))) {
            start++;
        }
        return value.substring(start);
    }

    public static String stripTrailing(String value) {
        int end = value.length();
        while (end > 0 && Character.isWhitespace(value.charAt(end - 1))) {
            end--;
        }
        return value.substring(0, end);
    }

    public static String repeat(String value, int count) {
        if (count < 0) {
            throw new IllegalArgumentException("count is negative: " + count);
        }
        if (count == 0 || value.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder(value.length() * count);
        for (int i = 0; i < count; i++) {
            builder.append(value);
        }
        return builder.toString();
    }

    public static Stream<String> lines(String value) {
        if (value.isEmpty()) {
            return Stream.empty();
        }
        return Arrays.stream(value.split("\\R"));
    }

    /* -------------------------------------------------------- Optional */

    public static boolean optionalIsEmpty(Optional<?> optional) {
        return !optional.isPresent();
    }

    @SuppressWarnings("unchecked")
    public static void optionalIfPresentOrElse(Optional<?> optional, Consumer<Object> action,
            Runnable emptyAction) {
        if (optional.isPresent()) {
            action.accept(optional.get());
        } else {
            emptyAction.run();
        }
    }

    @SuppressWarnings("unchecked")
    public static Optional<?> optionalOr(Optional<?> optional, Supplier<? extends Optional<?>> supplier) {
        if (optional.isPresent()) {
            return optional;
        }
        return Objects.requireNonNull(supplier.get(), "supplier.get()");
    }

    public static Stream<?> optionalStream(Optional<?> optional) {
        return optional.isPresent() ? Stream.of(optional.get()) : Stream.empty();
    }

    /* ------------------------------------------------------- Streams/IO */

    public static byte[] readAllBytes(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream(Math.max(32, input.available()));
        byte[] buffer = new byte[8192];
        int read;
        while ((read = input.read(buffer)) != -1) {
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    public static byte[] readNBytes(InputStream input, int length) throws IOException {
        if (length < 0) {
            throw new IllegalArgumentException("length is negative: " + length);
        }
        if (length == 0) {
            return new byte[0];
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream(Math.min(length, 8192));
        byte[] buffer = new byte[Math.min(length, 8192)];
        int remaining = length;
        while (remaining > 0) {
            int read = input.read(buffer, 0, Math.min(buffer.length, remaining));
            if (read < 0) {
                break;
            }
            output.write(buffer, 0, read);
            remaining -= read;
        }
        return output.toByteArray();
    }

    public static int readNBytes(InputStream input, byte[] buffer, int offset, int length) throws IOException {
        if (offset < 0 || length < 0 || offset > buffer.length - length) {
            throw new IndexOutOfBoundsException(
                    "Range [" + offset + ", " + offset + " + " + length + ") out of bounds for length "
                            + buffer.length);
        }
        if (length == 0) {
            return 0;
        }
        int total = 0;
        while (total < length) {
            int read = input.read(buffer, offset + total, length - total);
            if (read < 0) {
                break;
            }
            total += read;
        }
        return total;
    }

    public static long transferTo(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[8192];
        long total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            output.write(buffer, 0, read);
            total += read;
        }
        return total;
    }

    public static OutputStream nullOutputStream() {
        return NULL_OUTPUT_STREAM;
    }

    public static List<?> streamToList(Stream<?> stream) {
        return Collections.unmodifiableList(stream.collect(Collectors.toList()));
    }

    public static String readString(Path path) throws IOException {
        return readString(path, StandardCharsets.UTF_8);
    }

    public static String readString(Path path, Charset charset) throws IOException {
        return new String(Files.readAllBytes(path), charset);
    }

    public static Path writeString(Path path, CharSequence content, OpenOption... options) throws IOException {
        return writeString(path, content, StandardCharsets.UTF_8, options);
    }

    public static Path writeString(Path path, CharSequence content, Charset charset, OpenOption... options)
            throws IOException {
        return Files.write(path, content.toString().getBytes(charset), options);
    }

    public static Object[] toArray(Collection<?> collection, IntFunction<Object[]> generator) {
        Object[] array = generator.apply(collection.size());
        return collection.toArray(array);
    }

    public static void onSpinWait() {
        Thread.yield();
    }

    /* ------------------------------------------------------ Collectors */

    public static <T> Collector<T, ?, List<T>> toUnmodifiableList() {
        return Collectors.collectingAndThen(Collectors.<T>toList(),
                list -> Collections.unmodifiableList(list));
    }

    public static <T> Collector<T, ?, Set<T>> toUnmodifiableSet() {
        return Collectors.collectingAndThen(Collectors.<T>toSet(),
                set -> Collections.unmodifiableSet(set));
    }

    public static <T, K, U> Collector<T, ?, Map<K, U>> toUnmodifiableMap(
            Function<? super T, ? extends K> keyMapper,
            Function<? super T, ? extends U> valueMapper) {
        return Collectors.collectingAndThen(Collectors.toMap(keyMapper, valueMapper),
                map -> Collections.unmodifiableMap(map));
    }

    public static <T, K, U> Collector<T, ?, Map<K, U>> toUnmodifiableMap(
            Function<? super T, ? extends K> keyMapper,
            Function<? super T, ? extends U> valueMapper,
            BinaryOperator<U> mergeFunction) {
        return Collectors.collectingAndThen(Collectors.toMap(keyMapper, valueMapper, mergeFunction),
                map -> Collections.unmodifiableMap(map));
    }

    /* -------------------------------------------------------- bytecode */

    private static final String HELPER = "rein/honami/compat/LegacyApiShims";

    /**
     * Rewrites one method call from a Java 9+ API to the matching helper.
     *
     * @return true when the instruction was changed
     */
    static boolean remap(org.objectweb.asm.tree.MethodInsnNode call) {
        String owner = call.owner;
        String name = call.name;
        String descriptor = call.desc;

        if ("java/util/List".equals(owner) && ("of".equals(name) || "copyOf".equals(name))) {
            return remapStatic(call, HELPER + "$ListShim", name, descriptor);
        }
        if ("java/util/Set".equals(owner) && ("of".equals(name) || "copyOf".equals(name))) {
            return remapStatic(call, HELPER + "$SetShim", name, descriptor);
        }
        if ("java/util/Map".equals(owner)
                && ("of".equals(name) || "ofEntries".equals(name) || "entry".equals(name)
                        || "copyOf".equals(name))) {
            return remapStatic(call, HELPER + "$MapShim", name, descriptor);
        }
        if ("java/util/Objects".equals(owner)
                && ("requireNonNullElse".equals(name) || "requireNonNullElseGet".equals(name)
                        || "checkIndex".equals(name) || "checkFromToIndex".equals(name)
                        || "checkFromIndexSize".equals(name))) {
            return remapStatic(call, name, descriptor);
        }
        if ("java/nio/file/Files".equals(owner)
                && ("readString".equals(name) || "writeString".equals(name))) {
            return remapStatic(call, name, descriptor);
        }
        if ("java/util/stream/Collectors".equals(owner)
                && ("toUnmodifiableList".equals(name) || "toUnmodifiableSet".equals(name)
                        || "toUnmodifiableMap".equals(name))) {
            return remapStatic(call, name, descriptor);
        }
        if ("java/lang/Thread".equals(owner) && "onSpinWait".equals(name) && "()V".equals(descriptor)) {
            return remapStatic(call, name, descriptor);
        }
        if ("java/nio/file/Path".equals(owner) && "of".equals(name)) {
            call.owner = "java/nio/file/Paths";
            call.name = "get";
            call.itf = false;
            return true;
        }
        if ("java/io/OutputStream".equals(owner) && "nullOutputStream".equals(name)
                && "()Ljava/io/OutputStream;".equals(descriptor)) {
            return remapStatic(call, name, descriptor);
        }
        if ("java/util/stream/Stream".equals(owner) && "toList".equals(name)
                && "()Ljava/util/List;".equals(descriptor)) {
            return remapInstance(call, "streamToList", "(Ljava/util/stream/Stream;)Ljava/util/List;");
        }

        if ("java/lang/String".equals(owner)) {
            if ("isBlank".equals(name) && "()Z".equals(descriptor)) {
                return remapInstance(call, name, "(Ljava/lang/String;)Z");
            }
            if ("strip".equals(name) && "()Ljava/lang/String;".equals(descriptor)) {
                return remapInstance(call, name, "(Ljava/lang/String;)Ljava/lang/String;");
            }
            if ("stripLeading".equals(name) && "()Ljava/lang/String;".equals(descriptor)) {
                return remapInstance(call, name, "(Ljava/lang/String;)Ljava/lang/String;");
            }
            if ("stripTrailing".equals(name) && "()Ljava/lang/String;".equals(descriptor)) {
                return remapInstance(call, name, "(Ljava/lang/String;)Ljava/lang/String;");
            }
            if ("repeat".equals(name) && "(I)Ljava/lang/String;".equals(descriptor)) {
                return remapInstance(call, name, "(Ljava/lang/String;I)Ljava/lang/String;");
            }
            if ("lines".equals(name) && "()Ljava/util/stream/Stream;".equals(descriptor)) {
                return remapInstance(call, name, "(Ljava/lang/String;)Ljava/util/stream/Stream;");
            }
        }

        if ("java/util/Optional".equals(owner)) {
            if ("isEmpty".equals(name) && "()Z".equals(descriptor)) {
                return remapInstance(call, "optionalIsEmpty", "(Ljava/util/Optional;)Z");
            }
            if ("ifPresentOrElse".equals(name)
                    && "(Ljava/util/function/Consumer;Ljava/lang/Runnable;)V".equals(descriptor)) {
                return remapInstance(call, "optionalIfPresentOrElse",
                        "(Ljava/util/Optional;Ljava/util/function/Consumer;Ljava/lang/Runnable;)V");
            }
            if ("or".equals(name) && "(Ljava/util/function/Supplier;)Ljava/util/Optional;".equals(descriptor)) {
                return remapInstance(call, "optionalOr",
                        "(Ljava/util/Optional;Ljava/util/function/Supplier;)Ljava/util/Optional;");
            }
            if ("stream".equals(name) && "()Ljava/util/stream/Stream;".equals(descriptor)) {
                return remapInstance(call, "optionalStream",
                        "(Ljava/util/Optional;)Ljava/util/stream/Stream;");
            }
        }

        if ("java/io/InputStream".equals(owner)) {
            if ("readAllBytes".equals(name) && "()[B".equals(descriptor)) {
                return remapInstance(call, name, "(Ljava/io/InputStream;)[B");
            }
            if ("readNBytes".equals(name) && "(I)[B".equals(descriptor)) {
                return remapInstance(call, name, "(Ljava/io/InputStream;I)[B");
            }
            if ("readNBytes".equals(name) && "([BII)I".equals(descriptor)) {
                return remapInstance(call, name, "(Ljava/io/InputStream;[BII)I");
            }
            if ("transferTo".equals(name) && "(Ljava/io/OutputStream;)J".equals(descriptor)) {
                return remapInstance(call, name, "(Ljava/io/InputStream;Ljava/io/OutputStream;)J");
            }
        }

        if ("java/util/Collection".equals(owner) && "toArray".equals(name)
                && "(Ljava/util/function/IntFunction;)[Ljava/lang/Object;".equals(descriptor)) {
            return remapInstance(call, "toArray",
                    "(Ljava/util/Collection;Ljava/util/function/IntFunction;)[Ljava/lang/Object;");
        }

        return false;
    }

    private static boolean remapStatic(org.objectweb.asm.tree.MethodInsnNode call, String name, String descriptor) {
        return remapStatic(call, HELPER, name, descriptor);
    }

    private static boolean remapStatic(org.objectweb.asm.tree.MethodInsnNode call, String owner, String name,
            String descriptor) {
        call.owner = owner;
        call.name = name;
        call.desc = descriptor;
        call.itf = false;
        return true;
    }

    private static boolean remapInstance(org.objectweb.asm.tree.MethodInsnNode call, String name, String descriptor) {
        call.setOpcode(org.objectweb.asm.Opcodes.INVOKESTATIC);
        call.owner = HELPER;
        call.name = name;
        call.desc = descriptor;
        call.itf = false;
        return true;
    }
}
