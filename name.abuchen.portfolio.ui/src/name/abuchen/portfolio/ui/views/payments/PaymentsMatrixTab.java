package name.abuchen.portfolio.ui.views.payments;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToLongFunction;
import java.util.stream.IntStream;

import jakarta.inject.Inject;

import org.eclipse.e4.ui.services.IStylingEngine;
import org.eclipse.jface.action.Action;
import org.eclipse.jface.action.IMenuManager;
import org.eclipse.jface.action.MenuManager;
import org.eclipse.jface.action.Separator;
import org.eclipse.jface.layout.TableColumnLayout;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.resource.FontDescriptor;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.jface.resource.LocalResourceManager;
import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.jface.viewers.ColumnLabelProvider;
import org.eclipse.jface.viewers.ColumnPixelData;
import org.eclipse.jface.viewers.ColumnViewerToolTipSupport;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.TableViewer;
import org.eclipse.jface.viewers.TableViewerColumn;
import org.eclipse.jface.viewers.Viewer;
import org.eclipse.jface.viewers.ViewerComparator;
import org.eclipse.jface.window.ToolTip;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.KeyListener;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Layout;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;

import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.InvestmentVehicle;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.snapshot.filter.ReadOnlyAccount;
import name.abuchen.portfolio.ui.Messages;
import name.abuchen.portfolio.ui.editor.AbstractFinanceView;
import name.abuchen.portfolio.ui.selection.SecuritySelection;
import name.abuchen.portfolio.ui.selection.SelectionService;
import name.abuchen.portfolio.ui.util.ContextMenu;
import name.abuchen.portfolio.ui.util.LogoManager;
import name.abuchen.portfolio.ui.util.SimpleAction;
import name.abuchen.portfolio.ui.util.TableViewerCSVExporter;
import name.abuchen.portfolio.ui.util.viewers.ColumnViewerSorter;
import name.abuchen.portfolio.ui.util.viewers.CopyPasteSupport;
import name.abuchen.portfolio.ui.util.viewers.SafeTableColumnLayout;
import name.abuchen.portfolio.ui.views.AccountContextMenu;
import name.abuchen.portfolio.ui.views.SecurityContextMenu;
import name.abuchen.portfolio.ui.views.payments.PaymentsViewModel.Line;
import name.abuchen.portfolio.util.TextUtil;

public abstract class PaymentsMatrixTab implements PaymentsTab
{
    /**
     * Places the table with the fixed security column on the left and the
     * scrollable matrix table on the right. The fixed table ends above the
     * horizontal scroll bar of the matrix so that both tables show the same
     * rows. It is wider than its clipping composite so that its vertical
     * scroll bar is cut off - scrolling is driven by the matrix table.
     */
    private final class FixedColumnLayout extends Layout
    {
        @Override
        protected Point computeSize(Composite composite, int wHint, int hHint, boolean flushCache)
        {
            var fixedWidth = getFixedColumnWidth();
            var size = tableViewer.getTable().getParent().computeSize(
                            wHint == SWT.DEFAULT ? SWT.DEFAULT : Math.max(0, wHint - fixedWidth), hHint,
                            flushCache);
            return new Point(size.x + fixedWidth, size.y);
        }

        @Override
        protected void layout(Composite composite, boolean flushCache)
        {
            var area = composite.getClientArea();
            var fixedWidth = getFixedWidth(area.width);
            var fixedHeight = getFixedTableHeight(area.height);

            fixedClip.setBounds(area.x, area.y, fixedWidth, fixedHeight);

            // the table always contains the complete security column (and
            // the filler column). A long security name is cut off by the
            // clipping composite.
            var fixedTable = fixedViewer.getTable();
            var verticalBar = fixedTable.getVerticalBar();
            var verticalBarWidth = verticalBar != null ? verticalBar.getSize().x : 0;
            fixedTable.setBounds(0, 0, getFixedColumnWidth() + FILLER_WIDTH + verticalBarWidth, fixedHeight);

            tableViewer.getTable().getParent().setBounds(area.x + fixedWidth, area.y,
                            Math.max(0, area.width - fixedWidth), area.height);
        }
    }

    @Inject
    private IStylingEngine stylingEngine;

    @Inject
    protected AbstractFinanceView view;

    @Inject
    private SelectionService selectionService;

    @Inject
    protected PaymentsViewModel model;

    @Inject
    protected IPreferenceStore preferences;

    protected boolean columnsInReverseOrder = false;
    protected boolean showAverageColumn = false;
    protected boolean showOnlyFirstYear = false;

    protected Font boldFont;
    protected TableColumnLayout tableLayout;
    protected TableViewer tableViewer;

    /**
     * Table with the security column that stays in place while the matrix is
     * scrolled horizontally (see #4432). It shows the same elements in the
     * same order as {@link #tableViewer}.
     */
    private static final int FILLER_WIDTH = 1;

    private TableViewer fixedViewer;
    private Composite fixedClip;

    /**
     * Sort direction of the (hidden) security column of the matrix table. The
     * sort indicator is shown only in the fixed table.
     */
    private int nameSortDirection = SWT.UP;

    @Override
    public void addExportActions(IMenuManager manager)
    {
        manager.add(new SimpleAction(MessageFormat.format(Messages.LabelExport, getLabel()),
                        a -> new TableViewerCSVExporter(tableViewer).export(getLabel() + ".csv"))); //$NON-NLS-1$
    }

    private String getKeyForReverseOrder()
    {
        // Separate keys for sub-classes
        return this.getClass().getSimpleName() + "-columnsInReverseOrder"; //$NON-NLS-1$
    }

    private String getKeyForShowAverage()
    {
        // Separate keys for sub-classes
        return this.getClass().getSimpleName() + "-showAverages"; //$NON-NLS-1$
    }

    private String getKeyForShowOnlyFirstYear()
    {
        // Separate keys for sub-classes. The suffix is kept as
        // "-showOnlyOneYear" for backward compatibility with stored preferences.
        return this.getClass().getSimpleName() + "-showOnlyOneYear"; //$NON-NLS-1$
    }

    protected void addReverseColumnAction(IMenuManager manager)
    {
        Action action = new SimpleAction(Messages.LabelColumnsInReverseOrder, a -> {
            columnsInReverseOrder = !columnsInReverseOrder;
            updateColumnOrder();
            preferences.setValue(getKeyForReverseOrder(), columnsInReverseOrder);
        });
        action.setChecked(columnsInReverseOrder);
        manager.add(action);
    }

    protected void addAverageColumnAction(IMenuManager manager)
    {
        Action action = new SimpleAction(Messages.LabelShowAverage, a -> {
            showAverageColumn = !showAverageColumn;
            preferences.setValue(getKeyForShowAverage(), showAverageColumn);

            model.fireUpdateChange();
        });
        action.setChecked(showAverageColumn);
        manager.add(action);
    }

    protected void addShowOnlyFirstYearAction(IMenuManager manager)
    {
        Action action = new SimpleAction(Messages.LabelShowOnlyOneYear, a -> {
            showOnlyFirstYear = !showOnlyFirstYear;
            updateColumns(tableViewer, tableLayout);
            preferences.setValue(getKeyForShowOnlyFirstYear(), showOnlyFirstYear);
        });
        action.setChecked(showOnlyFirstYear);
        manager.add(action);
    }

    protected void addSumColumnAction(IMenuManager manager)
    {
        manager.add(new Separator());
        MenuManager submenu = new MenuManager(Messages.PrefTitlePresentation);
        manager.add(submenu);

        Action action = new SimpleAction(Messages.LabelTotalsAtTheTop, a -> {
            model.setHideTotalsAtTheTop(!model.isHideTotalsAtTheTop());
            preferences.setValue(PaymentsViewInput.TOP, model.isHideTotalsAtTheTop());

            // make sure *all* sum rows are updated (not only from this view)
            model.fireUpdateChange();
        });
        action.setChecked(!model.isHideTotalsAtTheTop());
        submenu.add(action);

        action = new SimpleAction(Messages.LabelTotalsAtTheBottom, a -> {
            model.setHideTotalsAtTheBottom(!model.isHideTotalsAtTheBottom());
            preferences.setValue(PaymentsViewInput.BOTTOM, model.isHideTotalsAtTheBottom());

            // make sure *all* sum rows are updated (not only from this view)
            model.fireUpdateChange();
        });
        action.setChecked(!model.isHideTotalsAtTheBottom());
        submenu.add(action);
    }

    @Override
    public final Control createControl(Composite parent)
    {
        Composite container = new Composite(parent, SWT.NONE);

        columnsInReverseOrder = preferences.getBoolean(getKeyForReverseOrder());
        showAverageColumn = preferences.getBoolean(getKeyForShowAverage());
        showOnlyFirstYear = preferences.getBoolean(getKeyForShowOnlyFirstYear());

        fixedClip = new Composite(container, SWT.NONE);
        fixedViewer = new TableViewer(fixedClip, SWT.FULL_SELECTION);

        Composite tableContainer = new Composite(container, SWT.NONE);
        tableLayout = new SafeTableColumnLayout();
        tableContainer.setLayout(tableLayout);

        tableViewer = new TableViewer(tableContainer, SWT.FULL_SELECTION);
        ColumnViewerToolTipSupport.enableFor(tableViewer, ToolTip.NO_RECREATE);
        CopyPasteSupport.enableFor(tableViewer);
        CopyPasteSupport.enableFor(fixedViewer, tableViewer);

        container.setLayout(new FixedColumnLayout());

        // make sure to apply the styles (including font information to the
        // table) before creating the bold font. Otherwise the font does not
        // match the styles in CSS
        stylingEngine.style(tableViewer.getTable());
        stylingEngine.style(fixedViewer.getTable());

        LocalResourceManager resources = new LocalResourceManager(JFaceResources.getResources(), parent);
        boldFont = resources.create(FontDescriptor.createFrom(tableViewer.getTable().getFont()).setStyle(SWT.BOLD));

        createFixedVehicleColumn(container);
        createColumns(tableViewer, tableLayout);
        hookSortListener();
        updateColumnOrder();

        tableViewer.getTable().setHeaderVisible(true);
        tableViewer.getTable().setLinesVisible(true);
        fixedViewer.getTable().setHeaderVisible(true);
        fixedViewer.getTable().setLinesVisible(true);

        tableViewer.setContentProvider(ArrayContentProvider.getInstance());
        fixedViewer.setContentProvider(ArrayContentProvider.getInstance());

        // the fixed table is always sorted like the matrix table
        fixedViewer.setComparator(new ViewerComparator()
        {
            @Override
            public int compare(Viewer viewer, Object e1, Object e2)
            {
                var comparator = tableViewer.getComparator();
                return comparator != null ? comparator.compare(tableViewer, e1, e2) : 0;
            }
        });

        tableViewer.addSelectionChangedListener(event -> {
            IStructuredSelection selection = event.getStructuredSelection();
            view.setInformationPaneInput(selection.getFirstElement());
            if (!selection.isEmpty())
            {
                InvestmentVehicle vehicle = ((PaymentsViewModel.Line) selection.getFirstElement()).getVehicle();
                if (vehicle instanceof Security security)
                    selectionService.setSelection(new SecuritySelection(model.getClient(), security));
            }
        });

        hookSynchronization(container);

        tableViewer.setInput(model.getAllLines());
        fixedViewer.setInput(model.getAllLines());

        packColumns();
        syncFixedTable();

        model.addUpdateListener(() -> updateColumns(tableViewer, tableLayout));

        new ContextMenu(tableViewer.getControl(), this::fillContextMenu).hook();
        new ContextMenu(fixedViewer.getControl(), this::fillContextMenu).hook();
        hookKeyListener(tableViewer.getControl());
        hookKeyListener(fixedViewer.getControl());

        return container;
    }

    private void createFixedVehicleColumn(Composite container)
    {
        var column = new TableViewerColumn(fixedViewer, SWT.NONE);
        column.getColumn().setText(Messages.ColumnSecurity);
        column.getColumn().setWidth(200);
        column.setLabelProvider(createVehicleLabelProvider());

        // sorting by name is done by the (hidden) security column of the
        // matrix table which defines the order of both tables
        column.getColumn().addListener(SWT.Selection, event -> {
            var table = tableViewer.getTable();
            if (table.getColumnCount() > 0)
                table.getColumn(0).notifyListeners(SWT.Selection, new Event());
        });

        // keep the matrix table next to the fixed column. Only lay out if the
        // width has changed: setting the bounds of the table resizes columns
        // on GTK
        column.getColumn().addListener(SWT.Resize, event -> {
            if (fixedClip.getSize().x != getFixedWidth(container.getClientArea().width))
                container.layout();
        });

        // On GTK, the last column fills up the remaining width of the table.
        // Add a filler column so that the security column keeps its width. The
        // filler is cut off together with the vertical scroll bar. It must not
        // have a width of 0 as GTK hides such columns.
        var filler = new TableViewerColumn(fixedViewer, SWT.NONE);
        filler.getColumn().setWidth(FILLER_WIDTH);
        filler.getColumn().setResizable(false);
        filler.setLabelProvider(ColumnLabelProvider.createTextProvider(element -> "")); //$NON-NLS-1$
    }

    /**
     * Returns the visible width of the fixed security column. It takes at most
     * half of the available width so that the matrix stays usable with long
     * security names and narrow windows.
     */
    private int getFixedWidth(int availableWidth)
    {
        return Math.min(getFixedColumnWidth(), availableWidth / 2);
    }

    private int getFixedColumnWidth()
    {
        var table = fixedViewer.getTable();
        return table.getColumnCount() > 0 ? table.getColumn(0).getWidth() : 0;
    }

    /**
     * Returns the height of the fixed table: it ends above the horizontal
     * scroll bar of the matrix table so that both tables show the same number
     * of rows.
     */
    private int getFixedTableHeight(int availableHeight)
    {
        var horizontalBar = tableViewer.getTable().getHorizontalBar();
        var horizontalBarHeight = horizontalBar != null && horizontalBar.getVisible() ? horizontalBar.getSize().y
                        : 0;
        return Math.max(0, availableHeight - horizontalBarHeight);
    }

    private void hookSynchronization(Composite container)
    {
        Table table = tableViewer.getTable();
        Table fixedTable = fixedViewer.getTable();

        // selection
        fixedTable.addListener(SWT.Selection, event -> {
            tableViewer.setSelection(fixedViewer.getStructuredSelection(), true);
            syncTopIndex();
        });
        table.addListener(SWT.Selection, event -> {
            fixedTable.setSelection(table.getSelectionIndices());
            syncTopIndex();
        });

        // vertical scrolling: the matrix table scrolls, the fixed table
        // follows. Scrolling is not always reported via the scroll bar (e.g.
        // keyboard navigation, revealing the selection), therefore check also
        // when the matrix table is painted.
        var verticalBar = table.getVerticalBar();
        if (verticalBar != null)
            verticalBar.addListener(SWT.Selection, event -> syncTopIndex());
        table.addListener(SWT.Paint, event -> {
            syncTopIndex();

            // the horizontal scroll bar of the matrix table comes and goes
            // with the width of the columns
            if (fixedClip.getSize().y != getFixedTableHeight(container.getClientArea().height))
                container.getDisplay().asyncExec(() -> {
                    if (!container.isDisposed())
                        container.layout();
                });
        });

        // mouse wheel over the fixed table scrolls the matrix table
        fixedTable.addListener(SWT.MouseVerticalWheel, event -> {
            event.doit = false;
            table.setTopIndex(Math.max(0, table.getTopIndex() - event.count));
            syncTopIndex();
        });
    }

    private void syncTopIndex()
    {
        var table = tableViewer.getTable();
        var fixedTable = fixedViewer.getTable();

        // On GTK, tables scroll by pixel and the scroll bar selection is the
        // pixel offset. Setting the top index would align the fixed table to
        // a row boundary while the matrix shows a partial row.
        if ("gtk".equals(SWT.getPlatform())) //$NON-NLS-1$
        {
            var verticalBar = table.getVerticalBar();
            var fixedVerticalBar = fixedTable.getVerticalBar();
            if (verticalBar != null && fixedVerticalBar != null)
            {
                if (fixedVerticalBar.getSelection() != verticalBar.getSelection())
                    fixedVerticalBar.setSelection(verticalBar.getSelection());
                return;
            }
        }

        if (fixedTable.getTopIndex() != table.getTopIndex())
            fixedTable.setTopIndex(table.getTopIndex());
    }

    /**
     * Updates the fixed table after the matrix table has been sorted.
     */
    private void hookSortListener()
    {
        // the listener is registered after the sorter of the column (see
        // ColumnViewerSorter) and therefore runs after the matrix is sorted
        for (TableColumn column : tableViewer.getTable().getColumns())
            column.addListener(SWT.Selection, event -> syncFixedTable());
    }

    private void syncFixedTable()
    {
        var table = tableViewer.getTable();
        var fixedTable = fixedViewer.getTable();

        // show the sort indicator in the fixed table if the matrix is sorted
        // by the (hidden) security column. The matrix must not show it: on
        // Windows the indicator of the hidden column is drawn into the header
        // of the next column.
        var isSortedByName = table.getColumnCount() > 0 && table.getSortColumn() == table.getColumn(0);
        if (isSortedByName && table.getSortDirection() != SWT.NONE)
        {
            nameSortDirection = table.getSortDirection();
            table.setSortDirection(SWT.NONE);
        }

        fixedTable.setSortColumn(isSortedByName ? fixedTable.getColumn(0) : null);
        fixedTable.setSortDirection(isSortedByName ? nameSortDirection : SWT.NONE);

        fixedViewer.refresh();
        fixedTable.setSelection(table.getSelectionIndices());
        syncTopIndex();
    }

    private void packColumns()
    {
        // skip the first column: it is the hidden security column (see
        // createVehicleColumn)
        var columns = tableViewer.getTable().getColumns();
        for (var ii = 1; ii < columns.length; ii++)
            columns[ii].pack();

        fixedViewer.getTable().getColumn(0).pack();
    }

    protected abstract void createColumns(TableViewer records, TableColumnLayout layout);

    protected abstract void updateColumnOrder();

    /**
     * Sets column order according to the preferences (e.g., reverse the
     * columns) while keeping the start and ending columns fixed.
     *
     * @param startOffset
     *            Number of unchanged columns at the start
     * @param endOffset
     *            Number of unchanged columns at the end
     */
    protected void setColumnOrder(int startOffset, int endOffset)
    {
        // Natural order for all columns
        List<Integer> columnList = new ArrayList<>();
        IntStream.range(0, tableViewer.getTable().getColumnCount()).forEachOrdered(columnList::add);

        if (columnsInReverseOrder)
        {
            // subList is view of original list => original list is changed
            Collections.reverse(columnList.subList(startOffset, columnList.size() - endOffset));
        }

        int[] newColumnOrder = columnList.stream().mapToInt(i -> i).toArray();
        tableViewer.getTable().setColumnOrder(newColumnOrder);
    }

    /**
     * Creates the security column of the matrix table. The column is hidden
     * because the security is shown in the fixed table on the left. It must be
     * the first column: it defines the sort order by name, keeps the security
     * in the CSV export and when copying rows, and on Windows the first column
     * of a table cannot be right-aligned.
     */
    protected void createVehicleColumn(TableViewer records, TableColumnLayout layout, boolean isSorted)
    {
        TableViewerColumn column = new TableViewerColumn(records, SWT.NONE);
        // register layout data first: on GTK, configuring the column can trigger a layout
        layout.setColumnData(column.getColumn(), new ColumnPixelData(0, false));

        column.getColumn().setText(Messages.ColumnSecurity);
        column.getColumn().setResizable(false);
        column.setLabelProvider(createVehicleLabelProvider());

        createSorter((l1, l2) -> TextUtil.compare(l1.getVehicle().getName(), l2.getVehicle().getName()))
                        .attachTo(records, column, isSorted);
    }

    private ColumnLabelProvider createVehicleLabelProvider()
    {
        return new ColumnLabelProvider()
        {
            @Override
            public Image getImage(Object element)
            {
                InvestmentVehicle vehicle = ((PaymentsViewModel.Line) element).getVehicle();
                return LogoManager.instance().getDefaultColumnImage(vehicle, model.getClient().getSettings());
            }

            @Override
            public String getText(Object element)
            {
                InvestmentVehicle vehicle = ((PaymentsViewModel.Line) element).getVehicle();
                if (vehicle != null)
                    return vehicle.getName();
                return (((PaymentsViewModel.Line) element).getConsolidatedRetired()
                                ? Messages.LabelPaymentsConsolidateRetired
                                : Messages.ColumnSum);
            }

            @Override
            public Font getFont(Object element)
            {
                InvestmentVehicle vehicle = ((PaymentsViewModel.Line) element).getVehicle();
                return vehicle != null || ((PaymentsViewModel.Line) element).getConsolidatedRetired() ? null : boldFont;
            }
        };
    }

    protected ColumnViewerSorter createSorter(Comparator<PaymentsViewModel.Line> comparator)
    {
        return ColumnViewerSorter.create((o1, o2) -> {
            int direction = ColumnViewerSorter.SortingContext.getSortDirection();

            PaymentsViewModel.Line line1 = (PaymentsViewModel.Line) o1;
            PaymentsViewModel.Line line2 = (PaymentsViewModel.Line) o2;

            if (line1.getVehicle() == null)
                return direction == SWT.UP ^ line1.isHeader() ? 1 : -1;
            if (line2.getVehicle() == null)
                return direction == SWT.UP ^ line2.isHeader() ? -1 : 1;

            return comparator.compare(line1, line2);
        });
    }

    /**
     * Sums up the payments of the first year (i.e. the first up to twelve
     * months) of the given line.
     */
    protected long sumFirstYear(PaymentsViewModel.Line line)
    {
        var noOfMonths = Math.min(12, line.getNoOfMonths());

        var sum = 0L;
        for (var ii = 0; ii < noOfMonths; ii++)
            sum += line.getValue(ii);

        return sum;
    }

    protected void createSumColumn(TableViewer records, TableColumnLayout layout, boolean showOnlyFirstYear)
    {
        ToLongFunction<PaymentsViewModel.Line> valueFunction = line -> showOnlyFirstYear ? sumFirstYear(line)
                        : line.getSum();

        TableViewerColumn column;
        column = new TableViewerColumn(records, SWT.RIGHT);
        // register layout data first: on GTK, configuring the column can trigger a layout
        layout.setColumnData(column.getColumn(), new ColumnPixelData(200));

        column.getColumn().setText(Messages.ColumnSum);
        column.setLabelProvider(new ColumnLabelProvider()
        {
            @Override
            public String getText(Object element)
            {
                PaymentsViewModel.Line line = (PaymentsViewModel.Line) element;
                return Values.Amount.formatNonZero(valueFunction.applyAsLong(line));
            }

            @Override
            public Font getFont(Object element)
            {
                return ((PaymentsViewModel.Line) element).getConsolidatedRetired() ? null : boldFont;
            }
        });

        createSorter((l1, l2) -> Long.compare(valueFunction.applyAsLong(l1), valueFunction.applyAsLong(l2)))
                        .attachTo(records, column);
    }

    protected void updateColumns(TableViewer records, TableColumnLayout layout)
    {
        // defer the layout of the table container until all columns have been
        // recreated. Otherwise GTK may lay out the table while new columns are
        // only partially initialized.
        var container = records.getTable().getParent();
        container.setLayoutDeferred(true);

        try
        {
            // first add, then remove columns
            // (otherwise rendering of first column is broken)
            records.getTable().setRedraw(false);

            int count = records.getTable().getColumnCount();

            createColumns(records, layout);

            for (int ii = 0; ii < count; ii++)
                records.getTable().getColumn(0).dispose();

            hookSortListener();
            updateColumnOrder();

            records.setInput(model.getAllLines());
            fixedViewer.setInput(model.getAllLines());

            packColumns();
        }
        finally
        {
            container.setLayoutDeferred(false);
            records.refresh();
            syncFixedTable();
            records.getTable().setRedraw(true);
        }
    }

    private void fillContextMenu(IMenuManager manager)
    {
        IStructuredSelection selection = tableViewer.getStructuredSelection();

        if (selection.isEmpty() || selection.size() > 1)
            return;

        Line line = (Line) selection.getFirstElement();
        InvestmentVehicle vehicle = line.getVehicle();
        if (vehicle instanceof Account account)
        {
            new AccountContextMenu(view).menuAboutToShow(manager, ReadOnlyAccount.unwrap(account), null);
        }
        else if (vehicle instanceof Security security)
        {
            new SecurityContextMenu(view).menuAboutToShow(manager, security);
        }
    }

    private void hookKeyListener(Control control)
    {
        control.addKeyListener(KeyListener.keyPressedAdapter(e -> {
            var selection = tableViewer.getStructuredSelection();
            if (selection.isEmpty() || selection.size() > 1)
                return;

            var line = (Line) selection.getFirstElement();
            var vehicle = line.getVehicle();
            if (vehicle instanceof Security security)
            {
                new SecurityContextMenu(view).handleEditKey(e, security);
            }
        }));
    }
}
