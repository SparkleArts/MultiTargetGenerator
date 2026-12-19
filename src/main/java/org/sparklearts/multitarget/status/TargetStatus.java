package org.sparklearts.multitarget.status;

import net.mcreator.workspace.Workspace;
import org.sparklearts.multitarget.build.BuildOutcome;
import org.sparklearts.multitarget.override.CodeOverrides;
import org.sparklearts.multitarget.run.ShadowRuns;
import org.sparklearts.multitarget.shadow.SyncReport;
import org.sparklearts.multitarget.target.Target;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Per-target state for the status dialog. Last generate and build results are kept for this MCreator session only. */
public final class TargetStatus {

	public enum Shadow {
		PRIMARY, NOT_GENERATED, UP_TO_DATE, OUT_OF_DATE
	}

	public record Row(Target target, Shadow shadow, String lastGenerate, String lastBuild, int overrideFiles) {
	}

	private static final Map<String, String> GENERATE = new ConcurrentHashMap<>();
	private static final Map<String, String> BUILD = new ConcurrentHashMap<>();

	private TargetStatus() {
	}

	private static String key(Workspace ws, Target t) {
		return ws.getWorkspaceFolder().getAbsolutePath() + "|" + t.generatorName();
	}

	public static void recordGenerate(Workspace ws, SyncReport report) {
		String text = report.summary();
		GENERATE.put(key(ws, report.target()), report.hasProblems() ? "Problems: " + text : "OK: " + text);
	}

	public static void recordGenerateFailure(Workspace ws, Target target, String message) {
		GENERATE.put(key(ws, target), "Failed: " + message);
	}

	public static void recordBuild(Workspace ws, BuildOutcome outcome) {
		BUILD.put(key(ws, outcome.target()), outcome.success() ? "Built " + outcome.jar().getName() :
				"Failed: " + outcome.message());
	}

	public static List<Row> rows(Workspace ws, Target primary, List<Target> additional) {
		List<Row> rows = new java.util.ArrayList<>();
		rows.add(new Row(primary, Shadow.PRIMARY, "", BUILD.getOrDefault(key(ws, primary), "Not built yet"), 0));
		for (Target t : additional)
			rows.add(row(ws, t));
		return rows;
	}

	private static Row row(Workspace ws, Target t) {
		File shadowFile = new File(org.sparklearts.multitarget.shadow.ShadowWorkspaces.shadowDir(ws, t),
				ws.getFileManager().getWorkspaceFile().getName());
		Shadow shadow = !shadowFile.isFile() ? Shadow.NOT_GENERATED :
				ShadowRuns.isStale(ws, t) ? Shadow.OUT_OF_DATE : Shadow.UP_TO_DATE;
		int overrides = 0;
		try {
			overrides = CodeOverrides.files(CodeOverrides.folder(ws, t)).size();
		} catch (java.io.IOException ignored) {
		}
		return new Row(t, shadow, GENERATE.getOrDefault(key(ws, t), ""), BUILD.getOrDefault(key(ws, t), "Not built yet"),
				overrides);
	}
}
