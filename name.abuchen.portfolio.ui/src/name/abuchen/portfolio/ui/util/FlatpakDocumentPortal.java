package name.abuchen.portfolio.ui.util;

import java.util.regex.Pattern;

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
}
