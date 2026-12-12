package name.abuchen.portfolio.ui.util;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;

import org.junit.Test;

@SuppressWarnings("nls")
public class FlatpakDocumentPortalTest
{
    @Test
    public void testPathsOfTheDocumentPortal()
    {
        assertThat(FlatpakDocumentPortal.isPortalPath("/run/user/1000/doc/1a2b3c4d"), is(true));
        assertThat(FlatpakDocumentPortal.isPortalPath("/run/user/1000/doc/1a2b3c4d/statement.pdf"), is(true));
        assertThat(FlatpakDocumentPortal.isPortalPath("/run/user/1000/doc"), is(true));
        assertThat(FlatpakDocumentPortal.isPortalPath("/run/flatpak/doc/deadbeef"), is(true));
    }

    @Test
    public void testOtherPaths()
    {
        assertThat(FlatpakDocumentPortal.isPortalPath(null), is(false));
        assertThat(FlatpakDocumentPortal.isPortalPath(""), is(false));
        assertThat(FlatpakDocumentPortal.isPortalPath("/home/user/doc"), is(false));
        assertThat(FlatpakDocumentPortal.isPortalPath("/home/user/run/user/1000/doc/1a2b3c4d"), is(false));
        assertThat(FlatpakDocumentPortal.isPortalPath("/run/user/1000/documents"), is(false));
        assertThat(FlatpakDocumentPortal.isPortalPath("/run/user/abc/doc/1a2b3c4d"), is(false));
        assertThat(FlatpakDocumentPortal.isPortalPath("C:\\Users\\user\\doc"), is(false));
    }
}
