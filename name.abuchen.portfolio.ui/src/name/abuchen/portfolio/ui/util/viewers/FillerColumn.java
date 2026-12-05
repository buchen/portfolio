package name.abuchen.portfolio.ui.util.viewers;

import org.eclipse.jface.layout.TableColumnLayout;
import org.eclipse.jface.layout.TreeColumnLayout;
import org.eclipse.jface.viewers.ColumnLabelProvider;
import org.eclipse.jface.viewers.ColumnPixelData;
import org.eclipse.jface.viewers.TableViewer;
import org.eclipse.jface.viewers.TableViewerColumn;
import org.eclipse.jface.viewers.TreeViewer;
import org.eclipse.jface.viewers.TreeViewerColumn;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Item;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeColumn;
import org.eclipse.swt.widgets.Widget;

/**
 * Empty last column on GTK, which otherwise stretches the last column to the
 * right edge (#4200, #5805). Code that iterates over all columns must skip it,
 * see {@link #isFiller(Widget)}.
 */
public final class FillerColumn
{
    private static final String KEY = "$fillerColumn"; //$NON-NLS-1$
    private static final String MOVE_LISTENER_KEY = "$fillerMoveListener"; //$NON-NLS-1$

    // 0 hides the column on GTK, and GTK warns below the header padding
    private static final int MIN_WIDTH = 10;

    private static final boolean IS_REQUIRED = "gtk".equals(SWT.getPlatform()); //$NON-NLS-1$

    private FillerColumn()
    {
    }

    public static boolean isFiller(Widget column)
    {
        return column != null && column.getData(KEY) != null;
    }

    public static int insertionIndex(Table table)
    {
        TableColumn filler = find(table.getColumns());
        return filler != null ? table.indexOf(filler) : table.getColumnCount();
    }

    public static int insertionIndex(Tree tree)
    {
        TreeColumn filler = find(tree.getColumns());
        return filler != null ? tree.indexOf(filler) : tree.getColumnCount();
    }

    /**
     * Call after columns are added, removed or reordered. Adds no filler to a
     * table without columns.
     */
    public static void ensure(TableViewer viewer, TableColumnLayout layout)
    {
        if (!IS_REQUIRED)
            return;

        Table table = viewer.getTable();

        // keep the filler last by index, so index 0 is never the filler
        TableColumn filler = find(table.getColumns());
        if (filler != null && (table.indexOf(filler) != table.getColumnCount() - 1 || table.getColumnCount() == 1))
        {
            filler.dispose();
            filler = null;
        }

        // callers check for an empty table to create the default columns
        if (table.getColumnCount() == 0)
            return;

        if (filler == null)
        {
            var column = new TableViewerColumn(viewer, SWT.LEFT);
            filler = column.getColumn();
            setup(filler, layout);
            column.setLabelProvider(new EmptyLabelProvider());
        }

        addMoveListener(table.getColumns(), () -> moveToEndLater(table));

        moveToEnd(table);
    }

    /**
     * Call after columns are added, removed or reordered. Adds no filler to a
     * tree without columns.
     */
    public static void ensure(TreeViewer viewer, TreeColumnLayout layout)
    {
        if (!IS_REQUIRED)
            return;

        Tree tree = viewer.getTree();

        // keep the filler last by index: index 0 is the tree hierarchy column
        TreeColumn filler = find(tree.getColumns());
        if (filler != null && (tree.indexOf(filler) != tree.getColumnCount() - 1 || tree.getColumnCount() == 1))
        {
            filler.dispose();
            filler = null;
        }

        // callers check for an empty tree to create the default columns
        if (tree.getColumnCount() == 0)
            return;

        if (filler == null)
        {
            var column = new TreeViewerColumn(viewer, SWT.LEFT);
            filler = column.getColumn();
            setup(filler, layout);
            column.setLabelProvider(new EmptyLabelProvider());
        }

        addMoveListener(tree.getColumns(), () -> moveToEndLater(tree));

        moveToEnd(tree);
    }

    private static void setup(TableColumn filler, TableColumnLayout layout)
    {
        filler.setData(KEY, Boolean.TRUE);
        // register layout data first: on GTK, configuring the column can
        // trigger a layout
        layout.setColumnData(filler, new ColumnPixelData(MIN_WIDTH, false, false));
        filler.setResizable(false);
        filler.setMoveable(false);
    }

    private static void setup(TreeColumn filler, TreeColumnLayout layout)
    {
        filler.setData(KEY, Boolean.TRUE);
        // register layout data first: on GTK, configuring the column can
        // trigger a layout
        layout.setColumnData(filler, new ColumnPixelData(MIN_WIDTH, false, false));
        filler.setResizable(false);
        filler.setMoveable(false);
    }

    private static <T extends Item> T find(T[] columns)
    {
        for (T column : columns)
        {
            if (isFiller(column))
                return column;
        }
        return null;
    }

    // listening to the filler alone is not enough: GTK does not always send
    // it a Move event when a column is dropped behind it
    private static void addMoveListener(Item[] columns, Runnable listener)
    {
        for (Item column : columns)
        {
            if (column.getData(MOVE_LISTENER_KEY) == null)
            {
                column.setData(MOVE_LISTENER_KEY, Boolean.TRUE);
                column.addListener(SWT.Move, e -> listener.run());
            }
        }
    }

    private static void moveToEndLater(Table table)
    {
        table.getDisplay().asyncExec(() -> {
            if (!table.isDisposed())
                moveToEnd(table);
        });
    }

    private static void moveToEndLater(Tree tree)
    {
        tree.getDisplay().asyncExec(() -> {
            if (!tree.isDisposed())
                moveToEnd(tree);
        });
    }

    private static void moveToEnd(Table table)
    {
        TableColumn filler = find(table.getColumns());
        if (filler == null)
            return;

        int[] order = table.getColumnOrder();
        int index = table.indexOf(filler);
        if (order[order.length - 1] != index)
            table.setColumnOrder(withIndexAtEnd(order, index));
    }

    private static void moveToEnd(Tree tree)
    {
        TreeColumn filler = find(tree.getColumns());
        if (filler == null)
            return;

        int[] order = tree.getColumnOrder();
        int index = tree.indexOf(filler);
        if (order[order.length - 1] != index)
            tree.setColumnOrder(withIndexAtEnd(order, index));
    }

    private static int[] withIndexAtEnd(int[] order, int index)
    {
        int[] newOrder = new int[order.length];
        int pos = 0;
        for (int value : order)
        {
            if (value != index)
                newOrder[pos++] = value;
        }
        newOrder[pos] = index;
        return newOrder;
    }

    private static final class EmptyLabelProvider extends ColumnLabelProvider
    {
        @Override
        public String getText(Object element)
        {
            return ""; //$NON-NLS-1$
        }
    }
}
