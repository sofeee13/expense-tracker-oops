import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.TableRowSorter;
import javax.swing.RowFilter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.regex.Pattern;

public class SmartExpenseTracker extends JFrame {
    private final JTextField nameField = new JTextField(16);
    private final JComboBox<String> categoryBox = new JComboBox<>(new String[]{
            "Food", "Transport", "Bills", "Shopping", "Health", "Entertainment", "Education", "Other"
    });
    private final JTextField amountField = new JTextField(10);

    private final DefaultTableModel tableModel = new DefaultTableModel(new Object[]{"Name", "Category", "Amount"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            if (columnIndex == 2) return Double.class;
            return String.class;
        }
    };

    private final JTable table = new JTable(tableModel);
    private final JLabel totalLabel = new JLabel();
    private final NumberFormat currency = NumberFormat.getCurrencyInstance(new Locale("en", "IN"));
    private final JComboBox<String> filterBox = new JComboBox<>(new String[]{
            "All", "Food", "Transport", "Bills", "Shopping", "Health", "Entertainment", "Education", "Other"
    });
    private TableRowSorter<DefaultTableModel> sorter;

    public SmartExpenseTracker() {
        super("Smart Expense Tracker");
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        add(buildInputPanel(), BorderLayout.NORTH);
        add(buildTablePanel(), BorderLayout.CENTER);
        add(buildFooterPanel(), BorderLayout.SOUTH);

        setMinimumSize(new Dimension(720, 480));
        setLocationRelativeTo(null);
        updateTotal();
    }

    private JPanel buildInputPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Row 0 - Name
        gbc.gridx = 0; gbc.gridy = 0;
        panel.add(new JLabel("Expense Name"), gbc);
        gbc.gridx = 1; gbc.weightx = 1.0;
        panel.add(nameField, gbc);

        // Row 1 - Category
        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0;
        panel.add(new JLabel("Category"), gbc);
        gbc.gridx = 1; gbc.weightx = 1.0;
        categoryBox.setSelectedIndex(0);
        panel.add(categoryBox, gbc);

        // Row 2 - Amount
        gbc.gridx = 0; gbc.gridy = 2; gbc.weightx = 0;
        panel.add(new JLabel("Amount"), gbc);
        gbc.gridx = 1; gbc.weightx = 1.0;
        panel.add(amountField, gbc);

        // Buttons
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        JButton addBtn = new JButton("Add Expense");
        JButton clearBtn = new JButton("Clear");
        JButton deleteBtn = new JButton("Delete Selected");
        JButton clearAllBtn = new JButton("Clear All");
        JButton exportBtn = new JButton("Export CSV");
        btns.add(addBtn);
        btns.add(clearBtn);
        btns.add(deleteBtn);
        btns.add(clearAllBtn);
        btns.add(exportBtn);

        gbc.gridx = 1; gbc.gridy = 3; gbc.weightx = 1.0;
        panel.add(btns, gbc);

        // Actions
        addBtn.addActionListener(this::onAddExpense);
        clearBtn.addActionListener(e -> clearInputs());
        deleteBtn.addActionListener(e -> onDeleteSelected());
        clearAllBtn.addActionListener(e -> onClearAll());
        exportBtn.addActionListener(e -> onExportCSV());
        amountField.addActionListener(this::onAddExpense); // Press Enter in amount to add

        return panel;
    }

    private JScrollPane buildTablePanel() {
        table.setFillsViewportHeight(true);
        table.setRowHeight(22);
        table.getTableHeader().setReorderingAllowed(false);

        // Right-align and currency format the Amount column
        DefaultTableCellRenderer rightRenderer = new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                if (value instanceof Number) {
                    super.setValue(currency.format(((Number) value).doubleValue()));
                } else {
                    super.setValue(value);
                }
            }
        };
        rightRenderer.setHorizontalAlignment(SwingConstants.RIGHT);
        table.getColumnModel().getColumn(2).setCellRenderer(rightRenderer);
        table.getColumnModel().getColumn(0).setPreferredWidth(240);
        table.getColumnModel().getColumn(1).setPreferredWidth(160);
        table.getColumnModel().getColumn(2).setPreferredWidth(120);

        sorter = new TableRowSorter<>(tableModel);
        table.setRowSorter(sorter);
        sorter.addRowSorterListener(e -> updateTotal());
        tableModel.addTableModelListener(e -> updateTotal());

        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "deleteRows");
        table.getActionMap().put("deleteRows", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                onDeleteSelected();
            }
        });

        return new JScrollPane(table);
    }

    private JPanel buildFooterPanel() {
        JPanel footer = new JPanel(new BorderLayout());
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.add(new JLabel("Filter:"));
        left.add(filterBox);
        filterBox.addActionListener(e -> applyFilter());
        footer.add(left, BorderLayout.WEST);
        totalLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        totalLabel.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        footer.add(totalLabel, BorderLayout.EAST);
        return footer;
    }

    private void onAddExpense(ActionEvent e) {
        String name = nameField.getText().trim();
        String category = (String) categoryBox.getSelectedItem();
        String amountText = amountField.getText().trim();

        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter an expense name.", "Validation", JOptionPane.WARNING_MESSAGE);
            nameField.requestFocusInWindow();
            return;
        }

        double amount;
        try {
            amount = Double.parseDouble(amountText);
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Please enter a valid number for amount.", "Validation", JOptionPane.WARNING_MESSAGE);
            amountField.requestFocusInWindow();
            return;
        }
        if (amount < 0) {
            JOptionPane.showMessageDialog(this, "Amount cannot be negative.", "Validation", JOptionPane.WARNING_MESSAGE);
            amountField.requestFocusInWindow();
            return;
        }

        tableModel.addRow(new Object[]{name, category, amount});
        clearInputs();
        updateTotal();
    }

    private void clearInputs() {
        nameField.setText("");
        categoryBox.setSelectedIndex(0);
        amountField.setText("");
        nameField.requestFocusInWindow();
    }

    private void updateTotal() {
        double total = 0.0;
        int rowCount = table.getRowCount();
        for (int i = 0; i < rowCount; i++) {
            int modelRow = table.convertRowIndexToModel(i);
            Object val = tableModel.getValueAt(modelRow, 2);
            if (val instanceof Number) {
                total += ((Number) val).doubleValue();
            }
        }
        totalLabel.setText("Total: " + currency.format(total));
    }

    private void onDeleteSelected() {
        int[] selected = table.getSelectedRows();
        if (selected.length == 0) return;
        for (int i = selected.length - 1; i >= 0; i--) {
            int modelRow = table.convertRowIndexToModel(selected[i]);
            tableModel.removeRow(modelRow);
        }
        updateTotal();
    }

    private void onClearAll() {
        if (tableModel.getRowCount() == 0) return;
        int res = JOptionPane.showConfirmDialog(this, "Clear all expenses?", "Confirm", JOptionPane.YES_NO_OPTION);
        if (res == JOptionPane.YES_OPTION) {
            tableModel.setRowCount(0);
            updateTotal();
        }
    }

    private void onExportCSV() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export Expenses");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV Files", "csv"));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            if (!file.getName().toLowerCase().endsWith(".csv")) {
                file = new File(file.getParentFile(), file.getName() + ".csv");
            }
            try (FileWriter fw = new FileWriter(file)) {
                fw.write("Name,Category,Amount\n");
                int rowCount = table.getRowCount();
                for (int i = 0; i < rowCount; i++) {
                    int modelRow = table.convertRowIndexToModel(i);
                    Object name = tableModel.getValueAt(modelRow, 0);
                    Object cat = tableModel.getValueAt(modelRow, 1);
                    Object amt = tableModel.getValueAt(modelRow, 2);
                    fw.write(escapeCsv(String.valueOf(name)) + "," + escapeCsv(String.valueOf(cat)) + "," + String.valueOf(amt) + "\n");
                }
                JOptionPane.showMessageDialog(this, "Exported to " + file.getAbsolutePath());
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Failed to export: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private String escapeCsv(String s) {
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            s = s.replace("\"", "\"\"");
            return "\"" + s + "\"";
        }
        return s;
    }

    private void applyFilter() {
        String sel = (String) filterBox.getSelectedItem();
        if (sel == null || sel.equals("All")) {
            sorter.setRowFilter(null);
        } else {
            sorter.setRowFilter(RowFilter.regexFilter("^" + Pattern.quote(sel) + "$", 1));
        }
        updateTotal();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                    if ("Nimbus".equals(info.getName())) {
                        UIManager.setLookAndFeel(info.getClassName());
                        break;
                    }
                }
            } catch (Exception ignored) {}

            SmartExpenseTracker app = new SmartExpenseTracker();
            app.setVisible(true);
        });
    }
}
