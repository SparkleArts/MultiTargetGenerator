package org.sparklearts.multitarget.shadow;

import org.sparklearts.multitarget.target.Target;

import java.io.File;
import java.util.List;

/** What happened when one target's shadow workspace was generated. */
public record SyncReport(Target target, File directory, boolean baseGenerated, List<ElementResult> elements) {

	/** EXCLUDED means the user switched the element off for this target, so it is not a problem. */
	public enum Status {
		GENERATED, EXCLUDED, UNSUPPORTED, LOCKED, FAILED
	}

	/**
	 * {@code detail} explains skipped and failed elements. {@code changes} lists values the target changed while
	 * loading a generated element (for example a recipe type it does not allow).
	 */
	public record ElementResult(String name, String type, Status status, String detail, List<String> changes) {

		public ElementResult(String name, String type, Status status, String detail) {
			this(name, type, status, detail, List.of());
		}

		/** True if the element is not exactly as the primary target has it. */
		public boolean isProblem() {
			return (status != Status.GENERATED && status != Status.EXCLUDED) || !changes.isEmpty();
		}
	}

	public long count(Status status) {
		return elements.stream().filter(e -> e.status() == status).count();
	}

	public long countWithChanges() {
		return elements.stream().filter(e -> e.status() == Status.GENERATED && !e.changes().isEmpty()).count();
	}

	/** True if the target is missing anything the primary has or changed any of its values. */
	public boolean hasProblems() {
		return !baseGenerated || elements.stream().anyMatch(ElementResult::isProblem);
	}

	public String summary() {
		String text = target.displayName() + ": " + count(Status.GENERATED) + " generated, " + count(Status.UNSUPPORTED)
				+ " unsupported, " + count(Status.LOCKED) + " code-locked, " + count(Status.FAILED) + " failed";
		if (count(Status.EXCLUDED) > 0)
			text += ", " + count(Status.EXCLUDED) + " switched off";
		if (countWithChanges() > 0)
			text += " (" + countWithChanges() + " generated with changed values)";
		return text;
	}
}
