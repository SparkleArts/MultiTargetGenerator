package org.sparklearts.multitarget.override;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.stream.Stream;

/** The source files generated in a target's shadow, and turning one of them into an override. */
public final class GeneratedFiles {

	private GeneratedFiles() {
	}

	/** Paths relative to the shadow (with '/') of all generated files under src/, sorted. */
	public static List<String> list(File shadowDir) throws IOException {
		Path src = new File(shadowDir, "src").toPath();
		if (!Files.isDirectory(src))
			return List.of();
		Path root = shadowDir.toPath();
		try (Stream<Path> walk = Files.walk(src)) {
			return walk.filter(Files::isRegularFile).map(p -> root.relativize(p).toString().replace(File.separatorChar, '/'))
					.sorted().toList();
		}
	}

	/**
	 * Copies the generated file into the override folder, unless an override already exists, and returns the override
	 * file. Only files under src/ of the shadow can be used.
	 */
	public static File createOverride(File shadowDir, File overrideDir, String relativePath) throws IOException {
		Path shadowRoot = shadowDir.toPath().toAbsolutePath().normalize();
		Path source = shadowRoot.resolve(relativePath).normalize();
		if (!source.startsWith(shadowRoot.resolve("src")) || !Files.isRegularFile(source))
			throw new IOException("Not a generated source file: " + relativePath);
		Path dest = overrideDir.toPath().toAbsolutePath().normalize().resolve(relativePath).normalize();
		if (!dest.startsWith(overrideDir.toPath().toAbsolutePath().normalize()))
			throw new IOException("Invalid path: " + relativePath);
		if (!Files.exists(dest)) {
			Files.createDirectories(dest.getParent());
			Files.copy(source, dest, StandardCopyOption.COPY_ATTRIBUTES);
		}
		return dest.toFile();
	}

	public static boolean isOverridden(File overrideDir, String relativePath) {
		return new File(overrideDir, relativePath).isFile();
	}

	/** Deletes the override file, then the folders it leaves empty, never going above the override folder itself. */
	public static boolean removeOverride(File overrideDir, String relativePath) {
		Path root = overrideDir.toPath().toAbsolutePath().normalize();
		Path file = root.resolve(relativePath).normalize();
		// a path that leaves the override folder is never touched
		if (!file.startsWith(root) || file.equals(root))
			return false;
		try {
			if (!Files.deleteIfExists(file))
				return false;
		} catch (IOException e) {
			return false;
		}
		removeEmptyParents(root, file.getParent());
		return true;
	}

	private static void removeEmptyParents(Path root, Path folder) {
		while (folder != null && folder.startsWith(root) && !folder.equals(root)) {
			try {
				Files.delete(folder); // fails when the folder is not empty, which ends the walk
			} catch (IOException e) {
				return;
			}
			folder = folder.getParent();
		}
	}
}
