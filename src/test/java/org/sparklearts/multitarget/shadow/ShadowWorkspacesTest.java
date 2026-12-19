package org.sparklearts.multitarget.shadow;

import net.mcreator.generator.Generator;
import net.mcreator.gradle.GradleUtils;
import net.mcreator.integration.IntegrationTestSetup;
import net.mcreator.integration.TestWorkspaceDataProvider;
import net.mcreator.util.TestUtil;
import net.mcreator.workspace.Workspace;
import net.mcreator.workspace.elements.ModElement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.sparklearts.multitarget.target.Target;
import org.sparklearts.multitarget.target.TargetRegistry;
import org.sparklearts.multitarget.target.TargetSelection;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(IntegrationTestSetup.class) class ShadowWorkspacesTest {

	private static final String PRIMARY = "neoforge-26.3";
	private static final String SHADOW = "neoforge-1.21.1";

	private static Workspace primaryWithSamples() throws Exception {
		// production MCreator only logs values a target does not allow; the test setup would fail on them
		TestUtil.enterTestingMode(() -> {});
		File dir = Files.createTempDirectory("mt_shadows").toFile();
		Workspace primary = TestWorkspaceDataProvider.createTestWorkspace(dir,
				Generator.GENERATOR_CACHE.get(PRIMARY), true, false, new Random(1));
		net.mcreator.generator.setup.WorkspaceGeneratorSetup.setupWorkspaceBase(primary);
		assertTrue(primary.getGenerator().generateBase());
		TestWorkspaceDataProvider.provideAndGenerateSampleElements(new Random(1), primary);
		return primary;
	}

	private static String read(File f) throws Exception {
		return Files.readString(f.toPath(), StandardCharsets.UTF_8);
	}

	@Test void syncBuildsAShadowWithTheTargetGeneratorAndReportsProblems() throws Exception {
		Workspace primary = primaryWithSamples();
		Target target = TargetRegistry.installed(SHADOW).orElseThrow();
		List<String> log = new ArrayList<>();

		SyncReport report = ShadowWorkspaces.sync(primary, target, log::add);

		File dir = ShadowWorkspaces.shadowDir(primary, target);
		assertEquals(new File(primary.getWorkspaceFolder(), ".mcreator/multitarget/" + SHADOW), dir);
		assertTrue(report.baseGenerated());
		assertTrue(report.count(SyncReport.Status.GENERATED) > 30, report.summary());
		// the two recipe elements cannot be generated for 1.21.1: reported with a reason, not thrown
		List<String> failed = report.elements().stream().filter(e -> e.status() == SyncReport.Status.FAILED)
				.map(SyncReport.ElementResult::name).toList();
		assertTrue(failed.contains("ExampleRecipe1"), failed.toString());
		assertTrue(report.elements().stream().filter(e -> e.status() == SyncReport.Status.FAILED)
				.noneMatch(e -> e.detail().isBlank()));
		assertTrue(report.hasProblems());
		assertTrue(log.stream().anyMatch(l -> l.startsWith("[" + SHADOW + "] ")));
		assertTrue(log.stream().anyMatch(l -> l.contains("Gradle sync")));

		// shadow has its own Gradle base and generated code for the target
		assertTrue(new File(dir, "build.gradle").isFile());
		assertTrue(read(new File(dir, "build.gradle")).contains("21.1."), "1.21.1 NeoForge base file");
		assertTrue(new File(dir, "src/main/java").isDirectory());

		// the primary was not switched and does not know about the shadow generator
		String primaryJson = read(primary.getFileManager().getWorkspaceFile());
		assertTrue(primaryJson.contains(PRIMARY));
		assertFalse(primaryJson.contains(SHADOW));
		assertEquals(PRIMARY, primary.getGenerator().getGeneratorName());
		// the shadow is a single-target workspace
		assertFalse(read(new File(dir, "test_mod.mcreator")).contains("multitarget_targets"));

		primary.close();
	}

	@Test void resyncReplacesTheShadowAndTheShadowBuilds() throws Exception {
		Workspace primary = primaryWithSamples();
		Target target = TargetRegistry.installed(SHADOW).orElseThrow();
		File dir = ShadowWorkspaces.shadowDir(primary, target);

		ShadowWorkspaces.sync(primary, target, line -> {});
		File procedureFile = new File(dir, "src/main/java/net/mcreator/test_mod/procedures/entity1Procedure.java");
		assertTrue(procedureFile.isFile(), "procedure generated in the shadow");

		// removing an element in the primary removes it from the shadow on the next sync
		ModElement entity1 = primary.getModElementByName("entity1");
		assertNotNull(entity1);
		primary.removeModElement(entity1);
		ShadowWorkspaces.sync(primary, target, line -> {});
		assertFalse(procedureFile.isFile(), "stale procedure removed from the shadow");

		// the synced shadow compiles with its own Gradle project
		Workspace shadow = Workspace.readFromFS(new File(dir, "test_mod.mcreator"), null);
		var connection = GradleUtils.getGradleProjectConnection(shadow);
		GradleUtils.getGradleTaskLauncher(shadow.getGeneratorConfiguration(), connection, "build").run();
		File[] jars = new File(dir, "build/libs").listFiles((d, n) -> n.endsWith(".jar"));
		assertNotNull(jars);
		assertTrue(jars.length > 0, "shadow produced a jar");
		shadow.close();
		primary.close();
	}

	@Test void refusesThePrimaryAndUninstalledTargets() throws Exception {
		Workspace primary = primaryWithSamples();
		Target same = TargetRegistry.installed(PRIMARY).orElseThrow();
		assertThrows(ShadowSyncException.class, () -> ShadowWorkspaces.sync(primary, same, line -> {}));
		Target missing = Target.parse("fabric-26.3").orElseThrow();
		assertThrows(ShadowSyncException.class, () -> ShadowWorkspaces.sync(primary, missing, line -> {}));
		assertTrue(TargetSelection.additional(primary).isEmpty());
		primary.close();
	}

	@Test void switchedOffElementsAreLeftOutAndChangedValuesAreReported() throws Exception {
		Workspace primary = primaryWithSamples();
		Target target = TargetRegistry.installed(SHADOW).orElseThrow();
		ModElement entity1 = primary.getModElementByName("entity1");
		org.sparklearts.multitarget.coverage.ElementTargets.setExcluded(entity1, List.of(SHADOW));

		SyncReport report = ShadowWorkspaces.sync(primary, target, line -> {});

		SyncReport.ElementResult excluded = report.elements().stream().filter(e -> e.name().equals("entity1"))
				.findFirst().orElseThrow();
		assertEquals(SyncReport.Status.EXCLUDED, excluded.status());
		assertFalse(excluded.isProblem());
		File dir = ShadowWorkspaces.shadowDir(primary, target);
		assertFalse(new File(dir, "src/main/java/net/mcreator/test_mod/procedures/entity1Procedure.java").exists());
		assertTrue(new File(dir, "src/main/java/net/mcreator/test_mod/procedures/entity2Procedure.java").isFile());

		// the recipes lose their recipe type on this target, and the report says so
		SyncReport.ElementResult recipe = report.elements().stream().filter(e -> e.name().equals("ExampleRecipe1"))
				.findFirst().orElseThrow();
		System.out.println("[MT] ExampleRecipe1 changes: " + recipe.changes());
		assertFalse(recipe.changes().isEmpty());
		assertTrue(recipe.isProblem());
		assertTrue(report.summary().contains("1 switched off"), report.summary());

		// the primary still has the element
		assertNotNull(primary.getModElementByName("entity1"));
		primary.close();
	}

	@Test void overrideFileReplacesGeneratedCodeOfThatTargetOnly() throws Exception {
		Workspace primary = primaryWithSamples();
		Target target = TargetRegistry.installed(SHADOW).orElseThrow();
		File over = new File(org.sparklearts.multitarget.override.CodeOverrides.folder(primary, target),
				"src/main/java/override/Special.java");
		over.getParentFile().mkdirs();
		Files.writeString(over.toPath(), "package override; public class Special {}", StandardCharsets.UTF_8);

		List<String> log = new ArrayList<>();
		ShadowWorkspaces.sync(primary, target, log::add);

		File dir = ShadowWorkspaces.shadowDir(primary, target);
		assertTrue(new File(dir, "src/main/java/override/Special.java").isFile());
		assertTrue(log.stream().anyMatch(l -> l.contains("Applied 1 override file(s)")), log.toString());
		assertFalse(new File(primary.getWorkspaceFolder(), "src/main/java/override/Special.java").exists());
		primary.close();
	}

	@Test void statusRowsFollowTheShadowState() throws Exception {
		Workspace primary = primaryWithSamples();
		Target target = TargetRegistry.installed(SHADOW).orElseThrow();
		Target main = TargetSelection.primary(primary).orElseThrow();
		var before = org.sparklearts.multitarget.status.TargetStatus.rows(primary, main, List.of(target));
		assertEquals(org.sparklearts.multitarget.status.TargetStatus.Shadow.PRIMARY, before.get(0).shadow());
		assertEquals(org.sparklearts.multitarget.status.TargetStatus.Shadow.NOT_GENERATED, before.get(1).shadow());

		SyncReport report = ShadowWorkspaces.sync(primary, target, l -> {});
		org.sparklearts.multitarget.status.TargetStatus.recordGenerate(primary, report);
		var after = org.sparklearts.multitarget.status.TargetStatus.rows(primary, main, List.of(target));
		assertEquals(org.sparklearts.multitarget.status.TargetStatus.Shadow.UP_TO_DATE, after.get(1).shadow());
		assertFalse(after.get(1).lastGenerate().isBlank());

		File over = new File(org.sparklearts.multitarget.override.CodeOverrides.folder(primary, target), "data.txt");
		over.getParentFile().mkdirs();
		Files.writeString(over.toPath(), "x");
		over.setLastModified(System.currentTimeMillis() + 5000);
		var edited = org.sparklearts.multitarget.status.TargetStatus.rows(primary, main, List.of(target));
		assertEquals(org.sparklearts.multitarget.status.TargetStatus.Shadow.OUT_OF_DATE, edited.get(1).shadow());
		assertEquals(1, edited.get(1).overrideFiles());
		primary.close();
	}

	// dev-only regression for missing imports in init/ registry files; set MULTITARGET_REAL_WORKSPACE to a NeoForge workspace named multitargettest with a block TestBlock and an item TestGem
	@Test void registryFilesImportElementClassesInARealWorkspace() throws Exception {
		File real = new File(System.getenv().getOrDefault("MULTITARGET_REAL_WORKSPACE", "no-such-folder"));
		org.junit.jupiter.api.Assumptions.assumeTrue(real.isDirectory());
		TestUtil.enterTestingMode(() -> {});
		File dir = Files.createTempDirectory("mt_real").toFile();
		org.apache.commons.io.FileUtils.copyDirectory(real, dir, f -> !f.getParentFile().equals(real)
				|| !java.util.Set.of(".mcreator", ".gradle", "build", "run").contains(f.getName()));
		Workspace primary = Workspace.readFromFS(new File(dir, "multitargettest.mcreator"), null);
		Target target = TargetRegistry.installed(SHADOW).orElseThrow();
		SyncReport rep = ShadowWorkspaces.sync(primary, target, l -> {});
		File init = new File(ShadowWorkspaces.shadowDir(primary, target),
				"src/main/java/net/mcreator/multitargettest/init/MultitargettestModBlocks.java");
		assertTrue(read(init).contains("import net.mcreator.multitargettest.block.TestBlockBlock;"));
		primary.close();
	}
}
