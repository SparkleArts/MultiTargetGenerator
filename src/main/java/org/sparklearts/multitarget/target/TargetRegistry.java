package org.sparklearts.multitarget.target;

import net.mcreator.generator.Generator;
import net.mcreator.generator.GeneratorFlavor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** The build targets that can be offered: code generators installed in this MCreator. */
public final class TargetRegistry {

	private TargetRegistry() {
	}

	/** Targets for every installed generator that produces mod code, newest Minecraft version first. */
	public static List<Target> installed() {
		List<Target> all = new ArrayList<>();
		synchronized (Generator.GENERATOR_CACHE) {
			Generator.GENERATOR_CACHE.values().forEach(gc -> all.add(Target.of(gc)));
		}
		return codeTargets(all);
	}

	public static Optional<Target> installed(String generatorName) {
		return installed().stream().filter(t -> t.generatorName().equals(generatorName)).findFirst();
	}

	/**
	 * Keeps only loaders that run mod code. Data packs, resource packs and Bedrock add-ons have no Java code, and
	 * server flavors (Spigot, Paper) are not mod loaders with element coverage.
	 */
	static List<Target> codeTargets(Collection<Target> targets) {
		return targets.stream()
				.filter(t -> t.flavor().getBaseLanguage() == GeneratorFlavor.BaseLanguage.JAVA)
				.filter(t -> !GeneratorFlavor.SPECIAL_FLAVORS.contains(t.flavor()))
				.sorted().toList();
	}
}
