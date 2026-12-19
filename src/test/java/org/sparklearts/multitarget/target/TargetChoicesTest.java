package org.sparklearts.multitarget.target;

import net.mcreator.generator.Generator;
import net.mcreator.integration.IntegrationTestSetup;
import net.mcreator.integration.TestWorkspaceDataProvider;
import net.mcreator.ui.MCreator;
import net.mcreator.workspace.Workspace;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.sparklearts.multitarget.ui.TargetSelectionDialog;

import java.io.File;
import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(IntegrationTestSetup.class) class TargetChoicesTest {

	private static Workspace workspace() throws Exception {
		File dir = Files.createTempDirectory("mt_choices").toFile();
		return TestWorkspaceDataProvider.createTestWorkspace(dir, Generator.GENERATOR_CACHE.get("neoforge-26.3"),
				false, false, null);
	}

	private static TargetChoices.Choice find(List<TargetChoices.Choice> choices, String name) {
		return choices.stream().filter(c -> c.generatorName().equals(name)).findFirst().orElseThrow();
	}

	@Test void choicesExcludePrimaryAndShowStoredSelection() throws Exception {
		Workspace workspace = workspace();
		TargetSelection.saveNames(workspace, List.of("neoforge-1.21.1", "fabric-26.3"));

		List<TargetChoices.Choice> choices = TargetChoices.of(workspace);
		assertTrue(choices.stream().noneMatch(c -> c.generatorName().equals("neoforge-26.3")));

		TargetChoices.Choice older = find(choices, "neoforge-1.21.1");
		assertTrue(older.installed());
		assertTrue(older.selected());
		assertEquals("NeoForge 1.21.1", older.label());

		TargetChoices.Choice missing = find(choices, "fabric-26.3");
		assertFalse(missing.installed());
		assertTrue(missing.selected());
		workspace.close();
	}

	@Test void unselectedInstalledTargetsAreOfferedUnticked() throws Exception {
		Workspace workspace = workspace();
		TargetChoices.Choice older = find(TargetChoices.of(workspace), "neoforge-1.21.1");
		assertTrue(older.installed());
		assertFalse(older.selected());
		workspace.close();
	}

	@Test void dialogReportsTickedTargetsIncludingMissingOnes() throws Exception {
		Workspace workspace = workspace();
		TargetSelection.saveNames(workspace, List.of("fabric-26.3"));
		MCreator mcreator = MCreator.create(null, workspace);

		TargetSelectionDialog dialog = new TargetSelectionDialog(mcreator);
		assertEquals(List.of("fabric-26.3"), dialog.selectedNames()); // a missing stored target is ticked
		dialog.dispose();
		workspace.close();
	}
}
