package name.abuchen.portfolio.ui.util.viewers;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

import org.eclipse.core.runtime.Platform;
import org.junit.Test;
import org.osgi.framework.Version;

@SuppressWarnings("nls")
public class SortColumnHighlightFixTest
{
    private static final Version CHECKED_SWT_VERSION = new Version(3, 134, 0);

    @Test
    public void testWorkaroundCheckedAgainstCurrentSwtVersion()
    {
        var version = Platform.getBundle("org.eclipse.swt").getVersion();
        var current = new Version(version.getMajor(), version.getMinor(), version.getMicro());

        assertThat("SWT was updated. Check on Windows that the reflective lookups of "
                        + "SortColumnHighlightFix still work and whether it is still needed (#1823), "
                        + "then remove it or update CHECKED_SWT_VERSION.", current, is(CHECKED_SWT_VERSION));
    }
}
