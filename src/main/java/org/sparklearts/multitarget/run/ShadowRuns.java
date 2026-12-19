package org.sparklearts.multitarget.run;

import net.mcreator.generator.GeneratorConfiguration;
import net.mcreator.gradle.GradleUtils;
import net.mcreator.minecraft.MinecraftOptionsUtils;
import net.mcreator.minecraft.ServerUtil;
import net.mcreator.preferences.PreferencesManager;
import net.mcreator.ui.init.L10N;
import net.mcreator.workspace.Workspace;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.gradle.tooling.BuildCancelledException;
import org.gradle.tooling.CancellationTokenSource;
import org.gradle.tooling.GradleConnector;
import org.gradle.tooling.ProjectConnection;
import org.sparklearts.multitarget.override.CodeOverrides;
import org.sparklearts.multitarget.shadow.LineSink;
import org.sparklearts.multitarget.shadow.ShadowWorkspaces;
import org.sparklearts.multitarget.target.Target;

import java.io.File;
import java.util.function.Consumer;

/**
 * Starts Minecraft from a target's shadow workspace with that target's own Gradle run task, so every target keeps its own
 * run folder (worlds, options, logs). Output goes to the caller's log, normally MCreator's Gradle console.
 * <p>
 * Blocks until the game or server ends and must not run on the Swing thread. Only one target is run at a time.
 */
public final class ShadowRuns {

	private static final Logger LOG = LogManager.getLogger("Multi-Target runs");

	public enum Kind {
		CLIENT, SERVER_AND_CLIENT, SERVER
	}

	/** Lets the caller stop a run that is in progress. */
	public static final class Handle {

		private final CancellationTokenSource source = GradleConnector.newCancellationTokenSource();

		public void cancel() {
			source.cancel();
		}
	}

	public record Outcome(boolean success, boolean cancelled, String message) {

		static Outcome ok() {
			return new Outcome(true, false, "");
		}

		static Outcome stopped() {
			return new Outcome(false, true, "Stopped");
		}

		static Outcome failed(String message) {
			return new Outcome(false, false, message);
		}
	}

	private ShadowRuns() {
	}

	/** True if the primary workspace was saved after the shadow was last generated, so the shadow is out of date. */
	public static boolean isStale(File primaryWorkspaceFile, File shadowWorkspaceFile) {
		return !shadowWorkspaceFile.isFile() || primaryWorkspaceFile.lastModified() > shadowWorkspaceFile.lastModified();
	}

	public static boolean isStale(Workspace primary, Target target) {
		File shadowFile = new File(ShadowWorkspaces.shadowDir(primary, target),
				primary.getFileManager().getWorkspaceFile().getName());
		// edited override files make the shadow out of date too
		return isStale(primary.getFileManager().getWorkspaceFile(), shadowFile) || shadowFile.isFile()
				&& CodeOverrides.lastModified(CodeOverrides.folder(primary, target)) > shadowFile.lastModified();
	}

	/** Gradle tasks for a run. SERVER_AND_CLIENT does what MCreator's "run server and client" does. */
	static String[] tasks(Kind kind, String clientTask, String serverTask) {
		if (kind != Kind.CLIENT && serverTask != null)
			return kind == Kind.SERVER_AND_CLIENT && clientTask != null ? new String[] { serverTask, clientTask } :
					new String[] { serverTask };
		return new String[] { clientTask };
	}

	/** Whether the Minecraft EULA has been accepted for the target's server run folder. */
	public static boolean isEulaAccepted(Workspace primary, Target target) {
		Workspace shadow = open(primary, target);
		try {
			return ServerUtil.isEULAAccepted(shadow);
		} finally {
			shadow.close();
		}
	}

	public static void acceptEula(Workspace primary, Target target) {
		Workspace shadow = open(primary, target);
		try {
			shadow.getFolderManager().getServerRunDir().mkdirs();
			ServerUtil.acceptEULA(shadow);
		} finally {
			shadow.close();
		}
	}

	public static Outcome run(Workspace primary, Target target, Kind kind, Consumer<String> log, Handle handle) {
		Consumer<String> out = line -> log.accept("[" + target.generatorName() + "] " + line);
		File dir = ShadowWorkspaces.shadowDir(primary, target);
		if (!new File(dir, primary.getFileManager().getWorkspaceFile().getName()).isFile())
			return Outcome.failed("The target has not been generated yet");

		Workspace shadow = null;
		try {
			shadow = open(primary, target);
			GeneratorConfiguration config = shadow.getGeneratorConfiguration();
			String clientTask = config.getGradleTaskFor("run_client");
			String serverTask = config.getGradleTaskFor("run_server");
			if (kind == Kind.CLIENT && clientTask == null)
				return Outcome.failed(target.displayName() + " has no client run task");
			if (kind != Kind.CLIENT && serverTask == null)
				return Outcome.failed(target.displayName() + " has no server run task");

			shadow.getGenerator().runResourceSetupTasks();
			if (PreferencesManager.PREFERENCES.gradle.passLangToMinecraft.get())
				MinecraftOptionsUtils.setLangTo(shadow, L10N.getLocaleString());

			ProjectConnection connection = GradleUtils.getGradleProjectConnection(shadow);
			if (connection == null)
				return Outcome.failed("No Gradle connection for the target");

			var launcher = GradleUtils.getGradleTaskLauncher(config, connection, tasks(kind, clientTask, serverTask));
			LineSink sink = new LineSink(out);
			launcher.setStandardOutput(sink);
			launcher.setStandardError(sink);
			launcher.withCancellationToken(handle.source.token());
			try {
				launcher.run();
				return Outcome.ok();
			} catch (BuildCancelledException e) {
				return Outcome.stopped();
			} catch (Exception e) {
				LOG.warn("Run of {} failed", target.generatorName(), e);
				return Outcome.failed(firstLine(e.getMessage()));
			} finally {
				sink.flush();
			}
		} catch (Exception e) {
			LOG.warn("Could not start {}", target.generatorName(), e);
			return Outcome.failed(firstLine(e.getMessage()));
		} finally {
			if (shadow != null)
				shadow.close();
		}
	}

	private static Workspace open(Workspace primary, Target target) {
		try {
			return Workspace.readFromFS(new File(ShadowWorkspaces.shadowDir(primary, target),
					primary.getFileManager().getWorkspaceFile().getName()), null);
		} catch (Exception e) {
			throw new IllegalStateException("Could not open the " + target.displayName() + " workspace", e);
		}
	}

	private static String firstLine(String message) {
		if (message == null || message.isBlank())
			return "Run failed";
		int newline = message.indexOf('\n');
		return newline < 0 ? message : message.substring(0, newline);
	}
}
