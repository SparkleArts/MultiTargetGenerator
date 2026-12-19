package org.sparklearts.multitarget.ui;

import net.mcreator.ui.MCreator;
import net.mcreator.ui.dialogs.MCreatorDialog;
import net.mcreator.ui.init.L10N;
import org.sparklearts.multitarget.target.Target;
import org.sparklearts.multitarget.target.TargetChoices;
import org.sparklearts.multitarget.target.TargetSelection;

import javax.swing.*;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lets the user pick the additional targets (Minecraft version and loader) this workspace is built for. */
public class TargetSelectionDialog extends MCreatorDialog {

	private final MCreator mcreator;
	private final Map<String, JCheckBox> boxes = new LinkedHashMap<>();

	public TargetSelectionDialog(MCreator mcreator) {
		super(mcreator, L10N.t("plugin.multitarget.dialog.title"), true);
		this.mcreator = mcreator;

		JPanel content = new JPanel(new BorderLayout(10, 10));
		content.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
		content.setOpaque(false);

		String primary = TargetSelection.primary(mcreator.getWorkspace()).map(Target::displayName)
				.orElse(mcreator.getWorkspace().getWorkspaceSettings().getCurrentGenerator());
		JLabel header = new JLabel("<html>" + L10N.t("plugin.multitarget.dialog.primary", primary) + "<br><br>"
				+ L10N.t("plugin.multitarget.dialog.intro") + "</html>");
		content.add(header, BorderLayout.NORTH);

		JPanel list = new JPanel();
		list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
		list.setOpaque(false);
		List<TargetChoices.Choice> choices = TargetChoices.of(mcreator.getWorkspace());
		for (TargetChoices.Choice choice : choices) {
			String text = choice.installed() ?
					choice.label() :
					choice.label() + " (" + L10N.t("plugin.multitarget.dialog.not_installed") + ")";
			JCheckBox box = new JCheckBox(text, choice.selected());
			box.setOpaque(false);
			box.setToolTipText(choice.generatorName());
			boxes.put(choice.generatorName(), box);
			list.add(box);
		}
		if (choices.isEmpty())
			list.add(new JLabel(L10N.t("plugin.multitarget.dialog.none_available")));
		content.add(new JScrollPane(list), BorderLayout.CENTER);

		JButton save = new JButton(L10N.t("plugin.multitarget.dialog.save"));
		JButton cancel = new JButton(L10N.t("plugin.multitarget.dialog.cancel"));
		save.addActionListener(_ -> {
			saveSelection();
			dispose();
		});
		cancel.addActionListener(_ -> dispose());
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		buttons.setOpaque(false);
		buttons.add(cancel);
		buttons.add(save);
		content.add(buttons, BorderLayout.SOUTH);

		setContentPane(content);
		getRootPane().setDefaultButton(save);
		setSize(420, 120 + Math.min(choices.size(), 8) * 28);
		setLocationRelativeTo(mcreator);
	}

	/** Names of the targets that are currently ticked. */
	public List<String> selectedNames() {
		return boxes.entrySet().stream().filter(e -> e.getValue().isSelected()).map(Map.Entry::getKey).toList();
	}

	private void saveSelection() {
		TargetSelection.saveNames(mcreator.getWorkspace(), selectedNames());
	}
}
