package rein.honami.compat;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import org.bukkit.plugin.java.PluginClassTransformer;

/**
 * Entry point discovered by {@code PluginClassLoader} through {@link java.util.ServiceLoader}.
 */
public final class HonamiPluginClassTransformer implements PluginClassTransformer {

    private final Map<ClassLoader, WeakReference<PluginJarInfo>> jars = Collections
            .synchronizedMap(new WeakHashMap<ClassLoader, WeakReference<PluginJarInfo>>());

    @Override
    public byte[] transform(String className, byte[] classBytes, ClassLoader classLoader) throws Exception {
        PluginJarInfo info = null;

        synchronized (jars) {
            WeakReference<PluginJarInfo> reference = jars.get(classLoader);
            if (reference != null) {
                info = reference.get();
            }
            if (info == null) {
                info = PluginJarInfo.create(classLoader);
                jars.put(classLoader, new WeakReference<PluginJarInfo>(info));
            }
        }

        return LegacyClassDowngrader.downgrade(className, classBytes, classLoader, info);
    }
}
