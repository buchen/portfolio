package name.abuchen.portfolio;

import java.io.IOException;
import java.util.List;

import org.eclipse.core.runtime.ILog;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.MultiStatus;
import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.Status;
import org.osgi.framework.FrameworkUtil;

import name.abuchen.portfolio.util.WebAccess.WebAccessException;

public class PortfolioLog
{
    /**
     * Plugin ID for logging.
     */
    private static final String PLUGIN_ID = "name.abuchen.portfolio"; //$NON-NLS-1$

    private PortfolioLog()
    {
    }

    private static void log(IStatus status)
    {
        try
        {
            Platform.getLog(FrameworkUtil.getBundle(PortfolioLog.class)).log(status);
        }
        catch (NullPointerException | IllegalArgumentException e)
        {
            // when running unit tests via Infinitest, the platform log is not
            // available
            System.err.println(status); // NOSONAR
        }
    }

    /**
     * Logs the given error to the application log.
     * 
     * @param t
     *            {@link Throwable}
     */
    public static void error(Throwable t)
    {
        log(new Status(IStatus.ERROR, PLUGIN_ID, t.getMessage(), t));
    }

    /**
     * Logs the given errors to the application log.
     * 
     * @param t
     *            {@link Throwable}
     */
    public static void error(List<? extends Throwable> errors)
    {
        ILog log = Platform.getLog(FrameworkUtil.getBundle(PortfolioLog.class));
        for (Throwable t : errors)
            log.log(new Status(IStatus.ERROR, PLUGIN_ID, t.getMessage(), t));
    }

    /**
     * Logs the messages of the given errors but without the full stack trace.
     * Instead, the message will include the calling class name only. This is
     * useful for common error messages which occur as part of the price
     * updates.
     */
    public static void abbreviated(List<? extends Throwable> errors)
    {
        StackWalker walker = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
        abbreviated(walker.getCallerClass(), errors);
    }

    /**
     * Logs the message of the given error but without the full stack trace.
     * Instead, the message will include the calling class name only. This is
     * useful for common error messages which occur as part of the price
     * updates.
     */
    public static void abbreviated(Throwable error)
    {
        // determine the caller here: delegating to the list variant would
        // name PortfolioLog itself as the caller
        StackWalker walker = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
        abbreviated(walker.getCallerClass(), List.of(error));
    }

    private static void abbreviated(Class<?> callerClass, List<? extends Throwable> errors)
    {
        ILog log = Platform.getLog(FrameworkUtil.getBundle(PortfolioLog.class));
        for (Throwable t : errors)
            log.log(buildAbbreviatedStatus(callerClass, t));
    }

    /* package */ static IStatus buildAbbreviatedStatus(Class<?> callerClass, Throwable error)
    {
        return new Status(IStatus.ERROR, PLUGIN_ID, "[" + callerClass.getSimpleName() + "] " + describe(error)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns a one-line description of the error for the log: its message,
     * preceded by the type of the error where the message alone does not say
     * what went wrong. An UnknownHostException, for example, carries only the
     * host name. The plain IOException, IllegalArgumentException and
     * WebAccessException the quote feeds create carry a complete message.
     */
    public static String describe(Throwable error)
    {
        var message = error.getMessage();
        if (message == null || message.isBlank())
            return error.getClass().getSimpleName();

        var type = error.getClass();
        if (type == IOException.class || type == IllegalArgumentException.class || type == WebAccessException.class)
            return message;

        return type.getSimpleName() + ": " + message; //$NON-NLS-1$
    }

    /**
     * Logs the given error message to the application log.
     * 
     * @param message
     *            error message
     */
    public static void error(String message)
    {
        StackWalker walker = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
        Class<?> callerClass = walker.getCallerClass();

        log(new Status(IStatus.ERROR, callerClass.getName(), message));
    }

    /**
     * Logs the given warning message to the application log.
     * 
     * @param message
     *            warning message
     */
    public static void warning(String message)
    {
        StackWalker walker = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
        Class<?> callerClass = walker.getCallerClass();

        log(new Status(IStatus.WARNING, callerClass.getName(), message));
    }

    /**
     * Logs an informational message to the application log.
     *
     * @param message
     *            warning message
     */
    public static void info(String message)
    {
        StackWalker walker = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
        Class<?> callerClass = walker.getCallerClass();

        log(new Status(IStatus.INFO, callerClass.getName(), message));
    }

    /**
     * Logs an informational message with a list of detail lines to the
     * application log. When details are present the entry is a
     * {@link MultiStatus} whose children render as expandable rows in the
     * Error Log view; an empty list logs a plain informational status.
     *
     * @param message
     *            summary line
     * @param details
     *            detail lines, one child status each
     */
    public static void info(String message, List<String> details)
    {
        StackWalker walker = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
        Class<?> callerClass = walker.getCallerClass();

        log(buildInfoStatus(callerClass.getName(), message, details));
    }

    /* package */ static IStatus buildInfoStatus(String pluginId, String message, List<String> details)
    {
        if (details.isEmpty())
            return new Status(IStatus.INFO, pluginId, message);

        IStatus[] children = details.stream() //
                        .map(detail -> (IStatus) new Status(IStatus.INFO, pluginId, detail)) //
                        .toArray(IStatus[]::new);

        return new MultiStatus(pluginId, IStatus.OK, children, message, null);
    }

}
