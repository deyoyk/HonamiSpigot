package rein.honami.spigot.yaml;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

import rein.honami.spigot.util.Utils;

public class YamlCommenter {
	private final HashMap<String, String> comments = new HashMap<>();
	private String Header = "";

	public void addComment(String path, String comment) {
		comments.put(path, comment);
	}

	public void setHeader(String header) {
		Header = header;
	}

	public void saveComments(File file) throws IOException {
		ArrayList<String> lines = (ArrayList<String>) Files.readAllLines(file.toPath());
		lines.removeIf(s -> s.trim().isEmpty() || s.trim().startsWith("#"));
		lines.add(0, "# " + Header.replace("\n", "\n# ") + "\n");
		for (Map.Entry<String, String> _comment : comments.entrySet()) {
			int line = YamlUtils.findKey(lines, _comment.getKey());

			if (line == -1) {
				System.err.printf("Failed to find key %s in %s, skipping its comment!%n", _comment.getKey(), file);
				continue;
			}

			String prefix = Utils.repeat(" ", getIndentation(lines.get(line))) + "# ";
			boolean noNewline = getIndentation(lines.get(line)) > getIndentation(lines.get(line - 1));
			lines.add(line, (noNewline ? "" : "\n") + prefix + _comment.getValue().replace("\n", "\n" + prefix));
		}
		String text = String.join("\n", lines);
		FileWriter fw = new FileWriter(file);
		fw.write(text);
		fw.close();
	}

	private int getIndentation(String s) {
		if (!s.startsWith(" ")) {
			return 0;
		}
		int i = 0;
		while ((s = s.replaceFirst(" ", "")).startsWith(" ")) {
			i++;
		}
		return i + 1;
	}
}