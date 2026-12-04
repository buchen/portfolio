package name.abuchen.portfolio.ui.util.viewers;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import org.eclipse.core.runtime.Platform;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Table;

import name.abuchen.portfolio.PortfolioLog;

/**
 * Clears the native sorted-column highlight, which Windows paints white on
 * transparent tables in the dark theme (#1823).
 */
/* package */ final class SortColumnHighlightFix
{
    private static final boolean IS_WINDOWS = Platform.OS_WIN32.equals(Platform.getOS());

    private static final int LVM_FIRST = 0x1000;
    private static final int LVM_GETBKCOLOR = LVM_FIRST;
    private static final int LVM_SETSELECTEDCOLUMN = LVM_FIRST + 140;
    private static final int LVM_GETSELECTEDCOLUMN = LVM_FIRST + 174;
    private static final int CLR_NONE = 0xFFFFFFFF;
    private static final int NO_COLUMN = -1;

    private static Method sendMessage;
    private static Field handleField;
    private static boolean isUnavailable = false;

    private SortColumnHighlightFix()
    {
    }

    /* package */ static void clear(Table table)
    {
        if (!IS_WINDOWS || table == null || table.isDisposed())
            return;

        if (!initialize())
            return;

        var send = sendMessage;

        try
        {
            long handle = handleField.getLong(table);

            int bkColor = (int) (long) send.invoke(null, handle, LVM_GETBKCOLOR, 0L, 0L);
            if (bkColor != CLR_NONE)
                return;

            int selected = (int) (long) send.invoke(null, handle, LVM_GETSELECTEDCOLUMN, 0L, 0L);
            if (selected == NO_COLUMN)
                return;

            send.invoke(null, handle, LVM_SETSELECTEDCOLUMN, (long) NO_COLUMN, 0L);
            table.redraw();
        }
        catch (ReflectiveOperationException | RuntimeException e)
        {
            isUnavailable = true;
            PortfolioLog.error(e);
        }
    }

    private static boolean initialize()
    {
        if (isUnavailable)
            return false;

        if (sendMessage != null && handleField != null)
            return true;

        try
        {
            // OS is Win32-only and Cocoa has no Control.handle; reflection
            // keeps the bundle compiling on all platforms
            var os = Class.forName("org.eclipse.swt.internal.win32.OS", true, Table.class.getClassLoader()); //$NON-NLS-1$
            sendMessage = os.getMethod("SendMessage", long.class, int.class, long.class, long.class); //$NON-NLS-1$
            handleField = Control.class.getField("handle"); //$NON-NLS-1$
            return true;
        }
        catch (ReflectiveOperationException | RuntimeException e)
        {
            isUnavailable = true;
            PortfolioLog.error(e);
            return false;
        }
    }
}
