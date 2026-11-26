package rein.honami.spigot.via;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

import rein.honami.spigot.Honami;
import rein.honami.spigot.config.HonamiConfig;

public final class ViaBootstrap {

    private static final String[] MODERN_JARS = {
            "ViaVersion-5.11.0.jar", "ViaBackwards-5.11.0.jar", "ViaRewind-4.1.3.jar"
    };

    private static final String[] LEGACY_JARS = {
            "ViaVersion-4.10.2.jar", "ViaBackwards-4.10.2.jar", "ViaRewind-3.1.2.jar"
    };

    private ViaBootstrap() {
    }

    public static void extract(File pluginsFolder) {
        if (!HonamiConfig.viaVersionEnabled) {
            Honami.LOGGER.info("Bundled ViaVersion, ViaBackwards & ViaRewind are disabled (settings.via-version.enabled = false)");
            return;
        }

        if (!pluginsFolder.exists() && !pluginsFolder.mkdirs()) {
            Honami.LOGGER.warn("Could not create plugins folder at " + pluginsFolder
                    + ", skipping bundled ViaVersion, ViaBackwards & ViaRewind extraction");
            return;
        }

        boolean modern = isJava17OrNewer();
        String[] jars = modern ? MODERN_JARS : LEGACY_JARS;

        if (!modern) {
            Honami.LOGGER.info("Java " + System.getProperty("java.version")
                    + " detected: using ViaVersion 4.x (ViaVersion 5.x requires Java 17+).");
        }

        for (String jar : jars) {
            File target = new File(pluginsFolder, jar);
            if (target.exists()) {
                continue;
            }
            if (hasExisting(pluginsFolder, jar)) {
                continue;
            }
            extractJar(jar, target);
        }
    }

    private static boolean isJava17OrNewer() {
        try {
            return Float.parseFloat(System.getProperty("java.class.version", "52.0")) >= 61;
        } catch (NumberFormatException ex) {
            return true;
        }
    }

    private static boolean hasExisting(File pluginsFolder, String bundledJar) {
        int dash = bundledJar.indexOf('-');
        String prefix = dash < 0 ? bundledJar : bundledJar.substring(0, dash);

        File[] files = pluginsFolder.listFiles();
        if (files == null) {
            return false;
        }

        for (File file : files) {
            String name = file.getName();
            if (file.isFile() && name.regionMatches(true, 0, prefix + "-", 0, prefix.length() + 1)
                    && name.toLowerCase().endsWith(".jar")) {
                return true;
            }
        }
        return false;
    }

    private static void extractJar(String jar, File target) {
        try (InputStream in = ViaBootstrap.class.getResourceAsStream("/via/" + jar)) {
            if (in == null) {
                Honami.LOGGER.warn("Bundled resource /via/" + jar + " was not found inside the server jar");
                return;
            }
            try (FileOutputStream out = new FileOutputStream(target)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
            }
            Honami.LOGGER.info("Extracted bundled " + jar + " into the plugins folder (delete it to restore on next start)");
        } catch (IOException ex) {
            Honami.LOGGER.warn("Could not extract bundled " + jar + ": " + ex.getMessage());
        }
    }
}
