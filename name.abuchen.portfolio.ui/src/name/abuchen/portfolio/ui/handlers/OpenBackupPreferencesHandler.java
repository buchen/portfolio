package name.abuchen.portfolio.ui.handlers;

import org.eclipse.core.commands.Parameterization;
import org.eclipse.core.commands.ParameterizedCommand;
import org.eclipse.core.commands.common.NotDefinedException;
import org.eclipse.e4.core.commands.ECommandService;
import org.eclipse.e4.core.commands.EHandlerService;
import org.eclipse.e4.core.di.annotations.Execute;

import name.abuchen.portfolio.ui.PortfolioPlugin;
import name.abuchen.portfolio.ui.UIConstants;

/**
 * Opens the preferences directly on the backups page. Used by the button that
 * the {@link name.abuchen.portfolio.ui.addons.BackupIndicatorAddon} shows if no
 * backup is created before saving.
 */
public class OpenBackupPreferencesHandler
{
    private static final String BACKUPS_PAGE = "backups"; //$NON-NLS-1$

    @Execute
    public void execute(ECommandService commandService, EHandlerService handlerService)
    {
        try
        {
            var command = commandService.getCommand(UIConstants.Command.PREFERENCES);
            var page = command.getParameter(UIConstants.Parameter.PAGE);
            var parameterized = new ParameterizedCommand(command,
                            new Parameterization[] { new Parameterization(page, BACKUPS_PAGE) });
            if (handlerService.canExecute(parameterized))
                handlerService.executeHandler(parameterized);
        }
        catch (NotDefinedException e)
        {
            PortfolioPlugin.log(e);
        }
    }
}
