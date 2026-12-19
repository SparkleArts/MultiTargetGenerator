package org.sparklearts.multitarget.target;

import net.mcreator.generator.GeneratorFlavor;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class TargetTest {

	private static Target t(String name) {
		return Target.parse(name).orElseThrow();
	}

	@Test void parsesFlavorAndVersion() {
		Target target = t("neoforge-26.3");
		assertEquals(GeneratorFlavor.NEOFORGE, target.flavor());
		assertEquals("26.3", target.minecraftVersion());
		assertEquals("NeoForge 26.3", target.displayName());
		assertEquals("Fabric 1.21.1", t("fabric-1.21.1").displayName());
	}

	@Test void rejectsInvalidNames() {
		assertTrue(Target.parse(null).isEmpty());
		assertTrue(Target.parse("neoforge").isEmpty());
		assertTrue(Target.parse("neoforge-").isEmpty());
		assertTrue(Target.parse("unknownloader-1.21.1").isEmpty());
	}

	@Test void ordersNewestVersionFirstThenLoader() {
		List<Target> sorted = Stream.of("forge-1.20.1", "neoforge-1.21.1", "fabric-26.3", "neoforge-26.3",
				"neoforge-26.1.2", "fabric-1.21.1").map(TargetTest::t).sorted().toList();
		assertEquals(List.of("fabric-26.3", "neoforge-26.3", "neoforge-26.1.2", "fabric-1.21.1", "neoforge-1.21.1",
				"forge-1.20.1"), sorted.stream().map(Target::generatorName).toList());
	}

	@Test void versionsCompareNumerically() {
		// 1.9 is older than 1.21, plain text comparison would get this wrong
		assertTrue(Target.compareVersionsDescending("1.21", "1.9") < 0);
		assertEquals(0, Target.compareVersionsDescending("1.21", "1.21.0"));
	}

	@Test void onlyCodeLoadersAreOffered() {
		List<Target> all = Stream.of("neoforge-26.3", "datapack-26.3.x", "resourcepack-26.3.x", "addon-26.5x",
				"fabric-26.3", "spigot-1.21.1", "paper-1.21.1").map(TargetTest::t).toList();
		assertEquals(List.of("fabric-26.3", "neoforge-26.3"),
				TargetRegistry.codeTargets(all).stream().map(Target::generatorName).toList());
	}

	@Test void selectionDropsPrimaryDuplicatesAndInvalidNames() {
		List<String> result = TargetSelection.normalize("neoforge-26.3",
				List.of("neoforge-1.21.1", "neoforge-26.3", "fabric-26.3", "neoforge-1.21.1", "nonsense", ""));
		assertEquals(List.of("fabric-26.3", "neoforge-1.21.1"), result);
	}
}
