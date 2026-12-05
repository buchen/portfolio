package name.abuchen.portfolio.ui.addons;

import java.util.Collections;
import java.util.List;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Inject;

import org.eclipse.core.runtime.preferences.IEclipsePreferences.IPreferenceChangeListener;
import org.eclipse.core.runtime.preferences.IEclipsePreferences.PreferenceChangeEvent;
import org.eclipse.core.runtime.preferences.InstanceScope;
import org.eclipse.e4.core.services.events.IEventBroker;
import org.eclipse.e4.ui.model.application.MApplication;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.e4.ui.model.application.ui.basic.MPartStack;
import org.eclipse.e4.ui.model.application.ui.menu.MDirectToolItem;
import org.eclipse.e4.ui.model.application.ui.menu.MToolBar;
import org.eclipse.e4.ui.workbench.IWorkbench;
import org.eclipse.e4.ui.workbench.UIEvents;
import org.eclipse.e4.ui.workbench.modeling.EModelService;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.ToolItem;
import org.osgi.service.event.EventHandler;

import name.abuchen.portfolio.ui.Messages;
import name.abuchen.portfolio.ui.PortfolioPlugin;
import name.abuchen.portfolio.ui.UIConstants;
import name.abuchen.portfolio.ui.handlers.OpenBackupPreferencesHandler;
import name.abuchen.portfolio.ui.util.Colors;

/**
 * Shows a button in the top right corner of the tab folder of every file as
 * long as no backup is created before saving. An interrupted save can
 * otherwise damage the file without a copy to restore it. The button opens the
 * backup preferences. It is placed to the left of the button of the
 * {@link name.abuchen.portfolio.ui.update.UpdateIndicatorAddon}.
 */
public class BackupIndicatorAddon
{
    private static final String TAG_BACKUP_DISABLED = "BACKUP_DISABLED"; //$NON-NLS-1$

    private static final String ITEM_ID = "name.abuchen.portfolio.ui.toolitem.backupDisabled"; //$NON-NLS-1$

    @Inject
    private EModelService modelService;

    @Inject
    private MApplication application;

    @Inject
    private IEventBroker eventBroker;

    private EventHandler widgetHandler;

    private final IPreferenceChangeListener preferenceListener = this::onPreferenceChange;

    @PostConstruct
    public void setupPartToolbars()
    {
        // dynamically add the tool bar item whenever a portfolio part is
        // created. The tab folder shows the tool bar of the active part only,
        // therefore every part needs its own item. The item must not be
        // persisted with the model because it depends on the preferences.

        widgetHandler = event -> {
            var element = event.getProperty(UIEvents.EventTags.ELEMENT);

            if (element instanceof MDirectToolItem mItem && mItem.getTags().contains(TAG_BACKUP_DISABLED))
            {
                // color the button as soon as its widget has been created
                styleToolItem(mItem);
                return;
            }

            if (!(element instanceof MPart mPart))
                return;

            if (!UIConstants.Part.PORTFOLIO.equals(mPart.getElementId()) || !mPart.isToBeRendered())
                return;

            createToolbarItem(mPart);
        };

        eventBroker.subscribe(UIEvents.UIElement.TOPIC_WIDGET, widgetHandler);

        InstanceScope.INSTANCE.getNode(PortfolioPlugin.PLUGIN_ID).addPreferenceChangeListener(preferenceListener);
    }

    @PreDestroy
    public void dispose()
    {
        InstanceScope.INSTANCE.getNode(PortfolioPlugin.PLUGIN_ID).removePreferenceChangeListener(preferenceListener);

        if (widgetHandler != null)
            eventBroker.unsubscribe(widgetHandler);
    }

    private void onPreferenceChange(PreferenceChangeEvent event)
    {
        if (!UIConstants.Preferences.CREATE_BACKUP_BEFORE_SAVING.equals(event.getKey()))
            return;

        var display = Display.getDefault();
        if (display.isDisposed())
            return;

        display.asyncExec(this::updateIndicators);
    }

    private void updateIndicators()
    {
        var isVisible = isBackupDisabled();

        // switch off redraw while the tool bar negotiates its width, otherwise
        // the intermediate state (item in a second row) is painted

        var folders = getTabFolders();
        folders.forEach(folder -> folder.setRedraw(false));

        try
        {
            modelService.findElements(application, MDirectToolItem.class, EModelService.IN_PART,
                            item -> item.getTags().contains(TAG_BACKUP_DISABLED)).forEach(item -> {
                                item.setVisible(isVisible);
                                styleToolItem(item);
                            });

            if (isVisible)
                folders.forEach(this::adjustTabHeight);
        }
        finally
        {
            folders.forEach(folder -> folder.setRedraw(true));
        }
    }

    private void createToolbarItem(MPart mPart)
    {
        var mBar = mPart.getToolbar();

        if (mBar == null)
        {
            mBar = modelService.createModelElement(MToolBar.class);
            mBar.getPersistedState().put(IWorkbench.PERSIST_STATE, Boolean.FALSE.toString());
            mPart.setToolbar(mBar);
        }
        else
        {
            // the widget event can be sent more than once for the same part
            var existing = mBar.getChildren().stream().filter(item -> ITEM_ID.equals(item.getElementId()))
                            .findFirst();

            if (existing.isPresent())
            {
                existing.get().setVisible(isBackupDisabled());
                return;
            }
        }

        var mItem = modelService.createModelElement(MDirectToolItem.class);
        mItem.setElementId(ITEM_ID);
        mItem.setLabel(Messages.LabelBackupDisabledShort);
        mItem.setTooltip(Messages.TooltipBackupDisabled);
        mItem.setContributorURI("platform:/plugin/" + PortfolioPlugin.PLUGIN_ID); //$NON-NLS-1$
        mItem.setContributionURI("bundleclass://" + PortfolioPlugin.PLUGIN_ID + "/" //$NON-NLS-1$ //$NON-NLS-2$
                        + OpenBackupPreferencesHandler.class.getName());
        mItem.getTags().add(TAG_BACKUP_DISABLED);
        mItem.setToBeRendered(true);

        var isVisible = isBackupDisabled();
        mItem.setVisible(isVisible);

        // insert as first item: the button of an available update stays in the
        // top right corner
        mBar.getChildren().add(0, mItem);

        if (isVisible)
            Display.getDefault().asyncExec(() -> getTabFolders().forEach(this::adjustTabHeight));
    }

    private void styleToolItem(MDirectToolItem mItem)
    {
        if (!(mItem.getWidget() instanceof ToolItem toolItem) || toolItem.isDisposed())
            return;

        var background = Colors.theme().warningBackground();
        toolItem.setBackground(background);
        toolItem.setForeground(Colors.getTextColor(background));

        // the button has no icon: make sure the label is shown should the
        // renderer ever decide otherwise
        if (toolItem.getText().isEmpty())
            toolItem.setText(Messages.LabelBackupDisabledShort);
    }

    private static boolean isBackupDisabled()
    {
        // the preference store also considers the default value
        return !PortfolioPlugin.getDefault().getPreferenceStore()
                        .getBoolean(UIConstants.Preferences.CREATE_BACKUP_BEFORE_SAVING);
    }

    private List<CTabFolder> getTabFolders()
    {
        if (application.getContext() == null)
            return Collections.emptyList();

        return modelService.findElements(application, UIConstants.PartStack.MAIN, MPartStack.class).stream()
                        .map(MPartStack::getWidget) //
                        .filter(CTabFolder.class::isInstance) //
                        .map(CTabFolder.class::cast) //
                        .filter(folder -> !folder.isDisposed()) //
                        .toList();
    }

    private void adjustTabHeight(CTabFolder folder)
    {
        // the tab folder derives its tab height from the tab labels alone, the
        // tool bar in the top right corner is clipped if it needs more space.
        // Grow - but never shrink - the tab height to what the tool bar needs.

        if (folder.isDisposed())
            return;

        var topRight = folder.getTopRight();
        if (topRight == null || topRight.isDisposed())
            return;

        int required = topRight.computeSize(SWT.DEFAULT, SWT.DEFAULT).y;

        if (required > folder.getTabHeight())
        {
            folder.setTabHeight(required);
            folder.layout(true, true);
        }
    }
}
