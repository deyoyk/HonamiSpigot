package rein.honami.spigot.yaml;

import java.util.ArrayList;
import java.util.List;

public class YamlUtils {

	/**
	 * Finds the line of an exact dotted YAML path, respecting indentation so a
	 * key is never matched in an unrelated section.
	 */
	public static int findKey(List<String> lines, String key) {
		List<String> path = new ArrayList<>();
		List<Integer> indents = new ArrayList<>();

		for (int i = 0; i < lines.size(); i++) {
			String raw = lines.get(i);
			String trimmed = raw.trim();

			if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("-")) {
				continue;
			}

			int colon = trimmed.indexOf(':');
			if (colon < 0) {
				continue;
			}

			String name = trimmed.substring(0, colon).trim();
			if (name.isEmpty()) {
				continue;
			}

			int indent = 0;
			while (indent < raw.length() && raw.charAt(indent) == ' ') {
				indent++;
			}

			while (!indents.isEmpty() && indents.get(indents.size() - 1) >= indent) {
				indents.remove(indents.size() - 1);
				path.remove(path.size() - 1);
			}

			indents.add(indent);
			path.add(name);

			if (String.join(".", path).equals(key)) {
				return i;
			}
		}

		return -1;
	}
}
