package org.sparklearts.multitarget.coverage;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * Finds the values that changed between an element as the primary target has it and the same element after the other
 * target loaded it. MCreator corrects values a generator does not allow when it loads an element, so every difference is
 * a field that is not carried over unchanged (decision 3).
 */
public final class FieldChanges {

	private static final int MAX_CHANGES = 25;

	private FieldChanges() {
	}

	/** One line per changed value, such as {@code recipeType: "smelting" -> "Crafting"}. */
	public static List<String> diff(JsonElement primary, JsonElement other) {
		List<String> changes = new ArrayList<>();
		collect("", primary, other, changes);
		if (changes.size() > MAX_CHANGES) {
			int more = changes.size() - MAX_CHANGES;
			List<String> cut = new ArrayList<>(changes.subList(0, MAX_CHANGES));
			cut.add("... and " + more + " more");
			return cut;
		}
		return changes;
	}

	private static void collect(String path, JsonElement a, JsonElement b, List<String> out) {
		if (a == null && b == null)
			return;
		if (a == null || b == null || a.isJsonNull() != b.isJsonNull()) {
			out.add(label(path) + ": " + show(a) + " -> " + show(b));
		} else if (a.isJsonObject() && b.isJsonObject()) {
			JsonObject oa = a.getAsJsonObject(), ob = b.getAsJsonObject();
			TreeSet<String> keys = new TreeSet<>(oa.keySet());
			keys.addAll(ob.keySet());
			for (String key : keys)
				collect(path.isEmpty() ? key : path + "." + key, oa.get(key), ob.get(key), out);
		} else if (a.isJsonArray() && b.isJsonArray()) {
			JsonArray aa = a.getAsJsonArray(), ab = b.getAsJsonArray();
			int max = Math.max(aa.size(), ab.size());
			for (int i = 0; i < max; i++)
				collect(path + "[" + i + "]", i < aa.size() ? aa.get(i) : null, i < ab.size() ? ab.get(i) : null, out);
		} else if (!a.equals(b)) {
			out.add(label(path) + ": " + show(a) + " -> " + show(b));
		}
	}

	private static String label(String path) {
		return path.isEmpty() ? "(element)" : path;
	}

	private static String show(JsonElement e) {
		if (e == null)
			return "(missing)";
		String text = e.toString();
		return text.length() > 60 ? text.substring(0, 57) + "..." : text;
	}
}
