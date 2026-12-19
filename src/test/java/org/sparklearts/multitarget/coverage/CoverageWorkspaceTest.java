package org.sparklearts.multitarget.coverage;

import net.mcreator.generator.Generator;
import net.mcreator.integration.IntegrationTestSetup;
import net.mcreator.integration.TestWorkspaceDataProvider;
import net.mcreator.ui.MCreator;
import net.mcreator.util.TestUtil;
import net.mcreator.workspace.Workspace;
import net.mcreator.workspace.elements.ModElement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.sparklearts.multitarget.target.Target;
import org.sparklearts.multitarget.target.TargetRegistry;
import org.sparklearts.multitarget.target.TargetSelection;
import org.sparklearts.multitarget.ui.CoverageMatrixDialog;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(IntegrationTestSetup.class) class CoverageWorkspaceTest {

	private static final String OLDER = "neoforge-1.21.1";

	private static Workspace workspaceWithSamples() throws Exception {
		TestUtil.enterTestingMode(() -> {});
		File dir = Files.createTempDirectory("mt_coverage").toFile();
		Workspace workspace = TestWorkspaceDataProvider.createTestWorkspace(dir,
				Generator.GENERATOR_CACHE.get("neoforge-26.3"), true, false, new Random(1));
		net.mcreator.generator.setup.WorkspaceGeneratorSetup.setupWorkspaceBase(workspace);
		TestWorkspaceDataProvider.provideAndGenerateSampleElements(new Random(1), workspace);
		return workspace;
	}

	@Test void exclusionsAreStoredPerElementAndSurviveReload() throws Exception {
		Workspace workspace = workspaceWithSamples();
		ModElement element = workspace.getModElements().iterator().next();
		assertTrue(ElementTargets.excluded(element).isEmpty());

		ElementTargets.setExcluded(element, List.of(OLDER, "fabric-26.3"));
		assertTrue(ElementTargets.isExcluded(element, TargetRegistry.installed(OLDER).orElseThrow()));
		workspace.getFileManager().saveWorkspaceDirectlyAndWait();
		String name = element.getName();
		workspace.close();

		Workspace reopened = Workspace.readFromFS(workspace.getFileManager().getWorkspaceFile(), null);
		assertEquals(java.util.Set.of(OLDER, "fabric-26.3"),
				ElementTargets.excluded(reopened.getModElementByName(name)));

		ElementTargets.setExcluded(reopened.getModElementByName(name), List.of());
		assertTrue(ElementTargets.excluded(reopened.getModElementByName(name)).isEmpty());
		reopened.close();
	}

	@Test void matrixCoversEveryElementAndTarget() throws Exception {
		Workspace workspace = workspaceWithSamples();
		Target older = TargetRegistry.installed(OLDER).orElseThrow();

		List<TargetCoverage.Row> rows = TargetCoverage.matrix(workspace, List.of(older));

		assertEquals(workspace.getModElements().size(), rows.size());
		for (TargetCoverage.Row row : rows) {
			TargetCoverage.Cell cell = row.cells().get(older);
			assertNotNull(cell, row.element().getName());
			if (cell.support() != TargetCoverage.Support.SUPPORTED)
				assertFalse(cell.notes().isEmpty(), row.element().getName() + " has no explanation");
		}
		long supported = rows.stream().filter(r -> r.cells().get(older).support() == TargetCoverage.Support.SUPPORTED)
				.count();
		System.out.println("[MT] matrix: " + supported + " of " + rows.size() + " fully supported on " + OLDER);
		assertTrue(supported > 0);
		workspace.close();
	}

	@Test void dialogSavesUntickedSupportedCellsAsExclusions() throws Exception {
		Workspace workspace = workspaceWithSamples();
		Target older = TargetRegistry.installed(OLDER).orElseThrow();
		TargetSelection.save(workspace, List.of(older));
		MCreator mcreator = MCreator.create(null, workspace);

		CoverageMatrixDialog dialog = new CoverageMatrixDialog(mcreator);
		List<TargetCoverage.Row> rows = TargetCoverage.matrix(workspace, List.of(older));
		int supportedRow = -1, unsupportedRow = -1;
		for (int i = 0; i < rows.size(); i++) {
			// the dialog lists elements in workspace order, same as the matrix
			TargetCoverage.Support s = rows.get(i).cells().get(older).support();
			if (s != TargetCoverage.Support.UNSUPPORTED && supportedRow < 0)
				supportedRow = i;
			if (s == TargetCoverage.Support.UNSUPPORTED && unsupportedRow < 0)
				unsupportedRow = i;
		}
		assertTrue(supportedRow >= 0);
		assertTrue(dialog.isTicked(supportedRow, older)); // everything starts ticked

		dialog.setTicked(supportedRow, older, false);
		if (unsupportedRow >= 0)
			dialog.setTicked(unsupportedRow, older, false);
		dialog.saveExclusions();

		assertTrue(ElementTargets.isExcluded(rows.get(supportedRow).element(), older));
		if (unsupportedRow >= 0) // unsupported cells are skipped anyway, nothing to store
			assertFalse(ElementTargets.isExcluded(rows.get(unsupportedRow).element(), older));
		dialog.dispose();
		workspace.close();
	}

	@Test void typeMissingInATargetIsReportedAsUnsupportedWithAReason() throws Exception {
		Workspace workspace = workspaceWithSamples();
		var newer = Generator.GENERATOR_CACHE.get("neoforge-26.3").getGeneratorStats();
		var older = Generator.GENERATOR_CACHE.get(OLDER).getGeneratorStats();
		var onlyNewer = newer.getSupportedModElementTypes().stream().filter(t -> !older.isModElementTypeCovered(t))
				.findFirst();
		org.junit.jupiter.api.Assumptions.assumeTrue(onlyNewer.isPresent(),
				"every 26.3 element type is also covered by 1.21.1, nothing to test");

		ModElement element = new ModElement(workspace, "OnlyNewer", onlyNewer.get());
		TargetCoverage.Cell cell = TargetCoverage.check(element, null, TargetRegistry.installed(OLDER).orElseThrow());

		assertEquals(TargetCoverage.Support.UNSUPPORTED, cell.support());
		assertTrue(cell.notes().getFirst().contains("does not support"), cell.notes().toString());
		workspace.close();
	}

	@Test void unknownTargetIsUnsupported() throws Exception {
		Workspace workspace = workspaceWithSamples();
		ModElement element = workspace.getModElements().iterator().next();
		TargetCoverage.Cell cell = TargetCoverage.check(element, null, Target.parse("fabric-26.3").orElseThrow());
		assertEquals(TargetCoverage.Support.UNSUPPORTED, cell.support());
		assertTrue(cell.notes().getFirst().contains("not installed"));
		workspace.close();
	}
}
