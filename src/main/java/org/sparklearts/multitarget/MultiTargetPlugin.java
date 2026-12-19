package org.sparklearts.multitarget;

import net.mcreator.plugin.JavaPlugin;
import net.mcreator.plugin.Plugin;
import net.mcreator.plugin.events.workspace.MCreatorLoadedEvent;
import net.mcreator.ui.action.BasicAction;
import net.mcreator.ui.init.L10N;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.sparklearts.multitarget.run.ShadowRuns;
import org.sparklearts.multitarget.target.TargetRegistry;
import org.sparklearts.multitarget.target.TargetSelection;
import org.sparklearts.multitarget.ui.BuildAllAction;
import org.sparklearts.multitarget.ui.CoverageMatrixDialog;
import org.sparklearts.multitarget.ui.GenerateTargetsAction;
import org.sparklearts.multitarget.ui.RunMenus;
import org.sparklearts.multitarget.ui.TargetSelectionDialog;

import javax.swing.*;

public class MultiTargetPlugin extends JavaPlugin {

	private static final Logger LOG = LogManager.getLogger("Multi-Target Generator");

	public MultiTargetPlugin(Plugin plugin) {
		super(plugin);

		addListener(MCreatorLoadedEvent.class, event -> SwingUtilities.invokeLater(() -> {
			// only mod workspaces whose generator is an offerable target (not resource packs, data packs, add-ons)
			boolean supported = TargetSelection.primary(event.getMCreator().getWorkspace())
					.flatMap(primary -> TargetRegistry.installed(primary.generatorName())).isPresent();
			if (!supported)
				return;

			BasicAction chooseTargets = new BasicAction(event.getMCreator().getActionRegistry(),
					L10N.t("plugin.multitarget.menu.choose_targets"),
					e -> new TargetSelectionDialog(event.getMCreator()).setVisible(true));

			BasicAction generate = new BasicAction(event.getMCreator().getActionRegistry(),
					L10N.t("plugin.multitarget.menu.generate"), e -> GenerateTargetsAction.run(event.getMCreator()));

			BasicAction matrix = new BasicAction(event.getMCreator().getActionRegistry(),
					L10N.t("plugin.multitarget.menu.matrix"), e -> {
						if (TargetSelection.additional(event.getMCreator().getWorkspace()).isEmpty())
							JOptionPane.showMessageDialog(event.getMCreator(),
									L10N.t("plugin.multitarget.generate.no_targets"));
						else
							new CoverageMatrixDialog(event.getMCreator()).setVisible(true);
					});

			BasicAction buildAll = new BasicAction(event.getMCreator().getActionRegistry(),
					L10N.t("plugin.multitarget.menu.build_all"), e -> BuildAllAction.run(event.getMCreator()));

			JMenu menu = new JMenu(L10N.t("plugin.multitarget.menu.main"));
			menu.add(chooseTargets);
			menu.add(matrix);
			menu.add(generate);
			menu.add(buildAll);
			menu.add(new BasicAction(event.getMCreator().getActionRegistry(), L10N.t("plugin.multitarget.menu.status"),
					e -> new org.sparklearts.multitarget.ui.TargetStatusDialog(event.getMCreator()).setVisible(true)));
			menu.add(org.sparklearts.multitarget.ui.OverrideMenu.submenu(event.getMCreator()));
			menu.addSeparator();
			menu.add(RunMenus.submenu(event.getMCreator(), ShadowRuns.Kind.CLIENT));
			menu.add(RunMenus.submenu(event.getMCreator(), ShadowRuns.Kind.SERVER_AND_CLIENT));
			menu.add(RunMenus.stopItem());
			event.getMCreator().getMainMenuBar().add(menu);
		}));

		LOG.info("Multi-Target Generator plugin was loaded");
	}

}
