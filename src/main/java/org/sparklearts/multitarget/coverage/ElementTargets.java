package org.sparklearts.multitarget.coverage;

import net.mcreator.workspace.elements.ModElement;
import org.sparklearts.multitarget.target.Target;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Per-element choice of targets. By default an element is built for every selected target; only the targets it is
 * switched off for are stored (in the mod element's metadata, so they are saved with the workspace file).
 */
public final class ElementTargets {

	static final String METADATA_KEY = "multitarget_excluded";

	private ElementTargets() {
	}

	/** Generator names of the targets this element is switched off for. */
	public static Set<String> excluded(ModElement element) {
		Object stored = element.getMetadata(METADATA_KEY);
		Set<String> names = new LinkedHashSet<>();
		if (stored instanceof Collection<?> values)
			values.forEach(v -> names.add(String.valueOf(v)));
		return names;
	}

	public static boolean isExcluded(ModElement element, Target target) {
		return excluded(element).contains(target.generatorName());
	}

	/** Replaces the switched-off targets of the element. An empty set removes the entry. */
	public static void setExcluded(ModElement element, Collection<String> generatorNames) {
		Set<String> names = new LinkedHashSet<>(generatorNames);
		if (names.equals(excluded(element)))
			return;
		element.putMetadata(METADATA_KEY, names.isEmpty() ? null : List.copyOf(names));
		element.getWorkspace().markDirty();
	}
}
