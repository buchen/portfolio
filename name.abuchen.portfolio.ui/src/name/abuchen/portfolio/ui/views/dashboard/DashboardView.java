package name.abuchen.portfolio.ui.views.dashboard;

import static name.abuchen.portfolio.util.CollectorsUtil.toMutableList;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.Supplier;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Inject;

import org.eclipse.core.runtime.Platform;
import org.eclipse.e4.ui.di.UISynchronize;
import org.eclipse.jface.action.Action;
import org.eclipse.jface.action.ContributionItem;
import org.eclipse.jface.action.IMenuManager;
import org.eclipse.jface.action.MenuManager;
import org.eclipse.jface.action.Separator;
import org.eclipse.jface.action.ToolBarManager;
import org.eclipse.jface.dialogs.InputDialog;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.layout.GridLayoutFactory;
import org.eclipse.jface.util.LocalSelectionTransfer;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.jface.window.Window;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.ScrolledComposite;
import org.eclipse.swt.dnd.DND;
import org.eclipse.swt.dnd.DragSource;
import org.eclipse.swt.dnd.DragSourceAdapter;
import org.eclipse.swt.dnd.DragSourceEvent;
import org.eclipse.swt.dnd.DropTarget;
import org.eclipse.swt.dnd.DropTargetAdapter;
import org.eclipse.swt.dnd.DropTargetEvent;
import org.eclipse.swt.events.ControlListener;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;

import name.abuchen.portfolio.model.Dashboard;
import name.abuchen.portfolio.model.Dashboard.Widget;
import name.abuchen.portfolio.ui.Images;
import name.abuchen.portfolio.ui.Messages;
import name.abuchen.portfolio.ui.PortfolioPlugin;
import name.abuchen.portfolio.ui.UIConstants;
import name.abuchen.portfolio.ui.editor.PartPersistedState;
import name.abuchen.portfolio.ui.util.Colors;
import name.abuchen.portfolio.ui.util.ConfirmAction;
import name.abuchen.portfolio.ui.util.ContextMenu;
import name.abuchen.portfolio.ui.util.DropDown;
import name.abuchen.portfolio.ui.util.InfoToolTip;
import name.abuchen.portfolio.ui.util.SimpleAction;
import name.abuchen.portfolio.ui.views.AbstractHistoricView;
import name.abuchen.portfolio.ui.views.panes.HistoricalPricesDataQualityPane;
import name.abuchen.portfolio.ui.views.panes.HistoricalPricesPane;
import name.abuchen.portfolio.ui.views.panes.InformationPanePage;
import name.abuchen.portfolio.ui.views.panes.SecurityEventsPane;
import name.abuchen.portfolio.ui.views.panes.SecurityPriceChartPane;
import name.abuchen.portfolio.ui.views.panes.TradesPane;
import name.abuchen.portfolio.ui.views.panes.TransactionsPane;
import name.abuchen.portfolio.util.Pair;

public class DashboardView extends AbstractHistoricView
{
    private static final class WidgetDragSourceAdapter extends DragSourceAdapter
    {
        private final LocalSelectionTransfer transfer;
        private final Control dragSource;

        private WidgetDragSourceAdapter(LocalSelectionTransfer transfer, Control control)
        {
            this.transfer = transfer;
            this.dragSource = control;
        }

        @Override
        public void dragSetData(DragSourceEvent event)
        {
            Control widgetComposite = dragSource;
            while (!(widgetComposite.getData() instanceof Dashboard.Widget))
                widgetComposite = widgetComposite.getParent();

            transfer.setSelection(new StructuredSelection(widgetComposite));
        }

        @Override
        public void dragStart(DragSourceEvent event)
        {
            Control control = ((DragSource) event.getSource()).getControl();

            while (!(control.getData() instanceof Dashboard.Widget))
                control = control.getParent();

            Point size = control.getSize();
            GC gc = new GC(control);
            Image image = new Image(control.getDisplay(), size.x, size.y);
            gc.copyArea(image, 0, 0);
            gc.dispose();
            event.image = image;
        }
    }

    private static final class WidgetDropTargetAdapter extends DropTargetAdapter
    {
        private final DashboardView dashboardView;
        private final LocalSelectionTransfer transfer;
        private final Composite dropTarget;

        private WidgetDropTargetAdapter(DashboardView dashboardView, LocalSelectionTransfer transfer,
                        Composite dropTarget)
        {
            this.dashboardView = dashboardView;
            this.transfer = transfer;
            this.dropTarget = dropTarget;
        }

        @Override
        public void drop(final DropTargetEvent event)
        {
            Object droppedElement = ((StructuredSelection) transfer.getSelection()).getFirstElement();

            if (!(droppedElement instanceof Composite droppedComposite))
                return;

            // check if dropped upon itself
            if (droppedComposite.equals(dropTarget))
                return;

            Dashboard.Widget droppedWidget = (Dashboard.Widget) droppedComposite.getData();
            if (droppedWidget == null)
                throw new IllegalArgumentException("dropped widget is null"); //$NON-NLS-1$

            Composite oldParent = droppedComposite.getParent();
            Dashboard.Column oldColumn = (Dashboard.Column) oldParent.getData();
            if (oldColumn == null)
                throw new IllegalArgumentException("old column is null"); //$NON-NLS-1$

            Composite newParent = dropTarget;
            while (!(newParent.getData() instanceof Dashboard.Column))
                newParent = newParent.getParent();
            Dashboard.Column newColumn = (Dashboard.Column) newParent.getData();

            if ((event.detail & DND.DROP_MOVE) != 0)
                doDropMove(droppedComposite, droppedWidget, oldColumn, newColumn, newParent);

            if ((event.detail & DND.DROP_COPY) != 0)
                doDropCopy(droppedWidget.copy(), newColumn, newParent);

            dashboardView.markDirty();

            oldParent.layout();
            newParent.layout();

            CollapsibleSectionWidget.applySectionVisibility(oldParent);
            if (newParent != oldParent)
                CollapsibleSectionWidget.applySectionVisibility(newParent);
        }

        private void doDropCopy(Dashboard.Widget copiedWidget, Dashboard.Column newColumn, Composite newParent)
        {
            Composite elementToMoveAbove = null;
            Object data = dropTarget.getData();
            if (data instanceof Dashboard.Widget dropTargetWidget)
            {
                // dropped on another widget, place above drop target
                elementToMoveAbove = dropTarget;
                newColumn.getWidgets().add(newColumn.getWidgets().indexOf(dropTargetWidget), copiedWidget);
            }
            else if (data instanceof Dashboard.Column)
            {
                // dropped on another column, place above filler
                elementToMoveAbove = (Composite) newParent.getData(FILLER_KEY);
                newColumn.getWidgets().add(copiedWidget);
            }
            else
            {
                throw new IllegalArgumentException("unsupported data " + data); //$NON-NLS-1$
            }

            String type = copiedWidget.getType();
            WidgetFactory factory = WidgetFactory.valueOf(type);
            if (factory == null)
                throw new IllegalArgumentException("no widget factory for type " + type); //$NON-NLS-1$

            Pair<WidgetDelegate<?>, Composite> newDelegateWithComposite = dashboardView
                            .buildDelegateAndMoveAboveElement(newParent, factory, copiedWidget, elementToMoveAbove);

            newDelegateWithComposite.getLeft().update();
            newDelegateWithComposite.getRight().setParent(newParent);
        }

        private void doDropMove(Composite droppedComposite, Dashboard.Widget droppedWidget, Dashboard.Column oldColumn,
                        Dashboard.Column newColumn, Composite newParent)
        {
            droppedComposite.setParent(newParent);

            Object data = dropTarget.getData();
            if (data instanceof Dashboard.Widget dropTargetWidget)
            {
                // dropped on another widget
                droppedComposite.moveAbove(dropTarget);

                oldColumn.getWidgets().remove(droppedWidget);
                newColumn.getWidgets().add(newColumn.getWidgets().indexOf(dropTargetWidget), droppedWidget);
            }
            else if (data instanceof Dashboard.Column)
            {
                // dropped on another column
                Composite filler = (Composite) newParent.getData(FILLER_KEY);
                droppedComposite.moveAbove(filler);

                oldColumn.getWidgets().remove(droppedWidget);
                newColumn.getWidgets().add(droppedWidget);
            }
            else
            {
                throw new IllegalArgumentException("unsuppoerted data type " + data); //$NON-NLS-1$
            }
        }

        @Override
        public void dragEnter(DropTargetEvent event)
        {
            Composite filler = (Composite) dropTarget.getData(FILLER_KEY);
            (filler != null ? filler : dropTarget).setBackground(Colors.DARK_GRAY);
        }

        @Override
        public void dragLeave(DropTargetEvent event)
        {
            Composite filler = (Composite) dropTarget.getData(FILLER_KEY);
            (filler != null ? filler : dropTarget).setBackground(dashboardView.getControl().getBackground());
        }
    }

    /**
     * Tasks to calculate together with the result cache the results belong to.
     */
    private record TaskBatch(Map<WidgetDelegate<Object>, Supplier<Object>> tasks, Map<Widget, Object> cache)
    {
    }

    /**
     * Runnable that calls supplier functions of widgets to calculate the widget
     * data and then updates the widgets in the main thread.
     */
    private final class CalculateWidgetDataRunnable implements Runnable
    {
        @Override
        public void run()
        {
            List<TaskBatch> batches = new ArrayList<>();

            workQueue.drainTo(batches);
            if (batches.isEmpty())
                return;

            // only calculate the latest batch and write the results into its
            // cache (which is replaced when the results are discarded)
            TaskBatch batch = batches.get(batches.size() - 1);

            Map<WidgetDelegate<Object>, Object> data = new HashMap<>();
            for (Map.Entry<WidgetDelegate<Object>, Supplier<Object>> task : batch.tasks().entrySet())
            {
                try
                {
                    data.put(task.getKey(), task.getValue().get());
                }
                catch (Exception e)
                {
                    // continue calculating the dashboard data
                    PortfolioPlugin.log(e);
                }
            }

            if (Thread.currentThread().isInterrupted())
                return;

            sync.asyncExec(() -> applyResults(data, batch.cache()));
        }

        private void applyResults(Map<WidgetDelegate<Object>, Object> data, Map<Widget, Object> cache)
        {
            if (isBuildingWidgets)
            {
                // the controls are not built yet - apply the results once the
                // dashboard is complete (see #selectDashboard)
                Runnable previous = pendingResults;
                pendingResults = () -> {
                    if (previous != null)
                        previous.run();
                    applyResults(data, cache);
                };
                return;
            }

            data.entrySet().stream() //
                            .filter(entry -> entry.getKey().getTitleControl() != null
                                            && !entry.getKey().getTitleControl().isDisposed()) //
                            .forEach(entry -> {
                                try
                                {
                                    entry.getKey().update(entry.getValue());

                                    if (entry.getValue() == null)
                                        cache.put(entry.getKey().getWidget(), DashboardData.EMPTY_RESULT);
                                    else
                                        cache.put(entry.getKey().getWidget(), entry.getValue());
                                }
                                catch (RuntimeException e)
                                {
                                    // log runtime exception when updating a
                                    // widget, but continue wit the next one
                                    PortfolioPlugin.log(e);
                                }
                            });
            updateScrolledCompositeMinSize();
        }
    }

    public static final String INFO_MENU_GROUP_NAME = "info"; //$NON-NLS-1$

    private static final String SELECTED_DASHBOARD_KEY = "selected-dashboard"; //$NON-NLS-1$
    /* package */ static final String DELEGATE_KEY = "$delegate"; //$NON-NLS-1$
    /* package */ static final String FILLER_KEY = "$filler"; //$NON-NLS-1$
    /* package */ static final String VIEW_KEY = "$view"; //$NON-NLS-1$

    @Inject
    private PartPersistedState persistedState;

    @Inject
    private UISynchronize sync;

    private DashboardResources resources;
    private ScrolledComposite scrolledComposite;
    private Composite container;

    private Dashboard dashboard;
    private DashboardData dashboardData;

    private ExecutorService executor;
    private BlockingQueue<TaskBatch> workQueue;

    /**
     * True while the widget controls of a dashboard are built. Results
     * calculated in the background are applied only afterwards because the
     * event loop can run while controls are created (for example when an
     * embedded browser is initialized).
     */
    private boolean isBuildingWidgets;
    private Runnable pendingResults;

    @PostConstruct
    protected void postContruct()
    {
        executor = Executors.newSingleThreadExecutor();
        workQueue = new LinkedBlockingQueue<>();
    }

    @PreDestroy
    protected void preDestroy()
    {
        executor.shutdownNow();
    }

    @Override
    protected String getDefaultTitle()
    {
        return Messages.LabelDashboard;
    }

    @Override
    public void notifyModelUpdated()
    {
        this.dashboardData.clearCache();
        updateWidgets();
    }

    @Override
    public void reportingPeriodUpdated()
    {
        this.dashboardData.setDefaultReportingPeriod(getReportingPeriod());
        this.dashboardData.clearResultCache();
        updateWidgets();
    }

    @Override
    protected void addViewButtons(ToolBarManager toolBar)
    {
        createDashboardToolItems(toolBar);
    }

    @Override
    protected void addButtons(ToolBarManager toolBar)
    {
        super.addButtons(toolBar);

        toolBar.add(new DropDown(Messages.MenuConfigureCurrentDashboard, Images.CONFIG, SWT.NONE, manager -> manager
                        .add(new SimpleAction(Messages.MenuNewDashboardColumn, a -> createNewColumn()))));
    }

    private void createDashboardToolItems(ToolBarManager toolBar)
    {
        int[] index = { 0 };
        getClient().getDashboards().forEach(board -> toolBar.add(createToolItem(index[0]++, board)));

        Action newAction = new SimpleAction(Messages.MenuNewDashboard, a -> createNewDashboard());
        newAction.setImageDescriptor(Images.VIEW_PLUS.descriptor());
        toolBar.add(newAction);
    }

    private ContributionItem createToolItem(int index, Dashboard board)
    {
        DropDown toolItem = new DropDown(board.getName(), board.equals(dashboard) ? Images.VIEW_SELECTED : Images.VIEW,
                        SWT.DROP_DOWN);

        toolItem.setMenuListener(manager -> {
            if (!board.equals(dashboard))
            {
                manager.add(new SimpleAction(Messages.MenuShow, a -> selectDashboard(board)));
                manager.add(new Separator());
            }

            manager.add(new SimpleAction(Messages.ConfigurationDuplicate, a -> duplicateDashboard(board)));
            manager.add(new SimpleAction(Messages.ConfigurationRename, a -> renameDashboard(board)));
            manager.add(new ConfirmAction(Messages.ConfigurationDelete,
                            MessageFormat.format(Messages.ConfigurationDeleteConfirm, board.getName()),
                            a -> deleteDashboard(board)));

            long count = getClient().getDashboards().count();

            if (index > 0 || index < count - 1)
                manager.add(new Separator());

            if (index > 0)
                manager.add(new SimpleAction(Messages.MenuMoveLeft, a -> moveDashboard(board, -1)));

            if (index < count - 1)
                manager.add(new SimpleAction(Messages.MenuMoveRight, a -> moveDashboard(board, 1)));

            if (index > 0)
                manager.add(new SimpleAction(Messages.MenuMoveToBeginning, a -> moveDashboardToBeginning(board)));

            if (index < count - 1)
                manager.add(new SimpleAction(Messages.MenuMoveToEnd, a -> moveDashboardToEnd(board)));
        });

        toolItem.setDefaultAction(new SimpleAction(Messages.MenuShow, a -> selectDashboard(board)));

        return toolItem;
    }

    private void recreateDashboardToolItems()
    {
        ToolBarManager toolBar = getViewToolBarManager();
        if (toolBar.getControl().isDisposed())
            return;

        toolBar.removeAll();

        createDashboardToolItems(toolBar);

        toolBar.update(true);
    }

    @Override
    protected Control createBody(Composite parent)
    {
        resources = new DashboardResources(parent);

        dashboardData = make(DashboardData.class);
        dashboardData.setDefaultReportingPeriods(getPart().getClientInput().getReportingPeriods());
        dashboardData.setDefaultReportingPeriod(getReportingPeriod());

        int indexOfSelectedDashboard = Math.max(0, persistedState.getInt(SELECTED_DASHBOARD_KEY));

        // fall back to the first dashboard if the persisted index is out of
        // range (e.g. the file was closed without saving a newly created
        // dashboard). Only create a default dashboard if there is none at all.
        // The tool items are (re-)created by selectDashboard below.
        dashboard = getClient().getDashboards() //
                        .skip(indexOfSelectedDashboard) //
                        .findFirst() //
                        .or(() -> getClient().getDashboards().findFirst()) //
                        .orElseGet(() -> {
                            Dashboard newDashboard = createDefaultDashboard();
                            getClient().addDashboard(newDashboard);
                            markDirty();
                            return newDashboard;
                        });

        scrolledComposite = new ScrolledComposite(parent, SWT.V_SCROLL);

        container = new Composite(scrolledComposite, SWT.NONE);
        container.setLayout(new DashboardLayout());
        container.setData(UIConstants.CSS.CLASS_NAME, "dashboard"); //$NON-NLS-1$
        container.setData(VIEW_KEY, this);

        selectDashboard(dashboard);

        scrolledComposite.setContent(container);
        scrolledComposite.setExpandVertical(true);
        scrolledComposite.setExpandHorizontal(true);

        // the information pane sash resizes only the scrolled composite (#3256)
        ControlListener listener = ControlListener.controlResizedAdapter(e -> updateScrolledCompositeMinSize());
        scrolledComposite.addControlListener(listener);
        scrolledComposite.addDisposeListener(e -> scrolledComposite.removeControlListener(listener));

        container.addDisposeListener(e -> persistedState.setValue(SELECTED_DASHBOARD_KEY,
                        getClient().getDashboards().toList().indexOf(dashboard)));

        return scrolledComposite;
    }

    public void updateScrolledCompositeMinSize()
    {
        // because this method can be called *after* calculating data in the
        // background, all widgets can already be disposed

        if (scrolledComposite.isDisposed())
            return;

        Composite parent = scrolledComposite.getParent();
        if (parent.isDisposed())
            return;

        if (container.isDisposed())
            return;

        // bounds, not client area, which already excludes a visible bar
        Rectangle area = scrolledComposite.getBounds();
        int insets = scrolledComposite.getBorderWidth() * 2;

        int width = area.width - insets;
        int height = area.height - insets;
        if (width <= 0 || height <= 0)
            return;

        Point size = container.computeSize(width, SWT.DEFAULT);

        // On windows only, we do not have an overlay scrollbar and hence have
        // to reduce the visible area to make room for the vertical scrollbar.
        // SWT reports the bar width even while the bar is hidden

        var verticalBar = scrolledComposite.getVerticalBar();
        int barWidth = verticalBar != null ? verticalBar.getSize().x : 0;

        if (Platform.OS_WIN32.equals(Platform.getOS()) && barWidth > 0 && size.y > height)
        {
            size = container.computeSize(Math.max(1, width - barWidth), SWT.DEFAULT);
        }

        scrolledComposite.setMinSize(size);
    }

    private void buildColumns(Map<Widget, WidgetDelegate<Object>> delegates)
    {
        for (Dashboard.Column column : dashboard.getColumns())
            buildColumn(container, column, delegates);

        this.dashboardData.getStylingEngine().style(container);
    }

    /**
     * Creates the delegates of all known widget types without creating any
     * controls.
     */
    private Map<Widget, WidgetDelegate<Object>> createDelegates(List<Dashboard.Column> columns)
    {
        Map<Widget, WidgetDelegate<Object>> delegates = new HashMap<>();

        for (Dashboard.Column column : columns)
        {
            for (Dashboard.Widget widget : column.getWidgets())
            {
                try
                {
                    WidgetFactory factory = WidgetFactory.valueOf(widget.getType());
                    if (factory == null)
                        continue;

                    @SuppressWarnings("unchecked")
                    WidgetDelegate<Object> delegate = (WidgetDelegate<Object>) createDelegate(factory, widget);
                    delegates.put(widget, delegate);
                }
                catch (IllegalArgumentException e)
                {
                    // do nothing -> just skip the unknown widget type
                }
            }
        }

        return delegates;
    }

    private Composite buildColumn(Composite composite, Dashboard.Column column)
    {
        return buildColumn(composite, column, createDelegates(List.of(column)));
    }

    private Composite buildColumn(Composite composite, Dashboard.Column column,
                    Map<Widget, WidgetDelegate<Object>> delegates)
    {
        Composite columnControl = new Composite(composite, SWT.NONE);
        columnControl.setData(column);

        GridLayoutFactory.fillDefaults().numColumns(1).spacing(0, 0).applyTo(columnControl);

        addDropListener(columnControl);

        // Each column has an empty composite at the bottom to serve as target
        // for the column context menu. A separate composite is needed because
        // *all* context menus attached to nested composites are always shown.
        Composite filler = new Composite(columnControl, SWT.NONE);
        GridDataFactory.fillDefaults().hint(SWT.DEFAULT, 10).grab(true, true).applyTo(filler);
        columnControl.setData(FILLER_KEY, filler);

        new ContextMenu(filler, manager -> columnMenuAboutToShow(manager, column, columnControl)).hook();

        for (Dashboard.Widget widget : column.getWidgets())
        {
            WidgetDelegate<Object> delegate = delegates.get(widget);
            if (delegate == null)
                continue;

            try
            {
                buildControlAndMoveAboveElement(columnControl, delegate, filler);
            }
            catch (IllegalArgumentException e)
            {
                // do nothing -> just skip the widget
            }
        }

        CollapsibleSectionWidget.applySectionVisibility(columnControl);

        return columnControl;
    }

    private void columnMenuAboutToShow(IMenuManager manager, Dashboard.Column column, Composite columnControl)
    {
        MenuManager subMenu = new MenuManager(Messages.MenuNewWidget);
        manager.add(subMenu);

        Map<String, MenuManager> group2menu = new HashMap<>();
        group2menu.put(null, subMenu);

        for (WidgetFactory type : WidgetFactory.values())
        {
            MenuManager mm = group2menu.computeIfAbsent(type.getGroup(), group -> {
                MenuManager groupMenu = new MenuManager(group);
                subMenu.add(groupMenu);
                return groupMenu;
            });
            mm.add(new SimpleAction(type.getLabel(), type.getImage() != null ? type.getImage().descriptor() : null,
                            a -> addNewWidget(columnControl, type)));
        }

        manager.add(new Separator());
        manager.add(new SimpleAction(Messages.MenuAddNewDashboardColumnLeft,
                        a -> createNewColumn(column, columnControl, SWT.LEFT)));
        manager.add(new SimpleAction(Messages.MenuAddNewDashboardColumnRight,
                        a -> createNewColumn(column, columnControl, SWT.RIGHT)));
        manager.add(new SimpleAction(Messages.MenuDuplicateDashboardColumn,
                        a -> duplicateColumn(column, columnControl)));

        int columnIndex = dashboard.getColumns().indexOf(column);

        SimpleAction moveLeft = new SimpleAction(Messages.MenuMoveDashboardColumnLeft,
                        a -> moveColumn(column, columnControl, SWT.LEFT));
        moveLeft.setEnabled(columnIndex > 0);
        manager.add(moveLeft);

        SimpleAction moveRight = new SimpleAction(Messages.MenuMoveDashboardColumnRight,
                        a -> moveColumn(column, columnControl, SWT.RIGHT));
        moveRight.setEnabled(columnIndex < dashboard.getColumns().size() - 1);
        manager.add(moveRight);

        MenuManager columnWidth = new MenuManager(Messages.MenuDashboardColumnWidth);
        manager.add(columnWidth);
        columnWidth.add(new SimpleAction(Messages.MenuDashboardColumnWidthIncrease, a -> {
            column.increaseWeight();
            container.layout(true);
        }));
        columnWidth.add(new SimpleAction(Messages.MenuDashboardColumnWidthDecrease, a -> {
            column.decreaseWeight();
            container.layout(true);
        }));

        MenuManager applyToAll = new MenuManager(Messages.MenuApplyToAllWidgets);
        manager.add(applyToAll);
        new ReportingPeriodApplyToAll(this.dashboardData).menuAboutToShow(applyToAll, columnControl);
        new DataSeriesApplyToAll(this.dashboardData).menuAboutToShow(applyToAll, columnControl);

        manager.add(new Separator());
        manager.add(new SimpleAction(Messages.MenuDeleteDashboardColumn, a -> deleteColumn(columnControl)));
    }

    private Pair<WidgetDelegate<?>, Composite> buildDelegateAndMoveAboveFiller(Composite columnControl,
                    WidgetFactory widgetType, Dashboard.Widget widget)
    {
        Composite filler = (Composite) columnControl.getData(FILLER_KEY);
        return buildDelegateAndMoveAboveElement(columnControl, widgetType, widget, filler);
    }

    private Pair<WidgetDelegate<?>, Composite> buildDelegateAndMoveAboveElement(Composite columnControl,
                    WidgetFactory widgetType, Dashboard.Widget widget, Composite elementToMoveAbove)
    {
        WidgetDelegate<?> delegate = createDelegate(widgetType, widget);
        Composite element = buildControlAndMoveAboveElement(columnControl, delegate, elementToMoveAbove);
        return new Pair<>(delegate, element);
    }

    private WidgetDelegate<?> createDelegate(WidgetFactory widgetType, Dashboard.Widget widget)
    {
        WidgetDelegate<?> delegate = widgetType.constructDelegate(widget, dashboardData);
        inject(delegate);
        return delegate;
    }

    private Composite buildControlAndMoveAboveElement(Composite columnControl, WidgetDelegate<?> delegate,
                    Composite elementToMoveAbove)
    {
        Composite element = delegate.createControl(columnControl, resources);
        element.setData(delegate.getWidget());
        element.setData(DELEGATE_KEY, delegate);

        if (elementToMoveAbove != null)
            element.moveAbove(elementToMoveAbove);

        new ContextMenu(delegate.getTitleControl(), manager -> widgetMenuAboutToShow(manager, delegate)).hook();
        InfoToolTip.attach(delegate.getTitleControl(), () -> buildToolTip(delegate));

        addDragListener(element);
        addDropListener(element);

        for (Control child : element.getChildren())
        {
            // skip interactive controls: a DragSource on a Button can
            // swallow SWT.Selection events on some platforms
            if (child instanceof Button)
                continue;
            addDragListener(child);
        }

        GridDataFactory.fillDefaults().grab(true, false).applyTo(element);
        return element;
    }

    private String buildToolTip(WidgetDelegate<?> delegate)
    {
        StringJoiner text = new StringJoiner("\n"); //$NON-NLS-1$
        delegate.getWidgetConfigs().forEach(c -> text.add(c.getLabel()));
        return text.toString();
    }

    private void widgetMenuAboutToShow(IMenuManager manager, WidgetDelegate<?> delegate)
    {
        manager.add(new Separator(INFO_MENU_GROUP_NAME));
        manager.add(new Separator("edit")); //$NON-NLS-1$

        delegate.getWidgetConfigs().forEach(c -> c.menuAboutToShow(manager));

        manager.add(new Separator());
        manager.add(new SimpleAction(Messages.MenuDeleteWidget, a -> {
            Composite composite = findCompositeFor(delegate);
            if (composite == null)
                throw new IllegalArgumentException("composite is null"); //$NON-NLS-1$

            Composite parent = composite.getParent();
            Dashboard.Column column = (Dashboard.Column) parent.getData();

            if (!column.getWidgets().remove(delegate.getWidget()))
                throw new IllegalArgumentException("column doesn't contain widget"); //$NON-NLS-1$

            composite.dispose();
            parent.layout();
            updateScrolledCompositeMinSize();
            getClient().touch();
        }));
    }

    private Composite findCompositeFor(WidgetDelegate<?> delegate)
    {
        for (Control column : container.getChildren())
        {
            if (!(column instanceof Composite))
                continue;

            for (Control child : ((Composite) column).getChildren())
            {
                if (!(child instanceof Composite))
                    continue;

                if (delegate.equals(child.getData(DELEGATE_KEY)))
                    return (Composite) child;
            }
        }

        return null;
    }

    private void addDragListener(Control control)
    {
        LocalSelectionTransfer transfer = LocalSelectionTransfer.getTransfer();

        DragSourceAdapter dragAdapter = new WidgetDragSourceAdapter(transfer, control);

        DragSource dragSource = new DragSource(control, DND.DROP_MOVE | DND.DROP_COPY);
        dragSource.setTransfer(transfer);
        dragSource.addDragListener(dragAdapter);
    }

    private void addDropListener(Composite parent)
    {
        LocalSelectionTransfer transfer = LocalSelectionTransfer.getTransfer();

        DropTargetAdapter dragAdapter = new WidgetDropTargetAdapter(this, transfer, parent);

        DropTarget dropTarget = new DropTarget(parent, DND.DROP_MOVE | DND.DROP_COPY);
        dropTarget.setTransfer(transfer);
        dropTarget.addDropListener(dragAdapter);
    }

    private void updateWidgets()
    {
        // use currentCache for updating the existing results of the tasks and
        // calculating new ones
        Map<Widget, Object> currentCache = this.dashboardData.getResultCache();

        Map<WidgetDelegate<Object>, Supplier<Object>> tasks = new HashMap<>();
        for (Control column : container.getChildren())
        {
            for (Control child : ((Composite) column).getChildren())
            {
                @SuppressWarnings("unchecked")
                WidgetDelegate<Object> delegate = (WidgetDelegate<Object>) child.getData(DELEGATE_KEY);
                if (delegate != null)
                {
                    Object data = currentCache.get(delegate.getWidget());

                    if (DashboardData.EMPTY_RESULT.equals(data))
                        delegate.update(null);
                    else if (data != null)
                        delegate.update(data);
                    else
                        tasks.put(delegate, delegate.getUpdateTask());
                }
            }
        }

        updateScrolledCompositeMinSize();

        calculateInBackground(tasks, currentCache);
    }

    private void calculateInBackground(Map<WidgetDelegate<Object>, Supplier<Object>> tasks, Map<Widget, Object> cache)
    {
        if (tasks.isEmpty())
            return;

        // using an ExecutorService with a BlockingQueue because
        // a) using the Job API will randomly execute the jobs and hence not
        // always show the latest data
        // b) Jobs will compete with the background jobs to updates quotes
        // and hence it can take a long time to actually see first data in
        // the UI
        // c) one job can drain the queue and skip calculations that would
        // immediately be out dated.

        workQueue.add(new TaskBatch(tasks, cache));
        executor.submit(new CalculateWidgetDataRunnable());
    }

    private void selectDashboard(Dashboard board)
    {
        this.dashboardData.setDashboard(board);
        this.dashboard = board;
        updateTitle(board.getName());

        recreateDashboardToolItems();

        for (Control column : container.getChildren())
            column.dispose();

        // Create the delegates first and start calculating the missing results
        // right away. The calculation does not need the controls, hence it runs
        // in the background while the controls are built.
        Map<Widget, WidgetDelegate<Object>> delegates = createDelegates(board.getColumns());

        Map<Widget, Object> currentCache = this.dashboardData.getResultCache();
        Map<WidgetDelegate<Object>, Object> cachedResults = new HashMap<>();
        Map<WidgetDelegate<Object>, Supplier<Object>> tasks = new HashMap<>();
        for (WidgetDelegate<Object> delegate : delegates.values())
        {
            Object data = currentCache.get(delegate.getWidget());
            if (data != null)
                cachedResults.put(delegate, data);
            else
                tasks.put(delegate, delegate.getUpdateTask());
        }

        calculateInBackground(tasks, currentCache);

        isBuildingWidgets = true;
        try
        {
            buildColumns(delegates);
        }
        finally
        {
            isBuildingWidgets = false;
        }

        container.layout(true);

        // clearing the results replaces the result cache map
        if (this.dashboardData.getResultCache() != currentCache)
        {
            // The results were discarded while the controls were built (e.g.
            // the model or the reporting period changed while a browser
            // control processed events). The cached and pending results may be
            // outdated and widgets built afterwards were not recalculated.
            pendingResults = null;
            updateWidgets();
            return;
        }

        cachedResults.forEach(
                        (delegate, data) -> delegate.update(DashboardData.EMPTY_RESULT.equals(data) ? null : data));

        updateScrolledCompositeMinSize();

        if (pendingResults != null)
        {
            Runnable results = pendingResults;
            pendingResults = null;
            results.run();
        }
    }

    private void createNewDashboard()
    {
        NewDashboardDialog dialog = new NewDashboardDialog(Display.getCurrent().getActiveShell());
        if (dialog.open() != Window.OK)
            return;

        Dashboard newDashboard = dialog.createDashboard();

        getClient().addDashboard(newDashboard);
        getClient().touch();

        selectDashboard(newDashboard);
    }

    private void duplicateDashboard(Dashboard template)
    {
        Dashboard newDashboard = template.copy();

        InputDialog dialog = new InputDialog(Display.getCurrent().getActiveShell(), Messages.ConfigurationNew,
                        Messages.ColumnName, newDashboard.getName(), null);

        if (dialog.open() != Window.OK)
            return;

        newDashboard.setName(dialog.getValue());

        getClient().addDashboard(newDashboard);
        getClient().touch();

        selectDashboard(newDashboard);
    }

    private void renameDashboard(Dashboard board)
    {
        InputDialog dialog = new InputDialog(Display.getCurrent().getActiveShell(), Messages.MenuRenameDashboard,
                        Messages.ColumnName, board.getName(), null);

        if (dialog.open() != Window.OK)
            return;

        board.setName(dialog.getValue());
        getClient().touch();
        updateTitle(board.getName());

        recreateDashboardToolItems();
    }

    private void deleteDashboard(Dashboard board)
    {
        getClient().removeDashboard(board);
        getClient().touch();

        recreateDashboardToolItems();

        selectDashboard(getClient().getDashboards().findFirst().orElseGet(() -> {
            Dashboard newDashboard = createDefaultDashboard();
            getClient().addDashboard(newDashboard);
            getClient().touch();
            return newDashboard;
        }));
    }

    private void moveDashboardToBeginning(Dashboard board)
    {
        getClient().removeDashboard(board);
        getClient().addDashboard(0, board);
        getClient().touch();

        recreateDashboardToolItems();
    }

    private void moveDashboardToEnd(Dashboard board)
    {
        getClient().removeDashboard(board);
        getClient().addDashboard(board);
        getClient().touch();

        recreateDashboardToolItems();
    }

    private void moveDashboard(Dashboard board, int direction)
    {
        List<Dashboard> boards = getClient().getDashboards().toList();
        int index = boards.indexOf(board);
        int newIndex = index + direction;

        if (newIndex < 0 || newIndex >= boards.size())
            return;

        getClient().removeDashboard(board);
        getClient().addDashboard(newIndex, board);
        getClient().touch();

        recreateDashboardToolItems();
    }

    private void addNewWidget(Composite columnControl, WidgetFactory widgetType)
    {
        Dashboard.Column column = (Dashboard.Column) columnControl.getData();

        Dashboard.Widget widget = widgetType.constructWidget();
        column.getWidgets().add(widget);

        WidgetDelegate<?> delegate = buildDelegateAndMoveAboveFiller(columnControl, widgetType, widget).getLeft();

        getClient().touch();
        delegate.update();
        CollapsibleSectionWidget.applySectionVisibility(columnControl);
        columnControl.layout(true);
        updateScrolledCompositeMinSize();
    }

    private void createNewColumn()
    {
        Dashboard.Column column = new Dashboard.Column();
        dashboard.getColumns().add(column);
        getClient().touch();

        buildColumn(container, column);

        container.layout(true);
        updateScrolledCompositeMinSize();
    }

    private void createNewColumn(Dashboard.Column referenceColumn, Composite referenceColumnControl, int position)
    {
        int index = dashboard.getColumns().indexOf(referenceColumn);

        if (position == SWT.RIGHT)
            index++;

        Dashboard.Column newColumn = new Dashboard.Column();
        dashboard.getColumns().add(index, newColumn);
        getClient().touch();

        Composite c = buildColumn(container, newColumn);
        if (position == SWT.RIGHT)
            c.moveBelow(referenceColumnControl);
        else
            c.moveAbove(referenceColumnControl);

        container.layout(true);
        updateScrolledCompositeMinSize();
    }

    private void duplicateColumn(Dashboard.Column column, Composite columnControl)
    {
        int index = dashboard.getColumns().indexOf(column) + 1;

        Dashboard.Column newColumn = new Dashboard.Column();
        dashboard.getColumns().add(index, newColumn);

        newColumn.setWidgets(column.getWidgets().stream().map(Widget::copy).collect(toMutableList()));

        getClient().touch();

        buildColumn(container, newColumn).moveBelow(columnControl);

        container.layout(true);
        updateScrolledCompositeMinSize();

        updateWidgets();
    }

    private void moveColumn(Dashboard.Column column, Composite columnControl, int direction)
    {
        List<Dashboard.Column> columns = dashboard.getColumns();
        int index = columns.indexOf(column);
        int newIndex = direction == SWT.LEFT ? index - 1 : index + 1;

        if (newIndex < 0 || newIndex >= columns.size())
            return;

        // the column controls are kept in the same order as the model, hence
        // the neighbor to swap with can be looked up by its (old) index
        Control neighbor = container.getChildren()[newIndex];

        columns.remove(index);
        columns.add(newIndex, column);
        markDirty();

        if (direction == SWT.LEFT)
            columnControl.moveAbove(neighbor);
        else
            columnControl.moveBelow(neighbor);

        container.layout(true);
        updateScrolledCompositeMinSize();
    }

    private void deleteColumn(Composite columnControl)
    {
        Dashboard.Column column = (Dashboard.Column) columnControl.getData();

        dashboard.getColumns().remove(column);
        markDirty();

        columnControl.dispose();

        container.layout(true);
        updateScrolledCompositeMinSize();
    }

    private Dashboard createDefaultDashboard()
    {
        Dashboard newDashboard = new Dashboard(UUID.randomUUID().toString());
        newDashboard.setName(Messages.LabelDashboard);

        NewDashboardDialog.buildIndicatorDashboard(newDashboard);

        return newDashboard;
    }

    @Override
    protected void addPanePages(List<InformationPanePage> pages)
    {
        super.addPanePages(pages);
        pages.add(make(SecurityPriceChartPane.class));
        pages.add(make(HistoricalPricesPane.class));
        pages.add(make(TransactionsPane.class));
        pages.add(make(TradesPane.class));
        pages.add(make(SecurityEventsPane.class));
        pages.add(make(HistoricalPricesDataQualityPane.class));
    }
}
