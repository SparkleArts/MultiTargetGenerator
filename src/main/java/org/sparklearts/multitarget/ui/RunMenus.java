package org.sparklearts.multitarget.ui;

import net.mcreator.ui.MCreator;
import net.mcreator.ui.init.L10N;
import org.sparklearts.multitarget.run.ShadowRuns;
import org.sparklearts.multitarget.target.Target;

import javax.swing.*;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;
import java.util.List;

/** The "Run client on" and "Run server on" submenus. Their entries are rebuilt each time the menu opens. */
public final class RunMenus {

	private RunMenus() {
	}

	public static JMenu submenu(MCreator mcreator, ShadowRuns.Kind kind) {
		JMenu menu = new JMenu(L10N.t(kind == ShadowRuns.Kind.CLIENT ?
				"plugin.multitarget.menu.run_client" :
				"plugin.multitarget.menu.run_server"));
		menu.addMenuListener(new MenuListener() {
			@Override public void menuSelected(MenuEvent e) {
				fill(menu, mcreator, kind);
			}

			@Override public void menuDeselected(MenuEvent e) {
			}

			@Override public void menuCanceled(MenuEvent e) {
			}
		});
		fill(menu, mcreator, kind);
		return menu;
	}

	public static JMenuItem stopItem() {
		JMenuItem stop = new JMenuItem(L10N.t("plugin.multitarget.menu.stop"));
		stop.addActionListener(_ -> RunTargetAction.stop());
		return stop;
	}

	private static void fill(JMenu menu, MCreator mcreator, ShadowRuns.Kind kind) {
		menu.removeAll();
		List<Target> targets = RunTargetAction.choices(mcreator.getWorkspace());
		for (int i = 0; i < targets.size(); i++) {
			Target target = targets.get(i);
			String label = i == 0 ? target.displayName() + " (" + L10N.t("plugin.multitarget.run.primary") + ")" :
					target.displayName();
			JMenuItem item = new JMenuItem(label);
			item.setToolTipText(target.generatorName());
			item.addActionListener(_ -> RunTargetAction.run(mcreator, target, kind));
			menu.add(item);
		}
	}
}
