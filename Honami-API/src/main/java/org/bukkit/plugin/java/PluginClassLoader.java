package org.bukkit.plugin.java;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.security.CodeSource;
import java.security.ProtectionDomain;
import java.security.cert.Certificate;
import java.util.Enumeration;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import org.apache.commons.lang.Validate;
import org.bukkit.plugin.InvalidPluginException;
import org.bukkit.plugin.PluginDescriptionFile;

public final class PluginClassLoader extends URLClassLoader { 
	private static final int RUNTIME_CLASS_VERSION = parseRuntimeClassVersion();
	private static volatile PluginClassTransformer classTransformer;
	private static volatile boolean transformerLookupDone;

	public JavaPlugin getPlugin() {
		return plugin;
	} 

	private final JavaPluginLoader loader;
	private final Map<String, Class<?>> classes = new java.util.concurrent.ConcurrentHashMap<>(); 
	private final PluginDescriptionFile description;
	private final File dataFolder;
	private final File file;
	private final ProtectionDomain protectionDomain;
	final JavaPlugin plugin;
	private JavaPlugin pluginInit;
	private IllegalStateException pluginState;

	static {
		try {
			java.lang.reflect.Method method = ClassLoader.class.getDeclaredMethod("registerAsParallelCapable");
			if (method != null) {
				boolean oldAccessible = method.isAccessible();
				method.setAccessible(true);
				method.invoke(null);
				method.setAccessible(oldAccessible);
				org.bukkit.Bukkit.getLogger().log(java.util.logging.Level.INFO,
						"Set PluginClassLoader as parallel capable");
			}
		} catch (NoSuchMethodException ex) {
			
		} catch (Exception ex) {
			org.bukkit.Bukkit.getLogger().log(java.util.logging.Level.WARNING,
					"Error setting PluginClassLoader as parallel capable", ex);
		}
	}

	PluginClassLoader(final JavaPluginLoader loader, final ClassLoader parent, final PluginDescriptionFile description,
			final File dataFolder, final File file) throws InvalidPluginException, MalformedURLException {
		super(new URL[] { file.toURI().toURL() }, parent);
		Validate.notNull(loader, "Loader cannot be null");

		this.loader = loader;
		this.description = description;
		this.dataFolder = dataFolder;
		this.file = file;

		ProtectionDomain domain = null;
		try {
			domain = new ProtectionDomain(new CodeSource(file.toURI().toURL(), (Certificate[]) null), null, this, null);
		} catch (Exception ignored) {
		}
		this.protectionDomain = domain;

		scanJarCompatibility();

		try {
			Class<?> jarClass;
			try {
				jarClass = Class.forName(description.getMain(), true, this);
			} catch (ClassNotFoundException ex) {
				throw new InvalidPluginException("Cannot find main class `" + description.getMain() + "'"
						+ (ex.getMessage() == null ? "" : ": " + ex.getMessage()), ex);
			}

			Class<? extends JavaPlugin> pluginClass;
			try {
				pluginClass = jarClass.asSubclass(JavaPlugin.class);
			} catch (ClassCastException ex) {
				throw new InvalidPluginException(
						"main class `" + description.getMain() + "' does not extend JavaPlugin", ex);
			}

			plugin = pluginClass.getDeclaredConstructor().newInstance();
		} catch (IllegalAccessException | InvocationTargetException | NoSuchMethodException ex) {
			throw new InvalidPluginException("No public constructor", ex);
		} catch (InstantiationException ex) {
			throw new InvalidPluginException("Abnormal plugin type", ex);
		}
	}

	@Override
	protected Class<?> findClass(String name) throws ClassNotFoundException {
		return findClass(name, true);
	}

	Class<?> findClass(String name, boolean checkGlobal) throws ClassNotFoundException {
		if (name.startsWith("org.bukkit.") || name.startsWith("net.minecraft.")) {
			throw new ClassNotFoundException(name);
		}
		Class<?> result = classes.get(name);

		if (result == null) {
			if (checkGlobal) {
				result = loader.getClassByName(name);
			}

			if (result == null) {
				result = loadCompatibleClass(name);

				if (result != null) {
					loader.setClass(name, result);
				} else {
					result = super.findClass(name);

					if (result != null) {
						loader.setClass(name, result);
					}
				}
			}

			classes.put(name, result);
		}

		return result;
	}

	/**
	 * Loads a plugin class with a newer class-file version by translating it
	 * first. Returns {@code null} when the class is not in this plugin jar or
	 * its version is already supported by the running JVM.
	 */
	private Class<?> loadCompatibleClass(String name) throws ClassNotFoundException {
		URL resource = findResource(name.replace('.', '/') + ".class");
		if (resource == null) {
			return null;
		}

		int classVersion = readClassVersion(resource);
		if (classVersion == 0 || classVersion <= RUNTIME_CLASS_VERSION) {
			return null;
		}

		if (isCompatibilityDisabled()) {
			throw new ClassNotFoundException(tooNewMessage(name, classVersion));
		}

		PluginClassTransformer transformer = getTransformer();
		if (transformer == null) {
			throw new ClassNotFoundException(tooNewMessage(name, classVersion));
		}

		final byte[] bytes;
		try {
			bytes = readAllBytes(resource);
		} catch (IOException ex) {
			throw new ClassNotFoundException("Could not read class file for " + name, ex);
		}

		final byte[] transformed;
		try {
			transformed = transformer.transform(name, bytes, this);
		} catch (Throwable t) {
			throw new ClassNotFoundException(tooNewMessage(name, classVersion) + " (" + t.getMessage() + ")", t);
		}

		if (transformed == null) {
			throw new ClassNotFoundException(tooNewMessage(name, classVersion));
		}

		try {
			if (protectionDomain != null) {
				return defineClass(name, transformed, 0, transformed.length, protectionDomain);
			}
			return defineClass(name, transformed, 0, transformed.length);
		} catch (LinkageError ex) {
			throw new ClassNotFoundException("Could not define translated class " + name, ex);
		}
	}

	private void scanJarCompatibility() {
		int highestVersion = 0;
		int newerClasses = 0;

		try (JarFile jar = new JarFile(file)) {
			Enumeration<JarEntry> entries = jar.entries();
			while (entries.hasMoreElements()) {
				JarEntry entry = entries.nextElement();
				String entryName = entry.getName();

				if (!entryName.endsWith(".class") || entryName.startsWith("META-INF/")
						|| entryName.equals("module-info.class")) {
					continue;
				}

				try (InputStream in = jar.getInputStream(entry)) {
					int version = readClassVersion(in);
					if (version > highestVersion) {
						highestVersion = version;
					}
					if (version > RUNTIME_CLASS_VERSION) {
						newerClasses++;
					}
				} catch (IOException ignored) {
				}
			}
		} catch (IOException ignored) {
		}

		if (newerClasses == 0 || loader.server == null) {
			return;
		}

		String pluginName = description.getFullName();
		String requiredJava = javaVersion(highestVersion);
		String runtimeJava = javaVersion(RUNTIME_CLASS_VERSION);

		if (isCompatibilityDisabled()) {
			loader.server.getLogger().warning("Plugin " + pluginName + " contains " + newerClasses
					+ " class(es) compiled for Java " + requiredJava + " but Honami is running on Java " + runtimeJava
					+ ". Plugin compatibility is disabled; use Java " + requiredJava
					+ "+ or rebuild the plugin with --release 8.");
		} else if (getTransformer() == null) {
			loader.server.getLogger().warning("Plugin " + pluginName + " contains " + newerClasses
					+ " class(es) compiled for Java " + requiredJava + " but Honami is running on Java " + runtimeJava
					+ " and no compatibility transformer is available. Use Java " + requiredJava
					+ "+ or rebuild the plugin with --release 8.");
		} else {
			loader.server.getLogger().info("Plugin " + pluginName + " contains " + newerClasses
					+ " class(es) compiled for Java " + requiredJava + "; translating compatible classes to Java 8 bytecode.");
		}
	}

	private String tooNewMessage(String className, int classVersion) {
		return "class " + className + " was compiled for Java " + javaVersion(classVersion) + " (class file "
				+ classVersion + ") but Honami is running on Java " + javaVersion(RUNTIME_CLASS_VERSION)
				+ "; run Honami on Java " + javaVersion(classVersion) + "+ or rebuild the plugin with --release 8";
	}

	private static boolean isCompatibilityDisabled() {
		String mode = System.getProperty("honami.plugin-compatibility", "auto");
		return "off".equalsIgnoreCase(mode) || "false".equalsIgnoreCase(mode)
				|| "strict".equalsIgnoreCase(mode) || "disabled".equalsIgnoreCase(mode);
	}

	private static PluginClassTransformer getTransformer() {
		if (!transformerLookupDone) {
			synchronized (PluginClassLoader.class) {
				if (!transformerLookupDone) {
					try {
						ClassLoader appLoader = PluginClassLoader.class.getClassLoader();
						for (PluginClassTransformer transformer : ServiceLoader.load(PluginClassTransformer.class,
								appLoader)) {
							classTransformer = transformer;
							break;
						}
					} catch (Throwable ignored) {
					}
					transformerLookupDone = true;
				}
			}
		}
		return classTransformer;
	}

	private static int parseRuntimeClassVersion() {
		try {
			return (int) Float.parseFloat(System.getProperty("java.class.version", "52.0"));
		} catch (NumberFormatException ex) {
			return 52;
		}
	}

	private static String javaVersion(int classVersion) {
		if (classVersion >= 49) {
			return String.valueOf(classVersion - 44);
		}
		return "1." + (classVersion - 44);
	}

	private static int readClassVersion(URL resource) {
		InputStream in = null;
		try {
			in = resource.openStream();
			return readClassVersion(in);
		} catch (IOException ex) {
			return 0;
		} finally {
			if (in != null) {
				try {
					in.close();
				} catch (IOException ignored) {
				}
			}
		}
	}

	private static int readClassVersion(InputStream in) throws IOException {
		byte[] header = new byte[8];
		int read = 0;
		while (read < header.length) {
			int count = in.read(header, read, header.length - read);
			if (count < 0) {
				break;
			}
			read += count;
		}

		if (read < header.length || (header[0] & 0xFF) != 0xCA || (header[1] & 0xFF) != 0xFE
				|| (header[2] & 0xFF) != 0xBA || (header[3] & 0xFF) != 0xBE) {
			return 0;
		}

		return ((header[6] & 0xFF) << 8) | (header[7] & 0xFF);
	}

	private static byte[] readAllBytes(URL resource) throws IOException {
		InputStream in = resource.openStream();
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(1024, in.available()));
			byte[] buffer = new byte[8192];
			int read;
			while ((read = in.read(buffer)) != -1) {
				out.write(buffer, 0, read);
			}
			return out.toByteArray();
		} finally {
			try {
				in.close();
			} catch (IOException ignored) {
			}
		}
	}

	Set<String> getClasses() {
		return classes.keySet();
	}

	synchronized void initialize(JavaPlugin javaPlugin) {
		Validate.notNull(javaPlugin, "Initializing plugin cannot be null");
		Validate.isTrue(javaPlugin.getClass().getClassLoader() == this,
				"Cannot initialize plugin outside of this class loader");
		if (this.plugin != null || this.pluginInit != null) {
			throw new IllegalArgumentException("Plugin already initialized!", pluginState);
		}

		pluginState = new IllegalStateException("Initial initialization");
		this.pluginInit = javaPlugin;

		javaPlugin.init(loader, loader.server, description, dataFolder, file, this);
	}
}
