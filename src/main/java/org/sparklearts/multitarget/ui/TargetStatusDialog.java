package org.sparklearts.multitarget.ui;

import net.mcreator.ui.MCreator;
import net.mcreator.ui.dialogs.MCreatorDialog;
import net.mcreator.ui.init.L10N;
import org.sparklearts.multitarget.status.TargetStatus;
import org.sparklearts.multitarget.target.TargetSelection;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/** One row per target: whether its shadow is current, the last generate and build result, and override files. */
public class TargetStatusDialog extends MCreatorDialog {

	public TargetStatusDialog(MCreator mcreator) {
		super(mcreator, L10N.t("plugin.multitarget.status.title"), true);
		var ws = mcreator.getWorkspace();
		List<TargetStatus.Row> rows = TargetSelection.primary(ws)
				.map(p -> TargetStatus.rows(ws, p, TargetSelection.additional(ws))).orElse(List.of());

		String[] columns = { L10N.t("plugin.multitarget.status.target"), L10N.t("plugin.multitarget.status.shadow"),
				L10N.t("plugin.multitarget.status.generate"), L10N.t("plugin.multitarget.status.build"),
				L10N.t("plugin.multitarget.status.overrides") };
		DefaultTableModel model = new DefaultTableModel(columns, 0) {
			@Override public boolean isCellEditable(int r, int c) {
				return false;
			}
		};
		for (TargetStatus.Row r : rows)
			model.addRow(new Object[] { r.target().displayName() + (r.shadow() == TargetStatus.Shadow.PRIMARY ?
					" (" + L10N.t("plugin.multitarget.run.primary") + ")" : ""), L10N.t(
					"plugin.multitarget.status.shadow." + r.shadow().name().toLowerCase()), r.lastGenerate(),
					r.lastBuild(), r.overrideFiles() });
		JTable table = new JTable(model);
		table.setRowHeight(24);

		JButton close = new JButton(L10N.t("plugin.multitarget.dialog.close"));
		close.addActionListener(_ -> dispose());
		JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		south.add(close);

		setLayout(new BorderLayout(8, 8));
		add("Center", new JScrollPane(table));
		add("South", south);
		setSize(900, 260);
		setLocationRelativeTo(mcreator);
	}
}
