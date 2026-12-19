package org.sparklearts.multitarget.coverage;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CoveragePureTest {

	@Test void diffReportsChangedMissingAndNestedValues() {
		var primary = JsonParser.parseString(
				"{\"recipeType\":\"smelting\",\"same\":1,\"nested\":{\"a\":true},\"list\":[1,2],\"gone\":\"x\"}");
		var other = JsonParser.parseString(
				"{\"recipeType\":\"Crafting\",\"same\":1,\"nested\":{\"a\":false},\"list\":[1,3,4]}");

		List<String> changes = FieldChanges.diff(primary, other);

		assertTrue(changes.contains("recipeType: \"smelting\" -> \"Crafting\""), changes.toString());
		assertTrue(changes.contains("nested.a: true -> false"), changes.toString());
		assertTrue(changes.contains("list[1]: 2 -> 3"), changes.toString());
		assertTrue(changes.contains("list[2]: (missing) -> 4"), changes.toString());
		assertTrue(changes.contains("gone: \"x\" -> (missing)"), changes.toString());
		assertEquals(5, changes.size(), changes.toString());
	}

	@Test void identicalElementsHaveNoChanges() {
		var json = JsonParser.parseString("{\"a\":[{\"b\":1}],\"c\":null}");
		assertTrue(FieldChanges.diff(json, json.deepCopy()).isEmpty());
	}

	@Test void longChangeListsAreCut() {
		StringBuilder a = new StringBuilder("{"), b = new StringBuilder("{");
		for (int i = 0; i < 40; i++) {
			a.append("\"k").append(i).append("\":1,");
			b.append("\"k").append(i).append("\":2,");
		}
		a.append("\"end\":0}");
		b.append("\"end\":0}");
		List<String> changes = FieldChanges.diff(JsonParser.parseString(a.toString()),
				JsonParser.parseString(b.toString()));
		assertEquals(26, changes.size());
		assertEquals("... and 15 more", changes.getLast());
	}

	@Test void findsBlockAndShadowTypes() {
		String xml = "<xml><block type=\"event_trigger\" deletable=\"false\"><next><block type=\"text_print\">"
				+ "<value name=\"A\"><shadow type=\"math_number\"><field name=\"NUM\">1</field></shadow></value>"
				+ "</block></next></block></xml>";
		assertEquals(Set.of("event_trigger", "text_print", "math_number"), TargetCoverage.usedBlockTypes(xml));
		assertTrue(TargetCoverage.usedBlockTypes(null).isEmpty());
	}

	@Test void onlyDefinedBlocksWithoutTemplateAreMissing() {
		String xml = "<block type=\"a\"/><block type=\"b\"/><block type=\"c\"/><block type=\"builtin\"/>";
		Set<String> missing = TargetCoverage.missingBlocks(xml, Set.of("a", "b", "c"), Set.of("a"));
		assertEquals(Set.of("b", "c"), missing); // "builtin" is not an MCreator block, so it is not judged
	}
}
