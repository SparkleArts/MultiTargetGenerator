package org.sparklearts.multitarget.override;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CodeOverridesTest {

	@Test void overrideReplacesTheSharedFileInThisShadowOnly(@TempDir Path tmp) throws Exception {
		Path shadowA = tmp.resolve("a"), shadowB = tmp.resolve("b"), over = tmp.resolve("over");
		for (Path s : new Path[] { shadowA, shadowB }) {
			Files.createDirectories(s.resolve("src/main/java"));
			Files.writeString(s.resolve("src/main/java/Util.java"), "shared");
		}
		Files.createDirectories(over.resolve("src/main/java"));
		Files.writeString(over.resolve("src/main/java/Util.java"), "special");
		Files.writeString(over.resolve("README.txt"), "note");

		List<String> applied = CodeOverrides.apply(over.toFile(), shadowA.toFile());

		assertEquals(List.of("src/main/java/Util.java"), applied);
		assertEquals("special", Files.readString(shadowA.resolve("src/main/java/Util.java")));
		assertEquals("shared", Files.readString(shadowB.resolve("src/main/java/Util.java")));
		assertFalse(new File(shadowA.toFile(), "README.txt").exists());
	}

	@Test void gradleBaseAndPathsOutsideTheShadowAreNeverWritten(@TempDir Path tmp) throws Exception {
		Path shadow = tmp.resolve("s"), over = tmp.resolve("over");
		Files.createDirectories(shadow);
		Files.createDirectories(over.resolve("gradle"));
		Files.writeString(over.resolve("build.gradle"), "x");
		Files.writeString(over.resolve("gradle/wrapper.txt"), "x");
		Files.writeString(over.resolve("data.txt"), "ok");

		List<String> applied = CodeOverrides.apply(over.toFile(), shadow.toFile());

		assertEquals(List.of("data.txt"), applied);
		assertFalse(Files.exists(shadow.resolve("build.gradle")));
	}

	@Test void missingFolderMeansNoOverrides(@TempDir Path tmp) throws Exception {
		assertTrue(CodeOverrides.apply(tmp.resolve("none").toFile(), tmp.toFile()).isEmpty());
		assertEquals(0, CodeOverrides.lastModified(tmp.resolve("none").toFile()));
	}

	@Test void generatedFileBecomesAnOverrideWithoutReplacingAnExistingOne(@TempDir Path tmp) throws Exception {
		Path shadow = tmp.resolve("s"), over = tmp.resolve("o");
		Files.createDirectories(shadow.resolve("src/main/java/a"));
		Files.writeString(shadow.resolve("src/main/java/a/Item.java"), "generated");
		Files.writeString(shadow.resolve("build.gradle"), "base");

		assertEquals(List.of("src/main/java/a/Item.java"), GeneratedFiles.list(shadow.toFile()));
		File created = GeneratedFiles.createOverride(shadow.toFile(), over.toFile(), "src/main/java/a/Item.java");
		assertEquals("generated", Files.readString(created.toPath()));

		Files.writeString(created.toPath(), "edited");
		GeneratedFiles.createOverride(shadow.toFile(), over.toFile(), "src/main/java/a/Item.java");
		assertEquals("edited", Files.readString(created.toPath()));
		assertTrue(GeneratedFiles.isOverridden(over.toFile(), "src/main/java/a/Item.java"));

		assertThrows(java.io.IOException.class,
				() -> GeneratedFiles.createOverride(shadow.toFile(), over.toFile(), "build.gradle"));
		assertThrows(java.io.IOException.class,
				() -> GeneratedFiles.createOverride(shadow.toFile(), over.toFile(), "src/../build.gradle"));
		assertTrue(GeneratedFiles.removeOverride(over.toFile(), "src/main/java/a/Item.java"));
	}

	@Test void filesAreGroupedByTheModElementThatGeneratedThem(@TempDir Path tmp) throws Exception {
		File ws = tmp.resolve("w.mcreator").toFile();
		Files.writeString(ws.toPath(), "{\"mod_elements\":[{\"name\":\"TestGem\",\"type\":\"item\",\"metadata\":{\"files\":["
				+ "\"src/main/java/a/TestGemItem.java\",\"src/main/resources/m/test_gem.json\",\"src/main/java/gone.java\"]}},"
				+ "{\"name\":\"Empty\",\"type\":\"recipe\",\"metadata\":{\"files\":[\"src/missing.json\"]}}],"
				+ "\"metadata\":{\"files\":[\"src/main/java/a/Mod.java\"]}}");
		var groups = FileGroups.of(ws, List.of("src/main/java/a/Mod.java", "src/main/java/a/TestGemItem.java",
				"src/main/resources/m/test_gem.json", "src/main/java/a/Loose.java"));

		assertEquals(List.of("TestGem (item)", FileGroups.BASE, FileGroups.OTHER), List.copyOf(groups.keySet()));
		assertEquals(List.of("src/main/java/a/TestGemItem.java", "src/main/resources/m/test_gem.json"),
				groups.get("TestGem (item)"));
		assertEquals(List.of("src/main/java/a/Mod.java"), groups.get(FileGroups.BASE));
		assertEquals(List.of("src/main/java/a/Loose.java"), groups.get(FileGroups.OTHER));
		assertEquals(List.of("src/x.java"), FileGroups.of(tmp.resolve("none").toFile(), List.of("src/x.java"))
				.get(FileGroups.OTHER));
	}

	@Test void removingAnOverrideAlsoRemovesFoldersItLeavesEmpty(@TempDir Path tmp) throws Exception {
		Path over = tmp.resolve("over");
		Files.createDirectories(over.resolve("src/main/java/a/item"));
		Files.createDirectories(over.resolve("src/main/java/a/block"));
		Files.writeString(over.resolve("src/main/java/a/item/Gem.java"), "x");
		Files.writeString(over.resolve("src/main/java/a/block/Ore.java"), "x");
		Files.writeString(over.resolve("README.txt"), "note");
		Files.writeString(tmp.resolve("outside.txt"), "keep");

		assertTrue(GeneratedFiles.removeOverride(over.toFile(), "src/main/java/a/item/Gem.java"));
		assertFalse(Files.exists(over.resolve("src/main/java/a/item")));
		// the sibling folder still has a file, so the walk up stops there
		assertTrue(Files.exists(over.resolve("src/main/java/a/block/Ore.java")));

		assertTrue(GeneratedFiles.removeOverride(over.toFile(), "src/main/java/a/block/Ore.java"));
		assertFalse(Files.exists(over.resolve("src")));
		// the override folder itself and its README stay
		assertTrue(Files.exists(over.resolve("README.txt")));

		// paths that leave the override folder, or point at it, change nothing
		assertFalse(GeneratedFiles.removeOverride(over.toFile(), "../outside.txt"));
		assertFalse(GeneratedFiles.removeOverride(over.toFile(), "."));
		assertTrue(Files.exists(tmp.resolve("outside.txt")));
		assertTrue(Files.isDirectory(over));
		assertFalse(GeneratedFiles.removeOverride(over.toFile(), "missing/File.java"));
	}
}
