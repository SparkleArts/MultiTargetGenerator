package org.sparklearts.multitarget.target;

import net.mcreator.workspace.Workspace;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

/**
 * The targets chosen for one workspace. The primary target is always the workspace's own generator; only the
 * additional targets are stored (in the workspace metadata, so they are saved with the workspace file).
 */
public final class TargetSelection {

	static final String METADATA_KEY = "multitarget_targets";

	private TargetSelection() {
	}

	public static Optional<Target> primary(Workspace workspace) {
		return Target.parse(workspace.getWorkspaceSettings().getCurrentGenerator());
	}

	/** Stored additional target names, including ones whose generator is no longer installed. */
	public static List<String> storedNames(Workspace workspace) {
		Object stored = workspace.getMetadata(METADATA_KEY);
		if (!(stored instanceof Collection<?> names))
			return List.of();
		return normalize(workspace.getWorkspaceSettings().getCurrentGenerator(),
				names.stream().map(String::valueOf).toList());
	}

	/** Additional targets whose generator is installed, in display order. */
	public static List<Target> additional(Workspace workspace) {
		return storedNames(workspace).stream().map(TargetRegistry::installed).flatMap(Optional::stream).sorted()
				.toList();
	}

	/** Stored additional targets whose generator is not installed. They stay stored but are not built. */
	public static List<String> missing(Workspace workspace) {
		return storedNames(workspace).stream().filter(n -> TargetRegistry.installed(n).isEmpty()).toList();
	}

	/** Replaces the additional targets by generator name, which also covers targets that are not installed. */
	public static void saveNames(Workspace workspace, Collection<String> names) {
		List<String> normalized = normalize(workspace.getWorkspaceSettings().getCurrentGenerator(), names);
		workspace.putMetadata(METADATA_KEY, new ArrayList<>(normalized));
		workspace.markDirty();
	}

	/** Replaces the additional targets. The primary target and duplicates are dropped. */
	public static void save(Workspace workspace, Collection<Target> additionalTargets) {
		List<String> names = normalize(workspace.getWorkspaceSettings().getCurrentGenerator(),
				additionalTargets.stream().map(Target::generatorName).toList());
		workspace.putMetadata(METADATA_KEY, new ArrayList<>(names));
		workspace.markDirty();
	}

	static List<String> normalize(String primaryName, Collection<String> names) {
		LinkedHashSet<String> unique = new LinkedHashSet<>();
		for (String name : names) {
			if (name != null && !name.equals(primaryName) && Target.parse(name).isPresent())
				unique.add(name);
		}
		return unique.stream().map(n -> Target.parse(n).orElseThrow()).sorted().map(Target::generatorName).toList();
	}
}
