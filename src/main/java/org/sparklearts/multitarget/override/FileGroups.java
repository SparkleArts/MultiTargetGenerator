package org.sparklearts.multitarget.override;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Sorts the generated files of a shadow by what MCreator generated them for: each mod element (its files are listed in
 * the workspace file), the workspace base files, and anything else.
 */
public final class FileGroups {

	public static final String BASE = "Workspace base files";
	public static final String OTHER = "Other files";

	private FileGroups() {
	}

	/** Group label, for example "TestGem (item)", to its files. Groups without files are left out. */
	public static Map<String, List<String>> of(File shadowWorkspaceFile, List<String> generatedFiles)
			throws IOException {
		Map<String, List<String>> groups = new LinkedHashMap<>();
		Set<String> claimed = new LinkedHashSet<>();
		Set<String> available = new LinkedHashSet<>(generatedFiles);

		if (shadowWorkspaceFile.isFile()) {
			JsonObject root = JsonParser.parseString(
					Files.readString(shadowWorkspaceFile.toPath(), StandardCharsets.UTF_8)).getAsJsonObject();
			JsonArray elements = root.has("mod_elements") ? root.getAsJsonArray("mod_elements") : new JsonArray();
			for (JsonElement element : elements) {
				JsonObject me = element.getAsJsonObject();
				List<String> files = existing(files(me.has("metadata") ? me.getAsJsonObject("metadata") : null), available,
						claimed);
				if (!files.isEmpty())
					groups.put(me.get("name").getAsString() + " (" + me.get("type").getAsString() + ")", files);
			}
			List<String> base = existing(
					files(root.has("metadata") && root.get("metadata").isJsonObject() ? root.getAsJsonObject("metadata") :
							null), available, claimed);
			if (!base.isEmpty())
				groups.put(BASE, base);
		}

		List<String> other = new ArrayList<>(available);
		other.removeAll(claimed);
		if (!other.isEmpty())
			groups.put(OTHER, other);
		return groups;
	}

	private static List<String> files(JsonObject metadata) {
		List<String> result = new ArrayList<>();
		if (metadata != null && metadata.has("files") && metadata.get("files").isJsonArray())
			metadata.getAsJsonArray("files").forEach(f -> result.add(f.getAsString().replace(File.separatorChar, '/')));
		return result;
	}

	/** Keeps only files that were really generated, and each file in one group only. */
	private static List<String> existing(List<String> listed, Set<String> available, Set<String> claimed) {
		List<String> result = new ArrayList<>();
		for (String file : listed)
			if (available.contains(file) && claimed.add(file))
				result.add(file);
		return result;
	}
}
