package org.bukkit.plugin.java;

/**
 * Optional bridge used by {@link PluginClassLoader} when a plugin contains
 * classes compiled for a newer Java release than the server is running on.
 *
 * <p>Honami installs an implementation at runtime. There is intentionally no
 * hard dependency from the API module on ASM or on the server implementation,
 * so the API jar stays usable on its own.</p>
 */
public interface PluginClassTransformer {

    /**
     * Transforms one plugin class file into a form the current JVM can load.
     *
     * @param className binary class name (for example {@code com.example.Foo})
     * @param classBytes original class file bytes
     * @param classLoader the plugin class loader requesting the class
     * @return transformed bytes, or {@code null} when this class cannot be
     *         translated
     * @throws Exception when the class uses a feature that cannot be
     *         translated
     */
    byte[] transform(String className, byte[] classBytes, ClassLoader classLoader) throws Exception;
}
