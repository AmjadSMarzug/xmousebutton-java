package io.github.amjadsmarzug.xmousebutton.ui;

import io.github.amjadsmarzug.xmousebutton.platform.ProcessCatalog;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Lets the user choose running programs for a profile's process rule. The chosen names are
 * merged into the existing list, so nothing typed by hand is lost.
 */
final class ProcessPicker {

    private final JFrame owner;
    private final DefaultListModel<String> model = new DefaultListModel<>();
    private final JList<String> list = new JList<>(model);
    private final JTextField filter = new JTextField(24);
    /** Selections survive filtering, so a name chosen before a filter change is still chosen after it. */
    private final Set<String> chosen = new LinkedHashSet<>();
    private List<String> all = List.of();
    private boolean rebuilding;

    private ProcessPicker(JFrame owner) {
        this.owner = owner;
    }

    /**
     * Shows the picker. Returns the merged process list (existing entries first, then new picks),
     * or {@code null} if the user cancels.
     */
    static List<String> pick(JFrame owner, List<String> existing) {
        ProcessPicker picker = new ProcessPicker(owner);
        return picker.run(existing);
    }

    private List<String> run(List<String> existing) {
        list.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        list.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !rebuilding) {
                syncSelection();
            }
        });
        for (String name : existing) {
            chosen.add(name);
        }
        filter.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                rebuild();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                rebuild();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                rebuild();
            }
        });
        all = ProcessCatalog.running();
        rebuild();

        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> {
            syncSelection();
            all = ProcessCatalog.running();
            rebuild();
        });
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        top.add(new javax.swing.JLabel("Filter:"));
        top.add(filter);
        top.add(refresh);

        JPanel panel = new JPanel(new BorderLayout(6, 6));
        panel.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        panel.add(top, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(list);
        scroll.setPreferredSize(new java.awt.Dimension(380, 340));
        panel.add(scroll, BorderLayout.CENTER);
        panel.add(new javax.swing.JLabel(all.size() + " running programs. Ctrl or Shift to pick several."),
                BorderLayout.SOUTH);

        int result = JOptionPane.showConfirmDialog(owner, panel, "Pick running programs",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) {
            return null;
        }
        syncSelection();
        return new ArrayList<>(chosen);
    }

    /** Refreshes the visible rows from the filter and re-selects names already chosen. */
    private void rebuild() {
        rebuilding = true;
        try {
            String needle = filter.getText().strip().toLowerCase(Locale.ROOT);
            model.clear();
            List<Integer> toSelect = new ArrayList<>();
            for (String name : all) {
                if (needle.isEmpty() || name.toLowerCase(Locale.ROOT).contains(needle)) {
                    if (chosen.contains(name)) {
                        toSelect.add(model.size());
                    }
                    model.addElement(name);
                }
            }
            // Names chosen earlier but not in the running list (already closed) stay chosen.
            list.clearSelection();
            for (int index : toSelect) {
                list.addSelectionInterval(index, index);
            }
        } finally {
            rebuilding = false;
        }
    }

    /** Copies the visible selection into {@link #chosen}; hidden names keep their state. */
    private void syncSelection() {
        for (int i = 0; i < model.size(); i++) {
            String name = model.get(i);
            if (list.isSelectedIndex(i)) {
                chosen.add(name);
            } else {
                chosen.remove(name);
            }
        }
    }
}
