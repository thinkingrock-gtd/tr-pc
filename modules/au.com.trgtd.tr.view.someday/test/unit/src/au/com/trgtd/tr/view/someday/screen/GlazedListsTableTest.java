package au.com.trgtd.tr.view.someday.screen;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import au.com.trgtd.tr.swing.TableRepaint;
import ca.odell.glazedlists.BasicEventList;
import ca.odell.glazedlists.EventList;
import ca.odell.glazedlists.FilterList;
import ca.odell.glazedlists.SortedList;
import ca.odell.glazedlists.gui.TableFormat;
import ca.odell.glazedlists.swing.DefaultEventSelectionModel;
import ca.odell.glazedlists.swing.DefaultEventTableModel;
import ca.odell.glazedlists.swing.GlazedListsSwing;
import java.awt.Rectangle;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import org.junit.Before;
import org.junit.Test;

/**
 * Tests the table setup used by the list views (filter, sort, one swing thread
 * proxy shared by table and selection model) with glazedlists.
 */
public class GlazedListsTableTest {

    private static final int ROWS = 14;

    /** Records the regions the table requests to be repainted. */
    private static class RecordingTable extends JTable {
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;

        RecordingTable(DefaultEventTableModel<String> model) {
            super(model);
        }

        @Override
        public void repaint(long tm, int x, int y, int width, int height) {
            if (width > 0 && height > 0) {
                minY = Math.min(minY, y);
                maxY = Math.max(maxY, y + height);
            }
            super.repaint(tm, x, y, width, height);
        }

        void reset() {
            minY = Integer.MAX_VALUE;
            maxY = Integer.MIN_VALUE;
        }
    }

    private static final TableFormat<String> FORMAT = new TableFormat<>() {
        @Override
        public int getColumnCount() {
            return 1;
        }

        @Override
        public String getColumnName(int column) {
            return "Name";
        }

        @Override
        public Object getColumnValue(String item, int column) {
            return item;
        }
    };

    private FilterList<String> filterList;
    private SortedList<String> sortedList;
    private DefaultEventTableModel<String> tableModel;
    private DefaultEventSelectionModel<String> selectionModel;
    private RecordingTable table;

    @Before
    public void setUp() throws Exception {
        onEdt(() -> {
            EventList<String> source = new BasicEventList<>();
            for (int i = 0; i < ROWS; i++) {
                source.add(String.format("item %02d", i));
            }
            filterList = new FilterList<>(source);
            sortedList = new SortedList<>(filterList);
            EventList<String> proxy = GlazedListsSwing.swingThreadProxyList(sortedList);
            tableModel = new DefaultEventTableModel<>(proxy, FORMAT);
            selectionModel = new DefaultEventSelectionModel<>(proxy);
            table = new RecordingTable(tableModel);
            table.setSelectionModel(selectionModel);
            table.setSize(200, ROWS * table.getRowHeight());
        });
    }

    private static void onEdt(Runnable runnable) throws Exception {
        SwingUtilities.invokeAndWait(runnable);
    }

    @Test
    public void narrowingFilterRepaintsAllRemovedRows() throws Exception {
        onEdt(() -> {
            TableRepaint.repaintOnRowsDeleted(table);
            table.reset();

            // keep rows that are not next to each other: several deleted blocks
            Set<String> keep = Set.of("item 00", "item 05", "item 09");
            filterList.setMatcher(keep::contains);

            assertEquals(3, tableModel.getRowCount());
            assertEquals("item 05", tableModel.getElementAt(1));
            Rectangle area = new Rectangle(0, table.minY, table.getWidth(), table.maxY - table.minY);
            assertTrue("repainted area " + area + " must cover all " + ROWS + " previous rows",
                    table.minY <= 0 && table.maxY >= ROWS * table.getRowHeight());
        });
    }

    @Test
    public void sortingReordersTableRows() throws Exception {
        onEdt(() -> {
            sortedList.setComparator(Comparator.reverseOrder());

            assertEquals(ROWS, tableModel.getRowCount());
            assertEquals("item 13", tableModel.getValueAt(0, 0));
            assertEquals("item 00", tableModel.getValueAt(ROWS - 1, 0));
        });
    }

    @Test
    public void selectionStaysOnEntryWhenSortOrderChanges() throws Exception {
        onEdt(() -> {
            selectionModel.setSelectionInterval(2, 2);
            assertEquals(List.of("item 02"), List.copyOf(selectionModel.getSelected()));

            sortedList.setComparator(Comparator.reverseOrder());

            assertEquals(List.of("item 02"), List.copyOf(selectionModel.getSelected()));
            assertEquals(ROWS - 1 - 2, selectionModel.getMinSelectionIndex());
        });
    }

    @Test
    public void filteringKeepsSortOrder() throws Exception {
        onEdt(() -> {
            sortedList.setComparator(Comparator.reverseOrder());
            filterList.setMatcher(item -> item.endsWith("1") || item.endsWith("3"));

            assertEquals(4, tableModel.getRowCount());
            assertEquals("item 13", tableModel.getElementAt(0));
            assertEquals("item 11", tableModel.getElementAt(1));
            assertEquals("item 03", tableModel.getElementAt(2));
            assertEquals("item 01", tableModel.getElementAt(3));
        });
    }
}
