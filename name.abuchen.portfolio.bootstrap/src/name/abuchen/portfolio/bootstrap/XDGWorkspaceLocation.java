package name.abuchen.portfolio.bootstrap;

import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.Optional;

import org.eclipse.core.runtime.Platform;

/**
 * Places the workspace on Linux according to the XDG Base Directory
 * Specification, i.e. in $XDG_DATA_HOME/PortfolioPerformance/workspace with
 * $XDG_DATA_HOME defaulting to ~/.local/share.
 * <p>
 * The product configures ~/.PortfolioPerformance/workspace as default because
 * the launcher cannot fall back to ~/.local/share if $XDG_DATA_HOME is not set.
 * An existing workspace in the old location is kept.
 * <p>
 * The instance location can only be set as long as nobody has read it.
 * Therefore {@link #apply()} must run before any instance scoped preference
 * is accessed.
 */
/* package */ final class XDGWorkspaceLocation
{
    private static final String LEGACY_DIRECTORY = ".PortfolioPerformance"; //$NON-NLS-1$
    private static final String APPLICATION_DIRECTORY = "PortfolioPerformance"; //$NON-NLS-1$
    private static final String WORKSPACE_DIRECTORY = "workspace"; //$NON-NLS-1$

    private XDGWorkspaceLocation()
    {
    }

    /**
     * Sets the instance location to the XDG data directory if applicable.
     *
     * @return a message to log once a logger is available, or empty if
     *         nothing has been changed
     */
    /* package */ static Optional<String> apply()
    {
        if (!Platform.OS_LINUX.equals(Platform.getOS()))
            return Optional.empty();

        var location = Platform.getInstanceLocation();

        // -data or osgi.instance.area set explicitly, or already in use
        if (location == null || location.isSet() || location.isReadOnly())
            return Optional.empty();

        var userHome = new File(System.getProperty("user.home")); //$NON-NLS-1$
        var legacyWorkspace = new File(new File(userHome, LEGACY_DIRECTORY), WORKSPACE_DIRECTORY);

        // only replace the default of the product, but not a default changed
        // by a package maintainer (for example Flatpak)
        var defaultLocation = location.getDefault();
        if (defaultLocation == null || !isSameDirectory(defaultLocation, legacyWorkspace))
            return Optional.empty();

        var workspace = computeWorkspace(userHome, legacyWorkspace.exists(), System.getenv("XDG_DATA_HOME")); //$NON-NLS-1$
        if (workspace.isEmpty())
            return Optional.empty();

        var directory = workspace.get();

        try
        {
            var url = toURL(directory);

            // the unencoded URL splits off '#' and '?' as fragment and query,
            // i.e. it would point to a different directory
            if (url.getRef() != null || url.getQuery() != null)
                return Optional.of(MessageFormat.format("Could not set workspace {0}; using {1}", //$NON-NLS-1$
                                directory, legacyWorkspace));

            // mkdirs() also returns false if the directory already exists
            if (!directory.mkdirs() && !directory.isDirectory())
                return Optional.of(MessageFormat.format("Could not create workspace {0}; using {1}", //$NON-NLS-1$
                                directory, legacyWorkspace));

            location.set(url, false);
            return Optional.of(MessageFormat.format("Using workspace {0}", directory)); //$NON-NLS-1$
        }
        catch (IllegalStateException | IOException e)
        {
            return Optional.of(MessageFormat.format("Could not set workspace {0}; using {1}: {2}", //$NON-NLS-1$
                            directory, legacyWorkspace, e.getMessage()));
        }
    }

    /**
     * Returns the workspace directory to use, or empty if the default of the
     * product should be kept.
     */
    /* package */ static Optional<File> computeWorkspace(File userHome, boolean legacyWorkspaceExists,
                    String xdgDataHome)
    {
        // keep the existing workspace: it contains the preferences, the
        // column configuration, and the window layout
        if (legacyWorkspaceExists)
            return Optional.empty();

        // the specification says that relative paths are invalid and should
        // be ignored
        var dataHome = xdgDataHome != null && !xdgDataHome.isBlank() && new File(xdgDataHome).isAbsolute()
                        ? new File(xdgDataHome)
                        : new File(new File(userHome, ".local"), "share"); //$NON-NLS-1$ //$NON-NLS-2$

        return Optional.of(new File(new File(dataHome, APPLICATION_DIRECTORY), WORKSPACE_DIRECTORY));
    }

    private static boolean isSameDirectory(URL url, File directory)
    {
        if (!"file".equals(url.getProtocol())) //$NON-NLS-1$
            return false;

        return Path.of(url.getFile()).normalize().equals(directory.toPath().normalize());
    }

    @SuppressWarnings("deprecation")
    private static URL toURL(File directory) throws MalformedURLException
    {
        // like Equinox, use an unencoded file URL because the workbench
        // resolves the location with new File(url.getFile())
        return new File(directory.getAbsolutePath() + File.separator).toURL();
    }
}
