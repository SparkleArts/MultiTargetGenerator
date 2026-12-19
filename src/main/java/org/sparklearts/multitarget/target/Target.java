package org.sparklearts.multitarget.target;

import net.mcreator.generator.GeneratorConfiguration;
import net.mcreator.generator.GeneratorFlavor;

import javax.annotation.Nonnull;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;

/**
 * One build target: a Minecraft version on a mod loader, identified by the name of an MCreator generator
 * (for example {@code neoforge-26.3}).
 */
public record Target(@Nonnull String generatorName, @Nonnull GeneratorFlavor flavor, @Nonnull String minecraftVersion)
		implements Comparable<Target> {

	/** Newest Minecraft version first, then by loader name. */
	public static final Comparator<Target> ORDER = Comparator.comparing(Target::minecraftVersion,
			Target::compareVersionsDescending).thenComparing(t -> t.flavor().name());

	public static Target of(GeneratorConfiguration configuration) {
		return new Target(configuration.getGeneratorName(), configuration.getGeneratorFlavor(),
				configuration.getGeneratorMinecraftVersion());
	}

	/** Parses a generator name of the form {@code <flavor>-<minecraft version>}. */
	public static Optional<Target> parse(String generatorName) {
		if (generatorName == null)
			return Optional.empty();
		String[] parts = generatorName.split("-", 2);
		if (parts.length != 2 || parts[1].isBlank())
			return Optional.empty();
		try {
			GeneratorFlavor flavor = GeneratorFlavor.valueOf(parts[0].toUpperCase(Locale.ENGLISH));
			return Optional.of(new Target(generatorName, flavor, parts[1]));
		} catch (IllegalArgumentException e) {
			return Optional.empty();
		}
	}

	/** Mod loader name for display, for example {@code NeoForge}. */
	public String loaderName() {
		return switch (flavor) {
			case NEOFORGE -> "NeoForge";
			default -> flavor.name().charAt(0) + flavor.name().substring(1).toLowerCase(Locale.ENGLISH);
		};
	}

	/** For example {@code NeoForge 26.3}. */
	public String displayName() {
		return loaderName() + " " + minecraftVersion;
	}

	@Override public int compareTo(@Nonnull Target other) {
		return ORDER.compare(this, other);
	}

	/** Compares dotted versions numerically (1.21.1 before 1.20.1 when descending); non-numeric parts compare as text. */
	static int compareVersionsDescending(String a, String b) {
		String[] pa = a.split("[.]"), pb = b.split("[.]");
		for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
			String x = i < pa.length ? pa[i] : "0", y = i < pb.length ? pb[i] : "0";
			int c;
			if (x.matches("[0-9]+") && y.matches("[0-9]+"))
				c = Long.compare(Long.parseLong(y), Long.parseLong(x));
			else
				c = y.compareTo(x);
			if (c != 0)
				return c;
		}
		return 0;
	}
}
