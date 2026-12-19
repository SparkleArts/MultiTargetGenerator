package org.sparklearts.multitarget.target;

import net.mcreator.generator.Generator;
import net.mcreator.integration.IntegrationTestSetup;
import net.mcreator.integration.TestWorkspaceDataProvider;
import net.mcreator.workspace.Workspace;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Uses the generators installed in this MCreator and a real workspace file. */
@ExtendWith(IntegrationTestSetup.class) class TargetRegistryWorkspaceTest {

	private static List<String> names(List<Target> targets) {
		return targets.stream().map(Target::generatorName).toList();
	}

	@Test void installedListsCodeGeneratorsOnly() {
		List<String> installed = names(TargetRegistry.installed());
		assertTrue(installed.contains("neoforge-26.3"));
		assertTrue(installed.contains("neoforge-1.21.1"));
		assertTrue(installed.stream().noneMatch(n -> n.startsWith("datapack") || n.startsWith("resourcepack")
				|| n.startsWith("addon")), installed.toString());
		assertTrue(TargetRegistry.installed("neoforge-26.3").isPresent());
		assertTrue(TargetRegistry.installed("fabric-0.0").isEmpty());
	}

	@Test void selectionSurvivesSaveAndReload() throws Exception {
		File dir = Files.createTempDirectory("mt_selection").toFile();
		Workspace workspace = TestWorkspaceDataProvider.createTestWorkspace(dir,
				Generator.GENERATOR_CACHE.get("neoforge-26.3"), false, false, null);

		assertEquals("neoforge-26.3", TargetSelection.primary(workspace).orElseThrow().generatorName());
		assertTrue(TargetSelection.additional(workspace).isEmpty());

		Target older = TargetRegistry.installed("neoforge-1.21.1").orElseThrow();
		Target primary = TargetRegistry.installed("neoforge-26.3").orElseThrow();
		// the primary is not stored as an additional target
		TargetSelection.save(workspace, List.of(older, primary));
		assertEquals(List.of("neoforge-1.21.1"), names(TargetSelection.additional(workspace)));
		workspace.getFileManager().saveWorkspaceDirectlyAndWait();
		workspace.close();

		Workspace reopened = Workspace.readFromFS(new File(dir, "test_mod.mcreator"), null);
		assertEquals(List.of("neoforge-1.21.1"), names(TargetSelection.additional(reopened)));
		reopened.close();
	}

	@Test void uninstalledTargetsStayStoredButAreReportedMissing() throws Exception {
		File dir = Files.createTempDirectory("mt_missing").toFile();
		Workspace workspace = TestWorkspaceDataProvider.createTestWorkspace(dir,
				Generator.GENERATOR_CACHE.get("neoforge-26.3"), false, false, null);
		// a Fabric generator that is not installed here
		workspace.putMetadata(TargetSelection.METADATA_KEY, Stream.of("fabric-26.3", "neoforge-1.21.1").toList());

		assertEquals(List.of("fabric-26.3", "neoforge-1.21.1"), TargetSelection.storedNames(workspace));
		assertEquals(List.of("neoforge-1.21.1"), names(TargetSelection.additional(workspace)));
		assertEquals(List.of("fabric-26.3"), TargetSelection.missing(workspace));
		workspace.close();
	}
}
