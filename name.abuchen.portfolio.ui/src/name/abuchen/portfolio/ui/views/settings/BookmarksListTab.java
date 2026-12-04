package name.abuchen.portfolio.ui.views.settings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.inject.Inject;

import org.eclipse.jface.action.Action;
import org.eclipse.jface.action.IMenuManager;
import org.eclipse.jface.action.MenuManager;
import org.eclipse.jface.action.Separator;
import org.eclipse.jface.action.ToolBarManager;
import org.eclipse.jface.layout.TableColumnLayout;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.resource.FontDescriptor;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.jface.resource.LocalResourceManager;
import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.jface.viewers.ColumnLabelProvider;
import org.eclipse.jface.viewers.ColumnViewerToolTipSupport;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.jface.viewers.TableViewer;
import org.eclipse.jface.window.ToolTip;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.widgets.Composite;

import name.abuchen.portfolio.model.Bookmark;
import name.abuchen.portfolio.model.BookmarkTemplate;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.ClientSettings;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.ui.Images;
import name.abuchen.portfolio.ui.Messages;
import name.abuchen.portfolio.ui.editor.AbstractFinanceView;
import name.abuchen.portfolio.ui.util.ContextMenu;
import name.abuchen.portfolio.ui.util.DesktopAPI;
import name.abuchen.portfolio.ui.util.DropDown;
import name.abuchen.portfolio.ui.util.LabelOnly;
import name.abuchen.portfolio.ui.util.SimpleAction;
import name.abuchen.portfolio.ui.util.action.MenuContribution;
import name.abuchen.portfolio.ui.util.viewers.Column;
import name.abuchen.portfolio.ui.util.viewers.ColumnEditingSupport;
import name.abuchen.portfolio.ui.util.viewers.ColumnEditingSupport.ModificationListener;
import name.abuchen.portfolio.ui.util.viewers.CopyPasteSupport;
import name.abuchen.portfolio.ui.util.viewers.SafeTableColumnLayout;
import name.abuchen.portfolio.ui.util.viewers.ShowHideColumnHelper;
import name.abuchen.portfolio.ui.util.viewers.StringEditingSupport;
import name.abuchen.portfolio.ui.views.AbstractTabbedView;
import name.abuchen.portfolio.util.TextUtil;

public class BookmarksListTab implements AbstractTabbedView.Tab, ModificationListener
{
    private static final String DEFAULT_URL = "http://example.net/{tickerSymbol}?isin={isin}&wkn={wkn}&name={name}"; //$NON-NLS-1$

    private TableViewer bookmarks;
    private Font italicFont;

    @Inject
    private Client client;

    @Inject
    private IPreferenceStore preferences;

    @Inject
    private AbstractFinanceView view;

    @Override
    public String getTitle()
    {
        return Messages.BookmarksListView_title;
    }

    @Override
    public void addButtons(ToolBarManager manager)
    {
        manager.add(new DropDown(Messages.BookmarksListView_NewBookmark, Images.PLUS, SWT.NONE, menuListener -> {

            menuListener.add(new SimpleAction(Messages.BookmarksListView_NewBookmark, a -> {
                Bookmark wl = new Bookmark(Messages.BookmarksListView_NewBookmark, DEFAULT_URL);

                client.getSettings().getBookmarks().add(wl);
                client.touch();

                bookmarks.setInput(client.getSettings().getBookmarks());
                bookmarks.editElement(wl, 0);
            }));

            menuListener.add(new Separator());
            menuListener.add(new LabelOnly(Messages.LabelTaxonomyTemplates));

            var linkedTemplateIds = getLinkedTemplateIds();

            List<BookmarkTemplate> templates = new ArrayList<>(ClientSettings.getBookmarkTemplates());
            Collections.sort(templates, (r, l) -> TextUtil.compare(r.getLabel(), l.getLabel()));

            // templates already in the list are disabled to avoid duplicates
            templates.forEach(t -> menuListener.add(linkedTemplateIds.contains(t.getId())
                            ? new MenuContribution(t.getLabel())
                            : new MenuContribution(t.getLabel(), () -> addTemplates(List.of(t)))));

            var missing = ClientSettings.getBookmarkTemplates().stream()
                            .filter(t -> !linkedTemplateIds.contains(t.getId())).toList();

            menuListener.add(new Separator());
            menuListener.add(missing.isEmpty() ? new MenuContribution(Messages.BookmarksListView_AddMissingTemplates)
                            : new MenuContribution(Messages.BookmarksListView_AddMissingTemplates,
                                            () -> addTemplates(missing)));
        }));
    }

    private Set<String> getLinkedTemplateIds()
    {
        return client.getSettings().getBookmarks().stream() //
                        .filter(Bookmark::isLinkedToTemplate) //
                        .map(Bookmark::getTemplateId) //
                        .collect(Collectors.toSet());
    }

    private void addTemplates(List<BookmarkTemplate> templates)
    {
        var added = templates.stream().map(BookmarkTemplate::toBookmark).toList();

        client.getSettings().getBookmarks().addAll(added);
        client.touch();

        bookmarks.setInput(client.getSettings().getBookmarks());
        // do not open the editor: editing would detach the bookmark from the
        // template
        bookmarks.setSelection(new StructuredSelection(added), true);
    }

    @Override
    public Composite createTab(Composite parent)
    {
        Composite container = new Composite(parent, SWT.NONE);
        TableColumnLayout layout = new SafeTableColumnLayout();
        container.setLayout(layout);

        bookmarks = new TableViewer(container, SWT.FULL_SELECTION | SWT.MULTI);
        ColumnViewerToolTipSupport.enableFor(bookmarks, ToolTip.NO_RECREATE);

        var resources = new LocalResourceManager(JFaceResources.getResources(), bookmarks.getTable());
        italicFont = resources.create(FontDescriptor.createFrom(bookmarks.getTable().getFont()).setStyle(SWT.ITALIC));

        ColumnEditingSupport.prepare(view.getEditorActivationState(), bookmarks);
        CopyPasteSupport.enableFor(bookmarks);

        ShowHideColumnHelper support = new ShowHideColumnHelper(BookmarksListTab.class.getSimpleName() + "@bottom", //$NON-NLS-1$
                        preferences, bookmarks, layout);

        // Create Column for Bookmark
        Column column = new Column(Messages.BookmarksListView_bookmark, SWT.None, 150);
        column.setLabelProvider(new ColumnLabelProvider()
        {
            @Override
            public String getText(Object element)
            {
                return ((Bookmark) element).getLabel();
            }

            @Override
            public Image getImage(Object element)
            {
                return Images.BOOKMARK.image();
            }

            @Override
            public Font getFont(Object element)
            {
                return ((Bookmark) element).isLinkedToTemplate() ? italicFont : null;
            }

            @Override
            public String getToolTipText(Object element)
            {
                return ((Bookmark) element).isLinkedToTemplate() ? Messages.BookmarksListView_TooltipLinkedToTemplate
                                : null;
            }
        });

        new StringEditingSupport(Bookmark.class, "label").addListener(this).attachTo(column); //$NON-NLS-1$
        support.addColumn(column);

        // Create Column for URL
        column = new Column(Messages.BookmarksListView_url, SWT.None, 500);
        column.setLabelProvider(new ColumnLabelProvider()
        {
            @Override
            public String getText(Object element)
            {
                return ((Bookmark) element).getPattern();
            }

            @Override
            public Font getFont(Object element)
            {
                return ((Bookmark) element).isLinkedToTemplate() ? italicFont : null;
            }

            @Override
            public String getToolTipText(Object element)
            {
                return ((Bookmark) element).isLinkedToTemplate() ? Messages.BookmarksListView_TooltipLinkedToTemplate
                                : null;
            }
        });

        new StringEditingSupport(Bookmark.class, "pattern").addListener(this).attachTo(column); //$NON-NLS-1$
        support.addColumn(column);

        support.createColumns();

        bookmarks.getTable().setHeaderVisible(true);
        bookmarks.getTable().setLinesVisible(true);

        bookmarks.setContentProvider(ArrayContentProvider.getInstance());

        bookmarks.setInput(client.getSettings().getBookmarks());
        bookmarks.refresh();

        bookmarks.addSelectionChangedListener(
                        e -> view.setInformationPaneInput(e.getStructuredSelection().getFirstElement()));

        new ContextMenu(bookmarks.getTable(), this::fillContextMenu).hook();

        return container;
    }

    @Override
    public void onModified(Object element, Object newValue, Object oldValue)
    {
        client.touch();
    }

    private void fillContextMenu(IMenuManager manager)
    {
        Bookmark bookmark = (Bookmark) ((IStructuredSelection) bookmarks.getSelection()).getFirstElement();

        if (bookmark == null)
            return;

        if (!bookmark.isSeparator())
            addTestMenu(manager, bookmark);

        addMoveUpAndDownActions(manager, bookmark);

        manager.add(new Separator());
        manager.add(new Action(Messages.BookmarksListView_insertBefore)
        {
            @Override
            public void run()
            {
                Bookmark index = (Bookmark) ((IStructuredSelection) bookmarks.getSelection()).getFirstElement();
                Bookmark wl = new Bookmark(Messages.BookmarksListView_NewBookmark, DEFAULT_URL);

                client.getSettings().insertBookmark(index, wl);
                client.touch();

                bookmarks.setInput(client.getSettings().getBookmarks());
                bookmarks.editElement(wl, 0);
            }
        });

        manager.add(new Action(Messages.BookmarksListView_insertAfter)
        {
            @Override
            public void run()
            {
                Bookmark index = (Bookmark) ((IStructuredSelection) bookmarks.getSelection()).getFirstElement();
                Bookmark wl = new Bookmark(Messages.BookmarksListView_NewBookmark, DEFAULT_URL);

                client.getSettings().insertBookmarkAfter(index, wl);
                client.touch();

                bookmarks.setInput(client.getSettings().getBookmarks());
                bookmarks.editElement(wl, 0);
            }
        });

        manager.add(new Action(Messages.BookmarksListView_addSeparator)
        {
            @Override
            public void run()
            {
                Bookmark index = (Bookmark) ((IStructuredSelection) bookmarks.getSelection()).getFirstElement();
                Bookmark wl = new Bookmark("-", ""); //$NON-NLS-1$ //$NON-NLS-2$

                client.getSettings().insertBookmarkAfter(index, wl);
                client.touch();

                bookmarks.setInput(client.getSettings().getBookmarks());
            }
        });

        manager.add(new Separator());
        addSubmenuWithPlaceholders(manager);

        manager.add(new Separator());
        manager.add(new Action(Messages.BookmarksListView_delete)
        {
            @Override
            public void run()
            {
                ClientSettings settings = client.getSettings();
                for (Object element : ((IStructuredSelection) bookmarks.getSelection()).toArray())
                    settings.removeBookmark((Bookmark) element);

                client.touch();
                bookmarks.setInput(settings.getBookmarks());
            }
        });

    }

    private void addSubmenuWithPlaceholders(IMenuManager manager)
    {
        MenuManager submenu = new MenuManager(Messages.BookmarksListView_replacements);
        manager.add(submenu);

        @SuppressWarnings("nls")
        List<String> defaultReplacements = Arrays.asList("isin", "name", "wkn", "tickerSymbol", "tickerSymbolPrefix");

        submenu.add(new LabelOnly(Messages.BookmarksListView_LabelDefaultReplacements));
        defaultReplacements.forEach(r -> addReplacementMenu(submenu, r));

        submenu.add(new Separator());
        submenu.add(new LabelOnly(Messages.BookmarksListView_LabelAttributeReplacements));
        client.getSettings().getAttributeTypes().filter(a -> a.supports(Security.class))
                        .filter(a -> !defaultReplacements.contains(a.getColumnLabel()))
                        .forEach(a -> addReplacementMenu(submenu, a.getColumnLabel()));

        submenu.add(new Separator());
        submenu.add(new LabelOnly(Messages.BookmarksListView_LabelReplaceFirstAvailable));
        addReplacementMenu(submenu, "isin,wkn"); //$NON-NLS-1$
    }

    private void addReplacementMenu(MenuManager manager, String replacement)
    {
        manager.add(new SimpleAction('{' + replacement + '}', a -> {
            Bookmark bookmark = (Bookmark) ((IStructuredSelection) bookmarks.getSelection()).getFirstElement();
            bookmark.setPattern(bookmark.getPattern() + '{' + replacement + '}');
            bookmarks.refresh(bookmark);
            client.touch();
        }));
    }

    private void addTestMenu(IMenuManager manager, Bookmark bookmark)
    {
        MenuManager securities = new MenuManager(Messages.MenuOpenSecurityOnSite);
        for (Security security : client.getSecurities())
        {
            securities.add(new SimpleAction(security.getName(),
                            a -> DesktopAPI.browse(bookmark.constructURL(client, security))));
        }
        manager.add(securities);
        manager.add(new Separator());
    }

    private void addMoveUpAndDownActions(IMenuManager manager, Bookmark bookmark)
    {
        int index = client.getSettings().getBookmarks().indexOf(bookmark);
        if (index > 0)
        {
            manager.add(new Action(Messages.MenuMoveUp)
            {
                @Override
                public void run()
                {
                    ClientSettings settings = client.getSettings();
                    settings.removeBookmark(bookmark);
                    settings.insertBookmark(index - 1, bookmark);
                    bookmarks.setInput(client.getSettings().getBookmarks());
                    client.touch();
                }
            });
        }

        if (index < client.getSettings().getBookmarks().size() - 1)
        {
            manager.add(new Action(Messages.MenuMoveDown)
            {
                @Override
                public void run()
                {
                    ClientSettings settings = client.getSettings();
                    settings.removeBookmark(bookmark);
                    settings.insertBookmark(index + 1, bookmark);
                    bookmarks.setInput(client.getSettings().getBookmarks());
                    client.touch();
                }
            });
        }
    }
}
