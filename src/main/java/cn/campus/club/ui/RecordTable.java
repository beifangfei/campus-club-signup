package cn.campus.club.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SortOrder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;

final class RecordTable<T> extends JTable {
    record Column<T>(String name, Class<?> type, Function<T, ?> value) {
        Column(String name, Function<T, ?> value) {
            this(name, String.class, value);
        }
    }

    private final Rows<T> rows;

    RecordTable(List<Column<T>> columns) {
        this(new Rows<>(columns));
    }

    private RecordTable(Rows<T> rows) {
        super(rows);
        this.rows = rows;
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        setRowHeight(39);
        setFillsViewportHeight(true);
        setAutoCreateRowSorter(true);
        setShowVerticalLines(false);
        setGridColor(Ui.LINE);
        setBackground(Ui.PAPER);
        setSelectionBackground(Ui.SAGE);
        setSelectionForeground(Ui.INK);
        getTableHeader().setPreferredSize(new Dimension(0, 38));
        getTableHeader().setReorderingAllowed(false);
        var header = new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                int modelColumn = table.convertColumnIndexToModel(column);
                var keys = table.getRowSorter().getSortKeys();
                if (!keys.isEmpty() && keys.get(0).getColumn() == modelColumn) {
                    setText(getText() + (keys.get(0).getSortOrder() == SortOrder.DESCENDING ? " ↓" : " ↑"));
                }
                setBackground(Ui.SAGE);
                setForeground(Ui.INK);
                setFont(table.getFont().deriveFont(Font.BOLD));
                setHorizontalAlignment(table.getColumnClass(modelColumn) == Integer.class ? JLabel.CENTER : JLabel.LEADING);
                setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 7));
                return this;
            }
        };
        getTableHeader().setDefaultRenderer(header);
    }

    @Override public Component prepareRenderer(TableCellRenderer renderer, int row, int column) {
        var view = super.prepareRenderer(renderer, row, column);
        if (view instanceof JLabel cell) {
            var padding = BorderFactory.createEmptyBorder(0, 12, 0, 7);
            cell.setBorder(hasFocus() && isCellSelected(row, column)
                    ? BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, Ui.PINE), padding)
                    : padding);
            cell.setToolTipText(cell.getText());
            cell.setHorizontalAlignment(getValueAt(row, column) instanceof Number ? JLabel.CENTER : JLabel.LEADING);
            if (isRowSelected(row)) {
                cell.setBackground(Ui.SAGE);
                cell.setForeground(Ui.INK);
            } else {
                cell.setBackground(row % 2 == 0 ? Ui.PAPER : new Color(248, 249, 243));
                cell.setForeground(switch (cell.getText()) {
                    case "报名成功", "报名中" -> Ui.PINE;
                    case "候补中", "可候补" -> new Color(133, 77, 27);
                    case "已取消", "报名截止", "已开始" -> Ui.MUTED;
                    default -> Ui.INK;
                });
            }
        }
        return view;
    }

    void replace(List<T> values) {
        clearSelection();
        rows.values = new ArrayList<>(values);
        rows.fireTableDataChanged();
    }

    T selected() {
        int row = getSelectedRow();
        return row < 0 ? null : rows.values.get(convertRowIndexToModel(row));
    }

    void selectMatching(java.util.function.Predicate<T> predicate) {
        for (int i = 0; i < rows.values.size(); i++) {
            if (predicate.test(rows.values.get(i))) {
                int view = convertRowIndexToView(i);
                if (view >= 0) {
                    setRowSelectionInterval(view, view);
                    scrollRectToVisible(getCellRect(view, 0, true));
                }
                return;
            }
        }
    }

    private static final class Rows<T> extends AbstractTableModel {
        private final List<Column<T>> columns;
        private List<T> values = List.of();

        private Rows(List<Column<T>> columns) {
            this.columns = List.copyOf(columns);
        }

        @Override public int getRowCount() { return values.size(); }
        @Override public int getColumnCount() { return columns.size(); }
        @Override public String getColumnName(int column) { return columns.get(column).name(); }
        @Override public Class<?> getColumnClass(int column) { return columns.get(column).type(); }
        @Override public Object getValueAt(int row, int column) {
            return columns.get(column).value().apply(values.get(row));
        }
    }
}
