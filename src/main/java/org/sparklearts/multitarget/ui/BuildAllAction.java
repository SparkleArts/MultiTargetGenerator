package org.sparklearts.multitarget.ui;

import net.mcreator.gradle.GradleResultCode;
import net.mcreator.ui.MCreator;
import net.mcreator.ui.action.impl.workspace.RegenerateCodeAction;
import net.mcreator.ui.gradle.GradleConsole;
import net.mcreator.ui.init.L10N;
import net.mcreator.workspace.Workspace;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.sparklearts.multitarget.build.BuildOutcome;
import org.sparklearts.multitarget.build.BuildOutputs;
import org.sparklearts.multitarget.build.ShadowBuilds;
import org.sparklearts.multitarget.shadow.ShadowSyncException;
import org.sparklearts.multitarget.status.TargetStatus;
import org.sparklearts.multitarget.shadow.ShadowWorkspaces;
import org.sparklearts.multitarget.shadow.SyncReport;
import org.sparklearts.multitarget.target.Target;
import org.sparklearts.multitarget.target.TargetSelection;

import javax.swing.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Builds the primary target the normal MCreator way (regenerate code, then Gradle build), then generates and builds every
 * additional target one after another, and gathers all jars in {@code build/multi}.
 */
public final class BuildAllAction {

	private static final Logger LOG = LogManager.getLogger("Multi-Target build all");


	private BuildAllAction() {
	}

	public static void run(MCreator mcreator) {
		Workspace workspace = mcreator.getWorkspace();
		List<Target> targets = TargetSelection.additional(workspace);
		if (targets.isEmpty()) {
			JOptionPane.showMessageDialog(mcreator, L10N.t("plugin.multitarget.generate.no_targets"),
					L10N.t("plugin.multitarget.build.title"), JOptionPane.INFORMATION_MESSAGE);
			return;
		}
		if (!TaskLock.tryAcquire()) {
			JOptionPane.showMessageDialog(mcreator, L10N.t("plugin.multitarget.busy"));
			return;
		}

		mcreator.showConsole();
		AtomicBoolean primaryFinished = new AtomicBoolean(false);
		try {
			RegenerateCodeAction.regenerateCode(mcreator, false, false, result -> {
				primaryFinished.set(true);
				Thread thread = new Thread(() -> buildTargets(mcreator, targets, result), "Multi-Target build all");
				thread.start();
			});
		} catch (RuntimeException e) {
			TaskLock.release();
			throw e;
		}
		// regenerateCode returns once its progress dialog closes; if the Gradle build never started there is no callback
		if (!primaryFinished.get() && mcreator.getGradleConsole().getStatus() != GradleConsole.RUNNING)
			TaskLock.release();
	}

	private static void buildTargets(MCreator mcreator, List<Target> targets, GradleResultCode primaryResult) {
		Workspace workspace = mcreator.getWorkspace();
		Consumer<String> log = line -> mcreator.getGradleConsole().append(line);
		List<BuildOutcome> outcomes = new ArrayList<>();
		try {
			BuildOutcome first = primaryOutcome(workspace, primaryResult);
			TargetStatus.recordBuild(workspace, first);
			outcomes.add(first);
			for (Target target : targets) {
				BuildOutcome built = buildTarget(workspace, target, log);
				TargetStatus.recordBuild(workspace, built);
				outcomes.add(built);
			}
		} catch (RuntimeException e) {
			LOG.error("Build all stopped unexpectedly", e);
		} finally {
			TaskLock.release();
		}
		SwingUtilities.invokeLater(() -> {
			boolean allOk = outcomes.stream().allMatch(BuildOutcome::success) && outcomes.size() == targets.size() + 1;
			JOptionPane.showMessageDialog(mcreator, summary(workspace, outcomes), L10N.t("plugin.multitarget.build.title"),
					allOk ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
		});
	}

	private static BuildOutcome primaryOutcome(Workspace workspace, GradleResultCode result) {
		Target primary = TargetSelection.primary(workspace).orElseThrow();
		if (result != GradleResultCode.STATUS_OK)
			return BuildOutcome.failed(primary, "Gradle build failed (" + result.name() + ")");
		File exported = new File(workspace.getWorkspaceFolder(),
				workspace.getGeneratorConfiguration().getGradleTaskFor("export_file"));
		if (!exported.isFile())
			return BuildOutcome.failed(primary, "The build finished but no jar was created");
		try {
			return BuildOutcome.ok(primary, BuildOutputs.collect(workspace, primary.generatorName(), exported));
		} catch (java.io.IOException e) {
			return BuildOutcome.failed(primary, "Could not copy the jar: " + e.getMessage());
		}
	}

	private static BuildOutcome buildTarget(Workspace workspace, Target target, Consumer<String> log) {
		try {
			SyncReport report = ShadowWorkspaces.sync(workspace, target, log);
			if (!report.baseGenerated())
				return BuildOutcome.failed(target, "Base files could not be generated");
		} catch (ShadowSyncException e) {
			LOG.warn("Could not generate {}", target.generatorName(), e);
			return BuildOutcome.failed(target, e.getMessage());
		}
		return ShadowBuilds.build(workspace, target, log);
	}

	static String summary(Workspace workspace, List<BuildOutcome> outcomes) {
		StringBuilder text = new StringBuilder();
		outcomes.forEach(o -> text.append(o.summary()).append('\n'));
		if (outcomes.stream().anyMatch(BuildOutcome::success))
			text.append('\n').append(L10N.t("plugin.multitarget.build.folder", BuildOutputs.folder(workspace)));
		return text.toString().trim();
	}
}
