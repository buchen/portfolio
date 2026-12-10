package name.abuchen.portfolio.ui.util;

import java.io.IOException;
import java.text.MessageFormat;

import org.eclipse.jface.action.MenuManager;
import org.eclipse.jface.action.Separator;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Shell;

import name.abuchen.portfolio.model.Attributable;
import name.abuchen.portfolio.model.AttributeType.ImageConverter;
import name.abuchen.portfolio.model.ClientSettings;
import name.abuchen.portfolio.ui.Messages;
import name.abuchen.portfolio.ui.PortfolioPlugin;
import name.abuchen.portfolio.ui.util.LogoManager.Variant;
import name.abuchen.portfolio.util.ImageUtil;

/**
 * Context menu to set and remove the logo of a security, account, portfolio or
 * investment plan - for the light and for the dark theme.
 */
public class LogoMenu extends MenuManager
{
    private final Attributable target;
    private final ClientSettings settings;
    private final Runnable onChange;

    /**
     * @param onChange
     *            called after the logo has been changed, typically to mark the
     *            client dirty
     */
    public LogoMenu(Attributable target, ClientSettings settings, Runnable onChange)
    {
        super(Messages.LabelLogo);

        this.target = target;
        this.settings = settings;
        this.onChange = onChange;

        addActions();
    }

    private void addActions()
    {
        var logos = LogoManager.instance();

        add(new SimpleAction(Messages.LabelSetLogo, a -> chooseLogo(Variant.LIGHT)));
        add(new SimpleAction(Messages.LabelSetDarkLogo, a -> chooseLogo(Variant.DARK)));

        var hasLightLogo = logos.hasCustomLogo(target, settings, Variant.LIGHT);
        var hasDarkLogo = logos.hasCustomLogo(target, settings, Variant.DARK);

        if (hasLightLogo || hasDarkLogo)
            add(new Separator());

        if (hasLightLogo)
            add(new SimpleAction(Messages.LabelRemoveLogo, a -> removeLogo(Variant.LIGHT)));

        if (hasDarkLogo)
            add(new SimpleAction(Messages.LabelRemoveDarkLogo, a -> removeLogo(Variant.DARK)));
    }

    private void chooseLogo(Variant variant)
    {
        Shell shell = Display.getDefault().getActiveShell();

        var dialog = new FileDialog(shell, SWT.OPEN);
        var filename = dialog.open();
        if (filename == null)
            return;

        try
        {
            var image = ImageUtil.instance().loadAndPrepare(filename, ImageConverter.MAXIMUM_SIZE_EMBEDDED_IMAGE,
                            ImageConverter.MAXIMUM_SIZE_EMBEDDED_IMAGE);

            if (image == null)
            {
                MessageDialog.openError(shell, Messages.MsgInvalidImage,
                                MessageFormat.format(Messages.MsgInvalidImageDetail, filename));
                return;
            }

            LogoManager.instance().setCustomLogo(target, settings, variant, image);
            onChange.run();
        }
        catch (IOException e)
        {
            PortfolioPlugin.log(e);
            MessageDialog.openError(shell, Messages.LabelInfo, e.getMessage());
        }
    }

    private void removeLogo(Variant variant)
    {
        LogoManager.instance().clearCustomLogo(target, settings, variant);
        onChange.run();
    }
}
