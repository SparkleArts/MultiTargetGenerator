package org.sparklearts.multitarget.run;

import net.mcreator.generator.Generator;
import net.mcreator.integration.IntegrationTestSetup;
import net.mcreator.integration.TestWorkspaceDataProvider;
import net.mcreator.util.TestUtil;
import net.mcreator.workspace.Workspace;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.sparklearts.multitarget.shadow.ShadowWorkspaces;
import org.sparklearts.multitarget.target.Target;
import org.sparklearts.multitarget.target.TargetRegistry;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(IntegrationTestSetup.class) class ShadowRunsTest {

	private static final String SHADOW = "neoforge-1.21.1";

	@Test void tasksFollowTheRunKind() {
		assertArrayEquals(new String[] { "runClient" }, ShadowRuns.tasks(ShadowRuns.Kind.CLIENT, "runClient", "runServer"));
		assertArrayEquals(new String[] { "runServer" }, ShadowRuns.tasks(ShadowRuns.Kind.SERVER, "runClient", "runServer"));
		assertArrayEquals(new String[] { "runServer", "runClient" },
				ShadowRuns.tasks(ShadowRuns.Kind.SERVER_AND_CLIENT, "runClient", "runServer"));
		assertArrayEquals(new String[] { "runServer" },
				ShadowRuns.tasks(ShadowRuns.Kind.SERVER_AND_CLIENT, null, "runServer"));
	}

	@Test void shadowIsStaleWhenThePrimaryWasSavedLater() throws Exception {
		File dir = Files.createTempDirectory("mt_stale").toFile();
		File primary = new File(dir, "primary.mcreator");
		File shadow = new File(dir, "shadow.mcreator");
		Files.writeString(primary.toPath(), "{}");
		assertTrue(ShadowRuns.isStale(primary, shadow), "no shadow file yet");

		Files.writeString(shadow.toPath(), "{}");
		primary.setLastModified(System.currentTimeMillis() - 60_000);
		shadow.setLastModified(System.currentTimeMillis());
		assertFalse(ShadowRuns.isStale(primary, shadow));

		primary.setLastModified(System.currentTimeMillis() + 60_000);
		assertTrue(ShadowRuns.isStale(primary, shadow));
	}

	@Test void runOfATargetThatWasNeverGeneratedFails() throws Exception {
		Workspace primary = primaryWithSamples();
		Target target = TargetRegistry.installed(SHADOW).orElseThrow();

		ShadowRuns.Outcome outcome = ShadowRuns.run(primary, target, ShadowRuns.Kind.CLIENT, line -> {},
				new ShadowRuns.Handle());

		assertFalse(outcome.success());
		assertFalse(outcome.cancelled());
		assertTrue(outcome.message().contains("not been generated"), outcome.message());
		primary.close();
	}

	@Test void serverRunsFromTheShadowAndCanBeStopped() throws Exception {
		Workspace primary = primaryWithSamples();
		Target target = TargetRegistry.installed(SHADOW).orElseThrow();
		ShadowWorkspaces.sync(primary, target, line -> {});
		assertFalse(ShadowRuns.isEulaAccepted(primary, target));
		ShadowRuns.acceptEula(primary, target);
		assertTrue(ShadowRuns.isEulaAccepted(primary, target));

		List<String> log = new CopyOnWriteArrayList<>();
		ShadowRuns.Handle handle = new ShadowRuns.Handle();
		AtomicReference<ShadowRuns.Outcome> outcome = new AtomicReference<>();
		Thread runner = new Thread(() -> outcome.set(
				ShadowRuns.run(primary, target, ShadowRuns.Kind.SERVER, log::add, handle)), "test-server-run");
		runner.start();

		// wait for the server to finish starting, then stop it
		long deadline = System.currentTimeMillis() + 8 * 60_000;
		while (runner.isAlive() && System.currentTimeMillis() < deadline
				&& log.stream().noneMatch(l -> l.contains("Done ("))) {
			Thread.sleep(500);
		}
		boolean started = log.stream().anyMatch(l -> l.contains("Done ("));
		handle.cancel();
		runner.join(120_000);

		System.out.println("[MT] server log tail: " + log.subList(Math.max(0, log.size() - 6), log.size()));
		assertTrue(started, "server did not finish starting");
		assertFalse(runner.isAlive(), "run did not stop after cancel");
		assertTrue(outcome.get().cancelled(), String.valueOf(outcome.get()));
		assertTrue(log.stream().allMatch(l -> l.startsWith("[" + SHADOW + "] ")));
		// the server used the shadow's own run folder
		assertTrue(new File(ShadowWorkspaces.shadowDir(primary, target), "run").isDirectory());
		assertTrue(new File(ShadowWorkspaces.shadowDir(primary, target), "run/eula.txt").isFile());
		// the primary run folder (sample files from the test data only) was not used by the shadow run
		assertFalse(new File(primary.getWorkspaceFolder(), "run/eula.txt").exists());
		assertFalse(new File(primary.getWorkspaceFolder(), "run/logs").exists());
		primary.close();
	}

	private static Workspace primaryWithSamples() throws Exception {
		TestUtil.enterTestingMode(() -> {});
		File dir = Files.createTempDirectory("mt_runs").toFile();
		Workspace primary = TestWorkspaceDataProvider.createTestWorkspace(dir,
				Generator.GENERATOR_CACHE.get("neoforge-26.3"), true, false, new Random(1));
		net.mcreator.generator.setup.WorkspaceGeneratorSetup.setupWorkspaceBase(primary);
		assertTrue(primary.getGenerator().generateBase());
		TestWorkspaceDataProvider.provideAndGenerateSampleElements(new Random(1), primary);
		return primary;
	}
}
