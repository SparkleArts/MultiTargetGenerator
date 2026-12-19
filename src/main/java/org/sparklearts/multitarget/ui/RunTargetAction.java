package org.sparklearts.multitarget.ui;

import net.mcreator.ui.MCreator;
import net.mcreator.ui.gradle.GradleConsole;
import net.mcreator.ui.init.L10N;
import net.mcreator.util.DesktopUtils;
import net.mcreator.workspace.Workspace;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.sparklearts.multitarget.run.ShadowRuns;
import org.sparklearts.multitarget.shadow.ShadowSyncException;
import org.sparklearts.multitarget.shadow.ShadowWorkspaces;
import org.sparklearts.multitarget.shadow.SyncReport;
import org.sparklearts.multitarget.target.Target;
import org.sparklearts.multitarget.target.TargetSelection;

import javax.swing.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Runs the game or a server for one chosen target. The primary target uses MCreator's own run actions. Additional targets
 * are regenerated if needed and run from their shadow workspace. Only one target runs at a time.
 */
public final class RunTargetAction {

	private static final Logger LOG = LogManager.getLogger("Multi-Target run");

	private static final AtomicReference<ShadowRuns.Handle> CURRENT = new AtomicReference<>();

	private RunTargetAction() {
	}

	public static boolean isRunning() {
		return CURRENT.get() != null;
	}

	/** Stops the shadow run that is in progress, if any. */
	public static void stop() {
		ShadowRuns.Handle handle = CURRENT.get();
		if (handle != null)
			handle.cancel();
	}

	/** The targets that can be run: the primary first, then the additional ones. */
	public static List<Target> choices(Workspace workspace) {
		List<Target> all = new java.util.ArrayList<>();
		TargetSelection.primary(workspace).ifPresent(all::add);
		all.addAll(TargetSelection.additional(workspace));
		return all;
	}

	public static void run(MCreator mcreator, Target target, ShadowRuns.Kind kind) {
		Workspace workspace = mcreator.getWorkspace();
		boolean isPrimary = target.generatorName().equals(workspace.getWorkspaceSettings().getCurrentGenerator());
		if (isPrimary) {
			if (kind == ShadowRuns.Kind.CLIENT)
				mcreator.getActionRegistry().runClient.doAction();
			else
				mcreator.getActionRegistry().runServer.doAction();
			return;
		}

		if (isRunning() || mcreator.getGradleConsole().getStatus() == GradleConsole.RUNNING) {
			JOptionPane.showMessageDialog(mcreator, L10N.t("plugin.multitarget.run.busy"),
					L10N.t("plugin.multitarget.run.title"), JOptionPane.INFORMATION_MESSAGE);
			return;
		}
		if (!TaskLock.tryAcquire()) {
			JOptionPane.showMessageDialog(mcreator, L10N.t("plugin.multitarget.busy"));
			return;
		}
		ShadowRuns.Handle handle = new ShadowRuns.Handle();
		if (!CURRENT.compareAndSet(null, handle)) {
			TaskLock.release();
			return;
		}

		mcreator.getGradleConsole().markRunning(); // locks MCreator's own Gradle buttons while this runs
		mcreator.showConsole();
		Thread thread = new Thread(() -> {
			Consumer<String> log = line -> mcreator.getGradleConsole().append(line);
			try {
				if (ShadowRuns.isStale(workspace, target)) {
					log.accept("[" + target.generatorName() + "] The workspace changed since this target was generated,"
							+ " generating it again");
					SyncReport report = ShadowWorkspaces.sync(workspace, target, log);
					if (!report.baseGenerated()) {
						log.accept("[" + target.generatorName() + "] Base files could not be generated, not starting");
						return;
					}
				}
				if (kind != ShadowRuns.Kind.CLIENT && !ensureEula(mcreator, workspace, target)) {
					log.accept("[" + target.generatorName() + "] The server was not started because the EULA was not accepted");
					return;
				}
				ShadowRuns.Outcome outcome = ShadowRuns.run(workspace, target, kind, log, handle);
				log.accept("[" + target.generatorName() + "] " + (outcome.success() ?
						"Finished" :
						outcome.cancelled() ? "Stopped" : "Failed: " + outcome.message()));
			} catch (ShadowSyncException e) {
				LOG.warn("Could not generate {} before running", target.generatorName(), e);
				log.accept("[" + target.generatorName() + "] " + e.getMessage());
			} catch (Exception e) {
				LOG.error("Run of {} stopped unexpectedly", target.generatorName(), e);
				log.accept("[" + target.generatorName() + "] " + e.getMessage());
			} finally {
				CURRENT.set(null);
				TaskLock.release();
				mcreator.getGradleConsole().markReady();
			}
		}, "Multi-Target run");
		thread.start();
	}

	/** Asks for the Minecraft EULA the way MCreator does and stores the answer in the target's run folder. */
	private static boolean ensureEula(MCreator mcreator, Workspace workspace, Target target) throws Exception {
		if (ShadowRuns.isEulaAccepted(workspace, target))
			return true;
		boolean[] accepted = { false };
		SwingUtilities.invokeAndWait(() -> {
			JOptionPane.showMessageDialog(mcreator, L10N.t("dialog.run_server_and_client.eula_intro"));
			DesktopUtils.browseSafe("https://www.minecraft.net/en-us/eula");
			Object[] options = { L10N.t("dialog.run_server_and_client.agree"),
					L10N.t("dialog.run_server_and_client.disagree") };
			int answer = JOptionPane.showOptionDialog(mcreator,
					L10N.t("dialog.run_server_and_client.eula_confirmation.message"),
					L10N.t("dialog.run_server_and_client.eula_confirmation.title"), JOptionPane.YES_NO_CANCEL_OPTION,
					JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
			accepted[0] = answer == 0;
		});
		if (accepted[0])
			ShadowRuns.acceptEula(workspace, target);
		return accepted[0];
	}
}
