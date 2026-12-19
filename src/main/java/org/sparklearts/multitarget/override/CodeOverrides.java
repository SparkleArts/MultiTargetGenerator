package org.sparklearts.multitarget.override;

import net.mcreator.workspace.Workspace;
import org.sparklearts.multitarget.target.Target;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Per-target override folder. Files in {@code <workspace>/multitarget-overrides/<generator>/} mirror the workspace root
 * (for example {@code src/main/java/com/x/Util.java}) and are copied over the generated shadow of that target only.
 */
public final class CodeOverrides {

	public static final String FOLDER = "multitarget-overrides";

	/** Root entries that are never overwritten: the shadow's own Gradle base and workspace files. */
	private static final Set<String> PROTECTED = Set.of(".gradle", ".mcreator", "build", "lib", "gradle", "run",
			"build.gradle", "settings.gradle", "gradle.properties", "gradlew", "gradlew.bat");

	private CodeOverrides() {
	}

	public static File folder(Workspace primary, Target target) {
		return new File(primary.getWorkspaceFolder(), FOLDER + "/" + target.generatorName());
	}

	/** Creates the folder with a short note so the user can see what it is for. */
	public static File ensureFolder(Workspace primary, Target target) throws IOException {
		File dir = folder(primary, target);
		Files.createDirectories(dir.toPath());
		File note = new File(dir, "README.txt");
		if (!note.exists())
			Files.writeString(note.toPath(), "Files here replace the generated files of " + target.generatorName()
					+ " only.\nUse the same path as in the workspace, for example src/main/java/<package>/<File>.java.\n"
					+ "They are copied over the shadow workspace each time it is generated.\n", StandardCharsets.UTF_8);
		return dir;
	}

	/** Relative paths (with '/') of the files that would be applied. Empty if there is no folder. */
	public static List<String> files(File overrideDir) throws IOException {
		if (!overrideDir.isDirectory())
			return List.of();
		Path root = overrideDir.toPath();
		List<String> result = new ArrayList<>();
		try (Stream<Path> walk = Files.walk(root)) {
			for (Path p : (Iterable<Path>) walk.filter(Files::isRegularFile)::iterator) {
				String rel = root.relativize(p).toString().replace(File.separatorChar, '/');
				if (!isIgnored(rel))
					result.add(rel);
			}
		}
		return result;
	}

	/** Copies the override files over the shadow and returns the relative paths of what was replaced or added. */
	public static List<String> apply(File overrideDir, File shadowDir) throws IOException {
		List<String> applied = new ArrayList<>();
		Path shadowRoot = shadowDir.toPath().toAbsolutePath().normalize();
		for (String rel : files(overrideDir)) {
			Path dest = shadowRoot.resolve(rel).normalize();
			if (!dest.startsWith(shadowRoot))
				continue; // never write outside the shadow
			String first = rel.contains("/") ? rel.substring(0, rel.indexOf('/')) : rel;
			if (PROTECTED.contains(first) || rel.endsWith(".mcreator") && !rel.contains("/"))
				continue;
			Files.createDirectories(dest.getParent());
			Files.copy(overrideDir.toPath().resolve(rel), dest, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			applied.add(rel);
		}
		return applied;
	}

	/** Latest change time of any applicable override file, or 0. */
	public static long lastModified(File overrideDir) {
		try {
			long newest = 0;
			for (String rel : files(overrideDir))
				newest = Math.max(newest, new File(overrideDir, rel).lastModified());
			return newest;
		} catch (IOException e) {
			return 0;
		}
	}

	private static boolean isIgnored(String rel) {
		return rel.equals("README.txt");
	}
}
