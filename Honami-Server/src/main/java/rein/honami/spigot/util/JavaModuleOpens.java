package rein.honami.spigot.util;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Modern JVMs deny the reflective access that older plugins and profilers
 * (ProtocolLib/ByteBuddy, several anticheats, etc.) rely on. The JVM can only
 * be told to open those packages on its command line, so when Honami is
 * started without the flags it restarts itself once with them.
 */
public final class JavaModuleOpens {

	private static final String RELAUNCH_ENV = "HONAMI_MODULE_RELAUNCHED";
	private static final String RELAUNCH_PROPERTY = "honami.javaRelaunch";

	private static final String[] REQUIRED_OPENS = {
			"--add-opens=java.base/java.lang=ALL-UNNAMED",
			"--add-opens=java.base/java.lang.ref=ALL-UNNAMED",
			"--add-opens=java.base/java.lang.reflect=ALL-UNNAMED",
			"--add-opens=java.base/java.lang.invoke=ALL-UNNAMED",
			"--add-opens=java.base/java.util=ALL-UNNAMED",
			"--add-opens=java.base/java.util.concurrent=ALL-UNNAMED",
			"--add-opens=java.base/java.util.concurrent.atomic=ALL-UNNAMED",
			"--add-opens=java.base/java.util.jar=ALL-UNNAMED",
			"--add-opens=java.base/java.util.zip=ALL-UNNAMED",
			"--add-opens=java.base/java.io=ALL-UNNAMED",
			"--add-opens=java.base/java.net=ALL-UNNAMED",
			"--add-opens=java.base/java.nio=ALL-UNNAMED",
			"--add-opens=java.base/java.security=ALL-UNNAMED",
			"--add-opens=java.base/java.text=ALL-UNNAMED",
			"--add-opens=java.base/java.math=ALL-UNNAMED",
			"--add-opens=java.base/sun.nio.ch=ALL-UNNAMED",
			"--add-opens=java.base/sun.nio.cs=ALL-UNNAMED",
			"--add-opens=java.base/sun.security.util=ALL-UNNAMED",
			"--add-opens=java.base/jdk.internal.loader=ALL-UNNAMED"
	};

	private JavaModuleOpens() {
	}

	public static void relaunchIfNeeded(String[] args) {
		int feature = featureVersion(System.getProperty("java.specification.version", "1.8"));
		if (feature < 9) {
			return;
		}

		if (!Boolean.parseBoolean(System.getProperty(RELAUNCH_PROPERTY, "true"))) {
			return;
		}

		List<String> inputArguments = inputArguments();
		if (hasAllOpens(inputArguments)) {
			return;
		}

		if (System.getenv(RELAUNCH_ENV) != null) {
			System.out.println("[Honami] Java module opens are still missing after an automatic restart.");
			printManualFlags();
			return;
		}

		String classPath = classPath();
		if (classPath == null || classPath.isEmpty()) {
			System.out.println("[Honami] Could not determine the server classpath for an automatic Java restart.");
			printManualFlags();
			return;
		}

		List<String> command = new ArrayList<String>();
		command.add(javaExecutable());

		for (String argument : inputArguments) {
			// A debug agent cannot bind its port twice while the parent waits.
			if (argument.startsWith("-agentlib:jdwp") || argument.startsWith("-Xrunjdwp")) {
				continue;
			}
			command.add(argument);
		}

		for (String flag : REQUIRED_OPENS) {
			if (!inputArguments.contains(flag)) {
				command.add(flag);
			}
		}
		if (feature >= 24 && !inputArguments.contains("--enable-native-access=ALL-UNNAMED")) {
			command.add("--enable-native-access=ALL-UNNAMED");
		}

		command.add("-cp");
		command.add(classPath);
		command.add("org.bukkit.craftbukkit.Main");
		command.addAll(Arrays.asList(args));

		System.out.println("[Honami] Java " + feature + " needs extra module access for ProtocolLib and older plugins.");
		System.out.println("[Honami] Restarting once with the required --add-opens flags...");

		ProcessBuilder builder = new ProcessBuilder(command);
		builder.directory(new File(System.getProperty("user.dir", ".")));
		builder.environment().put(RELAUNCH_ENV, "1");
		builder.inheritIO();

		try {
			final Process process = builder.start();
			Runtime.getRuntime().addShutdownHook(new Thread() {
				@Override
				public void run() {
					process.destroy();
				}
			});
			System.exit(process.waitFor());
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
		} catch (Exception exception) {
			System.out.println("[Honami] Automatic restart failed: " + exception.getMessage());
			printManualFlags();
		}
	}

	static int featureVersion(String version) {
		if (version == null) {
			return 8;
		}

		if (version.startsWith("1.")) {
			int dot = version.indexOf('.', 2);
			String minor = dot < 0 ? version.substring(2) : version.substring(2, dot);
			return parseVersion(minor, 8);
		}

		int dot = version.indexOf('.');
		return parseVersion(dot < 0 ? version : version.substring(0, dot), 8);
	}

	static boolean hasAllOpens(List<String> arguments) {
		for (String flag : REQUIRED_OPENS) {
			if (!arguments.contains(flag)) {
				return false;
			}
		}
		return true;
	}

	static String[] requiredOpens() {
		return REQUIRED_OPENS.clone();
	}

	private static int parseVersion(String value, int fallback) {
		try {
			return Integer.parseInt(value.trim());
		} catch (NumberFormatException exception) {
			return fallback;
		}
	}

	private static List<String> inputArguments() {
		try {
			return new ArrayList<String>(ManagementFactory.getRuntimeMXBean().getInputArguments());
		} catch (Throwable ignored) {
			return new ArrayList<String>();
		}
	}

	private static String classPath() {
		String value = System.getProperty("java.class.path");
		if (value != null && !value.trim().isEmpty()) {
			return value;
		}

		try {
			URL location = JavaModuleOpens.class.getProtectionDomain().getCodeSource().getLocation();
			return new File(location.toURI()).getAbsolutePath();
		} catch (Exception ignored) {
			return null;
		}
	}

	private static String javaExecutable() {
		String home = System.getProperty("java.home");
		if (home == null || home.isEmpty()) {
			return "java";
		}
		File executable = new File(new File(home, "bin"), File.separatorChar == '\\' ? "java.exe" : "java");
		return executable.getAbsolutePath();
	}

	private static void printManualFlags() {
		System.out.println("[Honami] Start the server with these JVM flags, or set -D" + RELAUNCH_PROPERTY + "=false:");
		StringBuilder builder = new StringBuilder();
		for (String flag : REQUIRED_OPENS) {
			if (builder.length() > 0) {
				builder.append(' ');
			}
			builder.append(flag);
		}
		System.out.println("  " + builder);
	}
}
