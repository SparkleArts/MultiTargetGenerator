package org.sparklearts.multitarget.ui;

import net.mcreator.ui.MCreator;
import net.mcreator.ui.init.L10N;
import org.sparklearts.multitarget.override.CodeOverrides;
import org.sparklearts.multitarget.target.Target;
import org.sparklearts.multitarget.target.TargetSelection;

import javax.swing.*;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;
import java.awt.*;
import java.io.File;
import java.text.MessageFormat;

/** "Code overrides" submenu: opens the per-target override folder, creating it on first use. */
public final class OverrideMenu {

	private OverrideMenu() {
	}

	public static JMenu submenu(MCreator mcreator) {
		JMenu menu = new JMenu(L10N.t("plugin.multitarget.menu.overrides"));
		menu.addMenuListener(new MenuListener() {
			@Override public void menuSelected(MenuEvent e) {
				fill(menu, mcreator);
			}

			@Override public void menuDeselected(MenuEvent e) {
			}

			@Override public void menuCanceled(MenuEvent e) {
			}
		});
		fill(menu, mcreator);
		return menu;
	}

	private static void fill(JMenu menu, MCreator mcreator) {
		menu.removeAll();
		var targets = TargetSelection.additional(mcreator.getWorkspace());
		if (targets.isEmpty()) {
			JMenuItem none = new JMenuItem(L10N.t("plugin.multitarget.overrides.none"));
			none.setEnabled(false);
			menu.add(none);
			return;
		}
		JMenuItem edit = new JMenuItem(L10N.t("plugin.multitarget.menu.edit_generated"));
		edit.addActionListener(_ -> new EditGeneratedFileDialog(mcreator).setVisible(true));
		menu.add(edit);
		menu.addSeparator();
		for (Target target : targets) {
			JMenuItem item = new JMenuItem(
					MessageFormat.format(L10N.t("plugin.multitarget.overrides.open"), target.displayName()));
			item.addActionListener(_ -> open(mcreator, target));
			menu.add(item);
		}
	}

	private static void open(MCreator mcreator, Target target) {
		try {
			File dir = CodeOverrides.ensureFolder(mcreator.getWorkspace(), target);
			Desktop.getDesktop().open(dir);
		} catch (Exception ex) {
			JOptionPane.showMessageDialog(mcreator,
					MessageFormat.format(L10N.t("plugin.multitarget.overrides.failed"), ex.getMessage()));
		}
	}
}
