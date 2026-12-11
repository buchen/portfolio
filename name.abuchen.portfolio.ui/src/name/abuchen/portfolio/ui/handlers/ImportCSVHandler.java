package name.abuchen.portfolio.ui.handlers;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import jakarta.inject.Named;

import org.eclipse.e4.core.contexts.ContextInjectionFactory;
import org.eclipse.e4.core.contexts.IEclipseContext;
import org.eclipse.e4.core.di.annotations.CanExecute;
import org.eclipse.e4.core.di.annotations.Execute;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.e4.ui.services.IServiceConstants;
import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.wizard.WizardDialog;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Shell;

import name.abuchen.portfolio.datatransfer.csv.CSVConfig;
import name.abuchen.portfolio.datatransfer.csv.CSVConfigManager;
import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.ui.Messages;
import name.abuchen.portfolio.ui.UIConstants;
import name.abuchen.portfolio.ui.editor.FilePathHelper;
import name.abuchen.portfolio.ui.editor.PortfolioPart;
import name.abuchen.portfolio.ui.wizards.datatransfer.CSVImportWizard;

public class ImportCSVHandler
{
    @CanExecute
    boolean isVisible(@Named(IServiceConstants.ACTIVE_PART) MPart part)
    {
        return MenuHelper.isClientPartActive(part);
    }

    @Execute
    public void execute(@Named(IServiceConstants.ACTIVE_PART) MPart part,
                    @Named(IServiceConstants.ACTIVE_SHELL) Shell shell, //
                    IEclipseContext context, //
                    CSVConfigManager configManager,
                    @org.eclipse.e4.core.di.annotations.Optional @Named("name.abuchen.portfolio.ui.param.name") String index)
    {
        MenuHelper.getActiveClient(part).ifPresent(client -> runImport((PortfolioPart) part.getObject(), shell, context,
                        configManager, index, client, null, null));
    }

    public static void runImport(PortfolioPart part, Shell shell, IEclipseContext context,
                    CSVConfigManager configManager,
                    @org.eclipse.e4.core.di.annotations.Optional @Named("name.abuchen.portfolio.ui.param.name") String index,
                    Client client, Account account, Portfolio portfolio)
    {
        if (client.getAccounts().isEmpty())
        {
            MessageDialog.openError(shell, Messages.LabelError, Messages.MsgErrorAccountNotExist);
            return;
        }

        if (client.getPortfolios().isEmpty())
        {
            MessageDialog.openError(shell, Messages.LabelError, Messages.MsgErrorPortfolioNotExist);
            return;
        }

        // remember the path for the depot the import was triggered for
        // (portfolio > account)
        String qualifier = null;
        if (portfolio != null)
            qualifier = portfolio.getUUID();
        else if (account != null)
            qualifier = account.getUUID();

        FilePathHelper helper = new FilePathHelper(part, UIConstants.Preferences.CSV_IMPORT_PATH, qualifier);

        FileDialog fileDialog = new FileDialog(shell, SWT.OPEN);
        fileDialog.setFilterNames(new String[] { Messages.CSVImportLabelFileCSV, Messages.CSVImportLabelFileAll });
        // GTK matches the file name case sensitive; mixed case endings would
        // stay hidden otherwise
        fileDialog.setFilterExtensions(new String[] { "*.csv;*.CSV;*.Csv", "*.*" }); //$NON-NLS-1$ //$NON-NLS-2$
        fileDialog.setFilterPath(helper.getPath());
        String fileName = fileDialog.open();

        if (fileName == null)
            return;

        helper.savePath(fileDialog.getFilterPath());

        IPreferenceStore preferences = part.getPreferenceStore();

        CSVImportWizard wizard = new CSVImportWizard(client, preferences, new File(fileName));
        ContextInjectionFactory.inject(wizard, context);
        if (account != null)
            wizard.setTarget(account);
        if (portfolio != null)
        {
            wizard.setTarget(portfolio);
            wizard.setExtractor("portfolio-transaction"); //$NON-NLS-1$
        }
        if (index != null)
        {
            // see comment CSVConfigurationsMenuContribution#aboutToShow

            int ii = Integer.parseInt(index);

            List<CSVConfig> all = new ArrayList<>();
            all.addAll(configManager.getBuiltInConfigurations());
            all.addAll(configManager.getUserSpecificConfigurations());

            if (ii >= 0 && ii < all.size())
                wizard.setConfiguration(all.get(ii));
        }

        Dialog wizwardDialog = new WizardDialog(shell, wizard);
        wizwardDialog.open();
    }
}
