package rein.honami.compat;

import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Lightweight class metadata for one plugin jar. This lets the bytecode
 * downgrader answer hierarchy questions without defining plugin classes on the
 * running JVM (which could recurse back into the class loader).
 */
final class PluginJarInfo {

    private final Map<String, String> superNameByClass = new HashMap<String, String>();
    private final Map<String, List<String>> interfacesByClass = new HashMap<String, List<String>>();
    private final Map<String, Boolean> interfaceByClass = new HashMap<String, Boolean>();
    private final Map<String, String> nestHostByClass = new HashMap<String, String>();
    private final Map<String, Set<String>> nestMembersByHost = new HashMap<String, Set<String>>();

    private PluginJarInfo() {
    }

    static PluginJarInfo create(ClassLoader loader) {
        File jarFile = findJar(loader);
        if (jarFile == null) {
            return null;
        }

        PluginJarInfo info = new PluginJarInfo();
        try (JarFile jar = new JarFile(jarFile)) {
            java.util.Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                String name = entry.getName();
                if (!name.endsWith(".class") || name.startsWith("META-INF/")
                        || name.equals("module-info.class")) {
                    continue;
                }

                try (InputStream in = jar.getInputStream(entry)) {
                    ClassReader reader = new ClassReader(in);
                    reader.accept(info.new Collector(), ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG
                            | ClassReader.SKIP_FRAMES);
                } catch (Throwable ignored) {
                    // A single unreadable class should not disable compatibility
                    // for the rest of the plugin.
                }
            }
        } catch (Throwable ignored) {
            return null;
        }
        return info;
    }

    private static File findJar(ClassLoader loader) {
        if (loader instanceof URLClassLoader) {
            for (URL url : ((URLClassLoader) loader).getURLs()) {
                if (!"file".equals(url.getProtocol())) {
                    continue;
                }
                try {
                    File file = new File(url.toURI());
                    if (file.isFile() && file.getName().endsWith(".jar")) {
                        return file;
                    }
                } catch (Exception ignored) {
                }
            }
        }
        return null;
    }

    boolean isInterface(String className) {
        Boolean value = interfaceByClass.get(className);
        if (value != null) {
            return value;
        }
        try {
            return Class.forName(className.replace('/', '.'), false, ClassLoader.getSystemClassLoader())
                    .isInterface();
        } catch (Throwable ignored) {
            return false;
        }
    }

    String getSuperName(String className) {
        String value = superNameByClass.get(className);
        if (value != null) {
            return value;
        }
        try {
            Class<?> type = Class.forName(className.replace('/', '.'), false, ClassLoader.getSystemClassLoader());
            return type.getSuperclass() == null ? null : type.getSuperclass().getName().replace('.', '/');
        } catch (Throwable ignored) {
            return null;
        }
    }

    List<String> getInterfaces(String className) {
        List<String> known = interfacesByClass.get(className);
        if (known != null) {
            return known;
        }
        try {
            Class<?> type = Class.forName(className.replace('/', '.'), false, ClassLoader.getSystemClassLoader());
            Class<?>[] interfaces = type.getInterfaces();
            List<String> result = new ArrayList<String>(interfaces.length);
            for (Class<?> iface : interfaces) {
                result.add(iface.getName().replace('.', '/'));
            }
            return result;
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    Set<String> nestMembers(String className) {
        String host = nestHostByClass.get(className);
        if (host == null && nestMembersByHost.containsKey(className)) {
            host = className;
        }
        if (host == null) {
            return null;
        }

        Set<String> members = new HashSet<String>();
        members.add(host);

        Set<String> declared = nestMembersByHost.get(host);
        if (declared != null) {
            members.addAll(declared);
        }

        for (Map.Entry<String, String> entry : nestHostByClass.entrySet()) {
            if (host.equals(entry.getValue())) {
                members.add(entry.getKey());
            }
        }
        return members;
    }

    boolean isAssignableFrom(String target, String source) {
        return isAssignableFrom(target, source, new HashSet<String>());
    }

    private boolean isAssignableFrom(String target, String source, Set<String> visited) {
        if (target == null || source == null || !visited.add(target + '\u0000' + source)) {
            return false;
        }
        if (target.equals(source)) {
            return true;
        }
        if (target.startsWith("[") || source.startsWith("[")) {
            return false;
        }

        if (!superNameByClass.containsKey(source) && !interfacesByClass.containsKey(source)) {
            try {
                Class<?> targetType = Class.forName(target.replace('/', '.'), false,
                        ClassLoader.getSystemClassLoader());
                Class<?> sourceType = Class.forName(source.replace('/', '.'), false,
                        ClassLoader.getSystemClassLoader());
                return targetType.isAssignableFrom(sourceType);
            } catch (Throwable ignored) {
                return false;
            }
        }

        for (String iface : getInterfaces(source)) {
            if (isAssignableFrom(target, iface, visited)) {
                return true;
            }
        }

        String superName = getSuperName(source);
        return superName != null && isAssignableFrom(target, superName, visited);
    }

    String getCommonSuperClass(String type1, String type2) {
        if (type1.equals(type2)) {
            return type1;
        }
        if (type1.startsWith("[") || type2.startsWith("[")) {
            return "java/lang/Object";
        }
        if (isAssignableFrom(type1, type2)) {
            return type1;
        }
        if (isAssignableFrom(type2, type1)) {
            return type2;
        }
        if (isInterface(type1) || isInterface(type2)) {
            return "java/lang/Object";
        }

        String current = type1;
        Set<String> visited = new HashSet<String>();
        while (current != null && visited.add(current)) {
            current = getSuperName(current);
            if (current != null && isAssignableFrom(current, type2)) {
                return current;
            }
        }
        return "java/lang/Object";
    }

    private final class Collector extends ClassVisitor {
        private String name;
        private String superName;
        private int access;
        private String nestHost;
        private List<String> nestMembers = new ArrayList<String>();
        private String[] interfaces;

        private Collector() {
            super(Opcodes.ASM9);
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName,
                String[] interfaces) {
            this.name = name;
            this.access = access;
            this.superName = superName;
            this.interfaces = interfaces;
        }

        @Override
        public void visitNestHost(String nestHost) {
            this.nestHost = nestHost;
        }

        @Override
        public void visitNestMember(String nestMember) {
            this.nestMembers.add(nestMember);
        }

        @Override
        public void visitEnd() {
            if (name == null) {
                return;
            }
            superNameByClass.put(name, superName);
            interfaceByClass.put(name, (access & Opcodes.ACC_INTERFACE) != 0);
            List<String> ifaces = new ArrayList<String>(interfaces == null ? 0 : interfaces.length);
            if (interfaces != null) {
                Collections.addAll(ifaces, interfaces);
            }
            interfacesByClass.put(name, ifaces);

            if (nestHost != null) {
                nestHostByClass.put(name, nestHost);
            }
            if (!nestMembers.isEmpty()) {
                nestMembersByHost.put(name, new HashSet<String>(nestMembers));
            }
        }
    }
}
