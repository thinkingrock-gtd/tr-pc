package au.com.trgtd.tr.swing;

import static org.junit.Assert.assertEquals;

import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import org.junit.Test;

public class TableRepaintTest {

    /** Counts calls of repaint() without arguments (whole table). */
    private static class CountingTable extends JTable {
        int fullRepaints;

        CountingTable(DefaultTableModel model) {
            super(model);
        }

        @Override
        public void repaint() {
            fullRepaints++;
            super.repaint();
        }
    }

    private static DefaultTableModel model(int rows) {
        DefaultTableModel model = new DefaultTableModel(0, 1);
        for (int i = 0; i < rows; i++) {
            model.addRow(new Object[]{"row " + i});
        }
        return model;
    }

    @Test
    public void repaintsWholeTableWhenRowsAreDeleted() {
        DefaultTableModel model = model(5);
        CountingTable table = new CountingTable(model);
        TableRepaint.repaintOnRowsDeleted(table);
        table.fullRepaints = 0;

        model.removeRow(3);
        model.removeRow(1);

        assertEquals(2, table.fullRepaints);
    }

    @Test
    public void doesNotRepaintWholeTableOnInsertOrUpdate() {
        DefaultTableModel model = model(2);
        CountingTable table = new CountingTable(model);
        TableRepaint.repaintOnRowsDeleted(table);
        table.fullRepaints = 0;

        model.addRow(new Object[]{"new"});
        model.setValueAt("changed", 0, 0);

        assertEquals(0, table.fullRepaints);
    }
}
