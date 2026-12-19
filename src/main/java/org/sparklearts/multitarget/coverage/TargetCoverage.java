package org.sparklearts.multitarget.coverage;

import net.mcreator.blockly.data.BlocklyLoader;
import net.mcreator.blockly.data.BlocklyXML;
import net.mcreator.blockly.data.ToolboxBlock;
import net.mcreator.element.GeneratableElement;
import net.mcreator.generator.Generator;
import net.mcreator.generator.GeneratorConfiguration;
import net.mcreator.generator.GeneratorStats;
import net.mcreator.ui.blockly.BlocklyEditorType;
import net.mcreator.workspace.Workspace;
import net.mcreator.workspace.elements.ModElement;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.sparklearts.multitarget.target.Target;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Which mod elements, and which Blockly blocks inside them, an installed target's generator can generate. */
public final class TargetCoverage {

	private static final Logger LOG = LogManager.getLogger("Multi-Target coverage");

	private static final Pattern BLOCK_TYPE = Pattern.compile("<(?:block|shadow)\\s[^>]*?type=\"([^\"]+)\"");

	/** SUPPORTED generates fully, PARTIAL generates but with gaps, UNSUPPORTED is skipped for that target. */
	public enum Support {
		SUPPORTED, PARTIAL, UNSUPPORTED
	}

	/** {@code notes} explains PARTIAL and UNSUPPORTED results. */
	public record Cell(Support support, List<String> notes) {
		static final Cell OK = new Cell(Support.SUPPORTED, List.of());
	}

	/** One row per mod element, one cell per target in the order of {@code targets}. */
	public record Row(ModElement element, Map<Target, Cell> cells) {
	}

	private TargetCoverage() {
	}

	/** MCreator fills the per-generator Blockly block lists on a background thread; wait until it is done. */
	public static void awaitLoaded() {
		for (Thread t : Thread.getAllStackTraces().keySet()) {
			if ("GeneratorStats-Loader".equals(t.getName())) {
				try {
					t.join(30_000);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			}
		}
	}

	public static List<Row> matrix(Workspace workspace, List<Target> targets) {
		awaitLoaded();
		List<Row> rows = new ArrayList<>();
		for (ModElement element : workspace.getModElements()) {
			GeneratableElement ge = null;
			try {
				ge = element.getGeneratableElement();
			} catch (Exception e) {
				LOG.warn("Could not load {} for the coverage check", element.getName(), e);
			}
			Map<Target, Cell> cells = new LinkedHashMap<>();
			for (Target target : targets)
				cells.put(target, check(element, ge, target));
			rows.add(new Row(element, cells));
		}
		return rows;
	}

	public static Cell check(ModElement element, GeneratableElement ge, Target target) {
		GeneratorConfiguration config = Generator.GENERATOR_CACHE.get(target.generatorName());
		if (config == null)
			return new Cell(Support.UNSUPPORTED, List.of("Generator " + target.generatorName() + " is not installed"));
		GeneratorStats stats = config.getGeneratorStats();

		if (!stats.isModElementTypeCovered(element.getType()))
			return new Cell(Support.UNSUPPORTED,
					List.of(target.displayName() + " does not support " + element.getType().getReadableName()));

		List<String> notes = new ArrayList<>();
		if (!stats.isModElementTypeFullyCovered(element.getType()))
			notes.add(target.displayName() + " supports " + element.getType().getReadableName() + " only partly");

		if (ge != null)
			notes.addAll(missingBlockNotes(ge, stats, target));

		return notes.isEmpty() ? Cell.OK : new Cell(Support.PARTIAL, notes);
	}

	private static List<String> missingBlockNotes(GeneratableElement ge, GeneratorStats stats, Target target) {
		List<String> notes = new ArrayList<>();
		for (Field field : ge.getClass().getFields()) {
			BlocklyXML annotation = field.getAnnotation(BlocklyXML.class);
			if (annotation == null || field.getType() != String.class)
				continue;
			BlocklyEditorType editor = BlocklyEditorType.fromName(annotation.name());
			Set<String> supported = editor == null ? null : stats.getBlocklyBlocks(editor);
			if (supported == null)
				continue; // this generator has no blocks of this editor type, the element type check covers it
			String xml;
			try {
				xml = (String) field.get(ge);
			} catch (IllegalAccessException e) {
				continue;
			}
			Set<String> defined = BlocklyLoader.INSTANCE.getBlockLoader(editor).getDefinedBlocks().values().stream()
					.map(ToolboxBlock::getMachineName).collect(java.util.stream.Collectors.toSet());
			Set<String> missing = missingBlocks(xml, defined, supported);
			if (!missing.isEmpty())
				notes.add(target.displayName() + " cannot generate " + annotation.name() + " block"
						+ (missing.size() > 1 ? "s " : " ") + String.join(", ", missing));
		}
		return notes;
	}

	/** Block types used in the XML that MCreator defines but the generator has no template for. */
	static Set<String> missingBlocks(String xml, Set<String> definedBlocks, Set<String> supportedBlocks) {
		Set<String> missing = new TreeSet<>();
		for (String used : usedBlockTypes(xml)) {
			if (definedBlocks.contains(used) && !supportedBlocks.contains(used))
				missing.add(used);
		}
		return missing;
	}

	/** Every {@code type} of a block or shadow block in Blockly XML. */
	static Set<String> usedBlockTypes(String xml) {
		Set<String> types = new LinkedHashSet<>();
		if (xml == null)
			return types;
		Matcher m = BLOCK_TYPE.matcher(xml);
		while (m.find())
			types.add(m.group(1));
		return types;
	}
}
