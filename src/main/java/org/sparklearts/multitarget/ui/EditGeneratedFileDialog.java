package org.sparklearts.multitarget.ui;

import net.mcreator.ui.MCreator;
import net.mcreator.ui.dialogs.MCreatorDialog;
import net.mcreator.ui.ide.ProjectFileOpener;
import net.mcreator.ui.init.L10N;
import org.sparklearts.multitarget.override.CodeOverrides;
import org.sparklearts.multitarget.override.FileGroups;
import org.sparklearts.multitarget.override.GeneratedFiles;
import org.sparklearts.multitarget.shadow.ShadowWorkspaces;
import org.sparklearts.multitarget.target.Target;
import org.sparklearts.multitarget.target.TargetSelection;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import java.awt.*;
import java.io.File;
import java.text.MessageFormat;
import java.util.List;
import java.util.Map;

/**
 * Shows the files generated for one target, grouped by the mod element MCreator generated them for. "Edit" copies the
 * chosen file into that target's override folder (the target's own version of the file, not the primary's) and opens
 * it in MCreator's code editor.
 */
public class EditGeneratedFileDialog extends MCreatorDialog {

	private static final String OVERRIDE_MARK = "   (override)";

	/** A file in the tree. Shown relative to src/main/ with a mark when an override exists. */
	private record Leaf(String path, boolean overridden) {
		@Override public String toString() {
			String shown = path.startsWith("src/main/") ? path.substring("src/main/".length()) : path;
			return overridden ? shown + OVERRIDE_MARK : shown;
		}
	}

	private final MCreator mcreator;
	private final JComboBox<Target> targets = new JComboBox<>();
	private final JTextField filter = new JTextField();
	private final JTree tree = new JTree(new DefaultTreeModel(new DefaultMutableTreeNode()));
	private Map<String, List<String>> groups = Map.of();

	public EditGeneratedFileDialog(MCreator mcreator) {
		super(mcreator, L10N.t("plugin.multitarget.edit.title"), true);
		this.mcreator = mcreator;

		TargetSelection.additional(mcreator.getWorkspace()).forEach(targets::addItem);
		targets.setRenderer(new DefaultListCellRenderer() {
			@Override public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean sel,
					boolean focus) {
				return super.getListCellRendererComponent(list, value instanceof Target t ? t.displayName() : value, index,
						sel, focus);
			}
		});
		targets.addActionListener(_ -> reload());
		filter.getDocument().addDocumentListener(new DocumentListener() {
			@Override public void insertUpdate(DocumentEvent e) {
				rebuild();
			}

			@Override public void removeUpdate(DocumentEvent e) {
				rebuild();
			}

			@Override public void changedUpdate(DocumentEvent e) {
				rebuild();
			}
		});
		tree.setRootVisible(false);
		tree.setShowsRootHandles(true);
		tree.addMouseListener(new java.awt.event.MouseAdapter() {
			@Override public void mouseClicked(java.awt.event.MouseEvent e) {
				if (e.getClickCount() == 2)
					edit();
			}
		});

		JPanel top = new JPanel(new BorderLayout(6, 6));
		top.setOpaque(false);
		top.add(new JLabel("<html>" + L10N.t("plugin.multitarget.edit.intro") + "</html>"), BorderLayout.NORTH);
		JPanel row = new JPanel(new BorderLayout(6, 6));
		row.setOpaque(false);
		row.add(targets, BorderLayout.WEST);
		row.add(filter, BorderLayout.CENTER);
		top.add(row, BorderLayout.SOUTH);

		JButton edit = new JButton(L10N.t("plugin.multitarget.edit.edit"));
		edit.addActionListener(_ -> edit());
		JButton remove = new JButton(L10N.t("plugin.multitarget.edit.remove"));
		remove.addActionListener(_ -> remove());
		JButton close = new JButton(L10N.t("plugin.multitarget.dialog.close"));
		close.addActionListener(_ -> dispose());
		JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		south.setOpaque(false);
		south.add(remove);
		south.add(edit);
		south.add(close);

		JPanel content = new JPanel(new BorderLayout(8, 8));
		content.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
		content.setOpaque(false);
		content.add(top, BorderLayout.NORTH);
		content.add(new JScrollPane(tree), BorderLayout.CENTER);
		content.add(south, BorderLayout.SOUTH);
		setContentPane(content);
		setSize(780, 560);
		setLocationRelativeTo(mcreator);
		reload();
	}

	private Target selectedTarget() {
		return (Target) targets.getSelectedItem();
	}

	private File overrideDir() {
		return CodeOverrides.folder(mcreator.getWorkspace(), selectedTarget());
	}

	private void reload() {
		groups = Map.of();
		if (selectedTarget() != null) {
			try {
				File shadowDir = ShadowWorkspaces.shadowDir(mcreator.getWorkspace(), selectedTarget());
				File workspaceFile = new File(shadowDir,
						mcreator.getWorkspace().getFileManager().getWorkspaceFile().getName());
				groups = FileGroups.of(workspaceFile, GeneratedFiles.list(shadowDir));
			} catch (Exception ex) {
				groups = Map.of();
			}
		}
		rebuild();
	}

	private void rebuild() {
		String text = filter.getText().trim().toLowerCase();
		DefaultMutableTreeNode root = new DefaultMutableTreeNode();
		if (groups.isEmpty())
			root.add(new DefaultMutableTreeNode(L10N.t("plugin.multitarget.edit.not_generated")));
		for (Map.Entry<String, List<String>> group : groups.entrySet()) {
			boolean groupMatches = group.getKey().toLowerCase().contains(text);
			DefaultMutableTreeNode node = new DefaultMutableTreeNode(group.getKey() + " [" + group.getValue().size() + "]");
			for (String path : group.getValue()) {
				if (text.isEmpty() || groupMatches || path.toLowerCase().contains(text))
					node.add(new DefaultMutableTreeNode(new Leaf(path, GeneratedFiles.isOverridden(overrideDir(), path))));
			}
			if (node.getChildCount() > 0)
				root.add(node);
		}
		tree.setModel(new DefaultTreeModel(root));
		// groups open by default when searching or when there are few, so files are visible
		for (int i = 0; i < tree.getRowCount() && (!text.isEmpty() || root.getChildCount() <= 6); i++)
			tree.expandRow(i);
	}

	private Leaf selectedLeaf() {
		TreePath path = tree.getSelectionPath();
		if (path != null && path.getLastPathComponent() instanceof DefaultMutableTreeNode node
				&& node.getUserObject() instanceof Leaf leaf)
			return leaf;
		return null;
	}

	private void edit() {
		Leaf leaf = selectedLeaf();
		if (leaf == null || selectedTarget() == null)
			return;
		try {
			File shadowDir = ShadowWorkspaces.shadowDir(mcreator.getWorkspace(), selectedTarget());
			File overrideFile = GeneratedFiles.createOverride(shadowDir, overrideDir(), leaf.path());
			ProjectFileOpener.openCodeFile(mcreator, overrideFile);
			rebuild();
		} catch (Exception ex) {
			JOptionPane.showMessageDialog(this,
					MessageFormat.format(L10N.t("plugin.multitarget.edit.failed"), ex.getMessage()));
		}
	}

	private void remove() {
		Leaf leaf = selectedLeaf();
		if (leaf == null || !GeneratedFiles.isOverridden(overrideDir(), leaf.path()))
			return;
		if (JOptionPane.showConfirmDialog(this,
				MessageFormat.format(L10N.t("plugin.multitarget.edit.confirm_remove"), leaf.path()),
				L10N.t("plugin.multitarget.edit.title"), JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
			GeneratedFiles.removeOverride(overrideDir(), leaf.path());
			rebuild();
		}
	}
}
