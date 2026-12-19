package org.sparklearts.multitarget.target;

import net.mcreator.workspace.Workspace;

import java.util.ArrayList;
import java.util.List;

/** What the target dialog shows for a workspace: every offerable target plus stored targets that are not installed. */
public final class TargetChoices {

	/** One row: {@code installed} is false for a stored target whose generator is missing. */
	public record Choice(String generatorName, String label, boolean installed, boolean selected) {
	}

	private TargetChoices() {
	}

	/** Installed targets other than the primary, then stored-but-missing ones. Stored targets start selected. */
	public static List<Choice> of(Workspace workspace) {
		String primary = workspace.getWorkspaceSettings().getCurrentGenerator();
		List<String> stored = TargetSelection.storedNames(workspace);
		List<Choice> choices = new ArrayList<>();
		for (Target target : TargetRegistry.installed()) {
			if (!target.generatorName().equals(primary))
				choices.add(new Choice(target.generatorName(), target.displayName(), true,
						stored.contains(target.generatorName())));
		}
		for (String name : TargetSelection.missing(workspace)) {
			choices.add(new Choice(name, Target.parse(name).map(Target::displayName).orElse(name), false, true));
		}
		return choices;
	}
}
