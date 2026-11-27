package name.abuchen.portfolio.ui.util;

import java.io.File;
import java.util.regex.Pattern;

import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.widgets.Shell;

import name.abuchen.portfolio.ui.Messages;

/**
 * The Flatpak document portal hands each selected file over in a directory of
 * its own, e.g. <code>/run/user/1000/doc/1a2b3c4d/statement.pdf</code>, and
 * removes it later on (#4492).
 */
public final class FlatpakDocumentPortal
{
    private static final Pattern PORTAL_PATH = Pattern.compile("^/run/(user/\\d+|flatpak)/doc(/.*)?$"); //$NON-NLS-1$

    private FlatpakDocumentPortal()
    {
    }

    public static boolean isPortalPath(String path)
    {
        return path != null && PORTAL_PATH.matcher(path).matches();
    }

    /**
     * Shows an error and returns false if files selected through the portal
     * cannot be found, because SWT returns only one common directory (#4536).
     */
    public static boolean checkSelectedFiles(Shell shell, String filterPath, String[] filenames)
    {
        if (filenames.length < 2 || !isPortalPath(filterPath))
            return true;

        for (var filename : filenames)
        {
            if (!new File(filterPath, filename).exists())
            {
                MessageDialog.openError(shell, Messages.LabelError, Messages.MsgErrorMultipleFilesFlatpak);
                return false;
            }
        }

        return true;
    }
}
