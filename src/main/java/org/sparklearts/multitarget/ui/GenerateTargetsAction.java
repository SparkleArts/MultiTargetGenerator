package org.sparklearts.multitarget.ui;

import net.mcreator.ui.MCreator;
import net.mcreator.ui.init.L10N;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.sparklearts.multitarget.shadow.ShadowSyncException;
import org.sparklearts.multitarget.status.TargetStatus;
import org.sparklearts.multitarget.shadow.ShadowWorkspaces;
import org.sparklearts.multitarget.shadow.SyncReport;
import org.sparklearts.multitarget.target.Target;
import org.sparklearts.multitarget.target.TargetSelection;

import javax.swing.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/** Generates the shadow workspace of every selected target in the background and shows what could not be generated. */
public final class GenerateTargetsAction {

	private static final Logger LOG = LogManager.getLogger("Multi-Target generate");
	private static final int MAX_LISTED_PROBLEMS = 20;


	private GenerateTargetsAction() {
	}

	public static void run(MCreator mcreator) {
		List<Target> targets = TargetSelection.additional(mcreator.getWorkspace());
		if (targets.isEmpty()) {
			JOptionPane.showMessageDialog(mcreator, L10N.t("plugin.multitarget.generate.no_targets"),
					L10N.t("plugin.multitarget.generate.title"), JOptionPane.INFORMATION_MESSAGE);
			return;
		}
		if (!TaskLock.tryAcquire()) {
			JOptionPane.showMessageDialog(mcreator, L10N.t("plugin.multitarget.busy"));
			return;
		}

		Thread thread = new Thread(() -> {
			List<SyncReport> reports = new ArrayList<>();
			List<String> errors = new ArrayList<>();
			try {
				for (Target target : targets) {
					try {
						SyncReport synced = ShadowWorkspaces.sync(mcreator.getWorkspace(), target,
								line -> mcreator.getGradleConsole().append(line));
						reports.add(synced);
						TargetStatus.recordGenerate(mcreator.getWorkspace(), synced);
					} catch (ShadowSyncException e) {
						TargetStatus.recordGenerateFailure(mcreator.getWorkspace(), target, e.getMessage());
						LOG.warn("Failed to generate {}", target.generatorName(), e);
						errors.add(target.displayName() + ": " + e.getMessage());
						mcreator.getGradleConsole().append("[" + target.generatorName() + "] " + e.getMessage());
					}
				}
			} finally {
				TaskLock.release();
			}
			SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(mcreator, summary(reports, errors),
					L10N.t("plugin.multitarget.generate.title"),
					errors.isEmpty() && reports.stream().noneMatch(SyncReport::hasProblems) ?
							JOptionPane.INFORMATION_MESSAGE :
							JOptionPane.WARNING_MESSAGE));
		}, "Multi-Target generate");
		thread.start();
	}

	static String summary(List<SyncReport> reports, List<String> errors) {
		StringBuilder text = new StringBuilder();
		for (SyncReport report : reports) {
			text.append(report.summary()).append('\n');
			int listed = 0;
			for (SyncReport.ElementResult element : report.elements()) {
				if (!element.isProblem())
					continue;
				if (listed++ < MAX_LISTED_PROBLEMS) {
					text.append("   ").append(element.name()).append(" (").append(element.status().name().toLowerCase())
							.append(element.detail().isBlank() ? ")" : "): " + element.detail()).append('\n');
					element.changes().stream().limit(3)
							.forEach(change -> text.append("      changed ").append(change).append('\n'));
				}
			}
			if (listed > MAX_LISTED_PROBLEMS)
				text.append("   ... and ").append(listed - MAX_LISTED_PROBLEMS).append(" more\n");
			if (!report.baseGenerated())
				text.append("   Base files could not be generated\n");
		}
		errors.forEach(e -> text.append(e).append('\n'));
		return text.toString().trim();
	}
}
