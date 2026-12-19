package org.sparklearts.multitarget.ui;

import net.mcreator.ui.MCreator;
import net.mcreator.ui.dialogs.MCreatorDialog;
import net.mcreator.ui.init.L10N;
import org.sparklearts.multitarget.coverage.ElementTargets;
import org.sparklearts.multitarget.coverage.TargetCoverage;
import org.sparklearts.multitarget.target.Target;
import org.sparklearts.multitarget.target.TargetSelection;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * Shows which mod elements each additional target can generate and lets the user switch single elements off for single
 * targets. Unsupported cells cannot be ticked because the element is skipped for that target anyway.
 */
public class CoverageMatrixDialog extends MCreatorDialog {

	private static final int FIXED_COLUMNS = 2;

	private final List<Target> targets;
	private final List<TargetCoverage.Row> rows;
	private final MatrixModel model;

	public CoverageMatrixDialog(MCreator mcreator) {
		super(mcreator, L10N.t("plugin.multitarget.matrix.title"), true);
		this.targets = TargetSelection.additional(mcreator.getWorkspace());
		this.rows = TargetCoverage.matrix(mcreator.getWorkspace(), targets);
		this.model = new MatrixModel();

		JTable table = new JTable(model) {
			private final TableCellRenderer unsupported = new DefaultTableCellRenderer() {
				@Override public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
						boolean focus, int row, int column) {
					super.getTableCellRendererComponent(t, L10N.t("plugin.multitarget.matrix.unsupported"), selected,
							false, row, column);
					setHorizontalAlignment(CENTER);
					setForeground(Color.GRAY);
					return this;
				}
			};

			@Override public TableCellRenderer getCellRenderer(int row, int column) {
				if (isTargetColumn(column) && cell(row, column).support() == TargetCoverage.Support.UNSUPPORTED)
					return unsupported;
				return super.getCellRenderer(row, column);
			}

			@Override public String getToolTipText(MouseEvent e) {
				int row = rowAtPoint(e.getPoint()), column = columnAtPoint(e.getPoint());
				if (row < 0 || column < 0)
					return null;
				int modelColumn = convertColumnIndexToModel(column);
				if (isTargetColumn(modelColumn)) {
					List<String> notes = cell(convertRowIndexToModel(row), modelColumn).notes();
					return notes.isEmpty() ? null : "<html>" + String.join("<br>", notes) + "</html>";
				}
				return null;
			}
		};
		table.setRowHeight(24);
		table.setAutoCreateRowSorter(true);
		table.getColumnModel().getColumn(0).setPreferredWidth(220);
		table.getColumnModel().getColumn(1).setPreferredWidth(120);

		JLabel header = new JLabel("<html>" + L10N.t("plugin.multitarget.matrix.intro") + "</html>");
		JButton save = new JButton(L10N.t("plugin.multitarget.dialog.save"));
		JButton cancel = new JButton(L10N.t("plugin.multitarget.dialog.cancel"));
		save.addActionListener(_ -> {
			saveExclusions();
			dispose();
		});
		cancel.addActionListener(_ -> dispose());
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		buttons.setOpaque(false);
		buttons.add(cancel);
		buttons.add(save);

		JPanel content = new JPanel(new BorderLayout(10, 10));
		content.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
		content.setOpaque(false);
		content.add(header, BorderLayout.NORTH);
		content.add(new JScrollPane(table), BorderLayout.CENTER);
		content.add(buttons, BorderLayout.SOUTH);
		setContentPane(content);
		getRootPane().setDefaultButton(save);
		setSize(Math.min(1000, 520 + targets.size() * 150), 520);
		setLocationRelativeTo(mcreator);
	}

	private boolean isTargetColumn(int column) {
		return column >= FIXED_COLUMNS && column < FIXED_COLUMNS + targets.size();
	}

	private TargetCoverage.Cell cell(int row, int column) {
		return rows.get(row).cells().get(targets.get(column - FIXED_COLUMNS));
	}

	/** Whether the element is ticked (built) for the target in the table right now. */
	public boolean isTicked(int row, Target target) {
		return model.ticked.get(row)[targets.indexOf(target)];
	}

	public void setTicked(int row, Target target, boolean ticked) {
		model.ticked.get(row)[targets.indexOf(target)] = ticked;
	}

	public void saveExclusions() {
		for (int r = 0; r < rows.size(); r++) {
			List<String> excluded = new ArrayList<>();
			for (int t = 0; t < targets.size(); t++) {
				boolean supported = rows.get(r).cells().get(targets.get(t)).support() != TargetCoverage.Support.UNSUPPORTED;
				if (supported && !model.ticked.get(r)[t])
					excluded.add(targets.get(t).generatorName());
			}
			ElementTargets.setExcluded(rows.get(r).element(), excluded);
		}
	}

	private class MatrixModel extends AbstractTableModel {

		private final List<boolean[]> ticked = new ArrayList<>();

		MatrixModel() {
			for (TargetCoverage.Row row : rows) {
				boolean[] on = new boolean[targets.size()];
				for (int t = 0; t < targets.size(); t++)
					on[t] = !ElementTargets.isExcluded(row.element(), targets.get(t));
				ticked.add(on);
			}
		}

		@Override public int getRowCount() {
			return rows.size();
		}

		@Override public int getColumnCount() {
			return FIXED_COLUMNS + targets.size() + 1;
		}

		@Override public String getColumnName(int column) {
			if (column == 0)
				return L10N.t("plugin.multitarget.matrix.column.element");
			if (column == 1)
				return L10N.t("plugin.multitarget.matrix.column.type");
			if (isTargetColumn(column))
				return targets.get(column - FIXED_COLUMNS).displayName();
			return L10N.t("plugin.multitarget.matrix.column.notes");
		}

		@Override public Class<?> getColumnClass(int column) {
			return isTargetColumn(column) ? Boolean.class : String.class;
		}

		@Override public boolean isCellEditable(int row, int column) {
			return isTargetColumn(column) && cell(row, column).support() != TargetCoverage.Support.UNSUPPORTED;
		}

		@Override public Object getValueAt(int row, int column) {
			TargetCoverage.Row r = rows.get(row);
			if (column == 0)
				return r.element().getName();
			if (column == 1)
				return r.element().getType().getReadableName();
			if (isTargetColumn(column))
				return ticked.get(row)[column - FIXED_COLUMNS];
			return r.cells().values().stream().flatMap(c -> c.notes().stream()).findFirst().orElse("");
		}

		@Override public void setValueAt(Object value, int row, int column) {
			if (isCellEditable(row, column)) {
				ticked.get(row)[column - FIXED_COLUMNS] = (Boolean) value;
				fireTableCellUpdated(row, column);
			}
		}
	}
}
