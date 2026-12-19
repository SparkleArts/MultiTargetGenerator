package org.sparklearts.multitarget.ui;

import org.junit.jupiter.api.Test;
import org.sparklearts.multitarget.shadow.SyncReport;
import org.sparklearts.multitarget.target.Target;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GenerateTargetsActionTest {

	private static SyncReport report(boolean base, SyncReport.ElementResult... elements) {
		return new SyncReport(Target.parse("neoforge-1.21.1").orElseThrow(), new File("x"), base, List.of(elements));
	}

	@Test void summaryListsOnlyProblemsAndErrors() {
		SyncReport report = report(true, new SyncReport.ElementResult("Block1", "block", SyncReport.Status.GENERATED, ""),
				new SyncReport.ElementResult("Recipe1", "recipe", SyncReport.Status.FAILED, "NullPointerException"));
		String text = GenerateTargetsAction.summary(List.of(report), List.of("Fabric 26.3: not installed"));

		assertTrue(text.contains("NeoForge 1.21.1: 1 generated, 0 unsupported, 0 code-locked, 1 failed"), text);
		assertTrue(text.contains("Recipe1 (failed): NullPointerException"), text);
		assertFalse(text.contains("Block1"), text);
		assertTrue(text.contains("Fabric 26.3: not installed"), text);
		assertTrue(report.hasProblems());
	}

	@Test void cleanReportHasNoProblems() {
		SyncReport clean = report(true, new SyncReport.ElementResult("Block1", "block", SyncReport.Status.GENERATED, ""));
		assertFalse(clean.hasProblems());
		assertTrue(report(false).hasProblems()); // missing base files count as a problem
	}

	@Test void longProblemListsAreCut() {
		SyncReport.ElementResult[] many = new SyncReport.ElementResult[25];
		for (int i = 0; i < many.length; i++)
			many[i] = new SyncReport.ElementResult("E" + i, "item", SyncReport.Status.UNSUPPORTED, "no");
		String text = GenerateTargetsAction.summary(List.of(report(true, many)), List.of());
		assertTrue(text.contains("... and 5 more"), text);
	}
}
