package name.abuchen.portfolio.model;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.MatcherAssert.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;

import org.junit.Test;

import name.abuchen.portfolio.online.impl.YahooFinanceQuoteFeed;

@SuppressWarnings("nls")
public class BookmarkTemplateTest
{
    private static BookmarkTemplate template(String id)
    {
        return ClientSettings.getBookmarkTemplate(id).orElseThrow();
    }

    @Test
    public void testTemplateIdsAndPatternsAreUnique()
    {
        var ids = new HashSet<String>();
        var patterns = new HashSet<String>();

        for (var t : ClientSettings.getBookmarkTemplates())
        {
            assertThat(t.getId(), ids.add(t.getId()), is(true));
            assertThat(t.getPattern(), patterns.add(t.getPattern()), is(true));
            for (var p : t.getFormerPatterns())
                assertThat(p, patterns.add(p), is(true));
        }
    }

    @Test
    public void testDefaultBookmarksAreLinkedToTemplates()
    {
        var bookmarks = ClientSettings.getDefaultBookmarks();
        var templates = ClientSettings.getBookmarkTemplates();

        assertThat(bookmarks.size(), is(templates.size()));

        for (int ii = 0; ii < bookmarks.size(); ii++)
        {
            var bookmark = bookmarks.get(ii);
            var t = templates.get(ii);

            assertThat(bookmark.isLinkedToTemplate(), is(true));
            assertThat(bookmark.getTemplateId(), is(t.getId()));
            assertThat(bookmark.getLabel(), is(t.getLabel()));
            assertThat(bookmark.getPattern(), is(t.getPattern()));
        }
    }

    @Test
    public void testLinkedBookmarkReadsLabelAndPatternFromTemplate()
    {
        var bookmark = new Bookmark("old label", "http://www.ariva.de/{isin}");
        bookmark.setTemplateId("ariva");

        assertThat(bookmark.getLabel(), is("ariva.de"));
        assertThat(bookmark.getPattern(), is("https://www.ariva.de/{isin}"));

        var security = new Security("Daimler", "DE0007100000", "", YahooFinanceQuoteFeed.ID);
        assertThat(bookmark.constructURL(new Client(), security), is("https://www.ariva.de/DE0007100000"));
    }

    @Test
    public void testEditingLabelUnlinksAndKeepsTemplatePattern()
    {
        var bookmark = template("yahoo").toBookmark();

        bookmark.setLabel("Yahoo");

        assertThat(bookmark.getTemplateId(), is(nullValue()));
        assertThat(bookmark.isLinkedToTemplate(), is(false));
        assertThat(bookmark.getLabel(), is("Yahoo"));
        assertThat(bookmark.getPattern(), is(template("yahoo").getPattern()));
    }

    @Test
    public void testEditingPatternUnlinksAndKeepsTemplateLabel()
    {
        var bookmark = template("onvista").toBookmark();

        bookmark.setPattern("https://www.onvista.de/{isin}");

        assertThat(bookmark.getTemplateId(), is(nullValue()));
        assertThat(bookmark.getLabel(), is(template("onvista").getLabel()));
        assertThat(bookmark.getPattern(), is("https://www.onvista.de/{isin}"));
    }

    @Test
    public void testUnlinkTemplateCreatesEditableCopy()
    {
        var bookmark = new Bookmark("stale", "http://www.fondsweb.de/{isin}");
        bookmark.setTemplateId("fondsweb");

        bookmark.unlinkTemplate();

        assertThat(bookmark.getTemplateId(), is(nullValue()));
        assertThat(bookmark.getLabel(), is("fondsweb.com"));
        assertThat(bookmark.getPattern(), is("https://www.fondsweb.com/{isin}"));
    }

    @Test
    public void testUnknownTemplateFallsBackToStoredValues()
    {
        var bookmark = new Bookmark("finanztreff.de",
                        "http://www.finanztreff.de/kurse_einzelkurs_suche.htn?suchbegriff={isin}");
        bookmark.setTemplateId("does-not-exist");

        assertThat(bookmark.isLinkedToTemplate(), is(false));
        assertThat(bookmark.getLabel(), is("finanztreff.de"));
        assertThat(bookmark.getPattern(),
                        is("http://www.finanztreff.de/kurse_einzelkurs_suche.htn?suchbegriff={isin}"));
    }

    @Test
    public void testUpgradeLinksCurrentAndFormerDefaultPatterns()
    {
        var client = new Client();
        var settings = client.getSettings();
        settings.clearBookmarks();

        var oldYahoo = new Bookmark("Yahoo Finance", "http://de.finance.yahoo.com/q?s={tickerSymbol}");
        var currentOnvista = new Bookmark("onvista.de", "https://www.onvista.de/suche.html?SEARCH_VALUE={isin}");
        var renamedAriva = new Bookmark("Ariva", "https://www.ariva.de/{isin}");
        var custom = new Bookmark("my bank", "https://example.com/{isin}");
        var changedYahoo = new Bookmark("Yahoo", "https://finance.yahoo.com/quote/{tickerSymbol}/news");
        var removedTemplate = new Bookmark("finanztreff.de",
                        "http://www.finanztreff.de/kurse_einzelkurs_suche.htn?suchbegriff={isin}");
        var separator = new Bookmark("-", "");

        settings.getBookmarks().add(oldYahoo);
        settings.getBookmarks().add(currentOnvista);
        settings.getBookmarks().add(renamedAriva);
        settings.getBookmarks().add(custom);
        settings.getBookmarks().add(changedYahoo);
        settings.getBookmarks().add(removedTemplate);
        settings.getBookmarks().add(separator);

        client.setVersion(70);
        ClientFactory.upgradeModel(client);

        assertThat(client.getVersion(), is(Client.CURRENT_VERSION));

        assertThat(oldYahoo.getTemplateId(), is("yahoo"));
        assertThat(oldYahoo.getPattern(), is("https://finance.yahoo.com/quote/{tickerSymbol}"));
        assertThat(oldYahoo.getLabel(), is("finance.yahoo.com"));

        assertThat(currentOnvista.getTemplateId(), is("onvista"));
        assertThat(renamedAriva.getTemplateId(), is("ariva"));

        assertThat(custom.getTemplateId(), is(nullValue()));
        assertThat(changedYahoo.getTemplateId(), is(nullValue()));
        assertThat(changedYahoo.getPattern(), is("https://finance.yahoo.com/quote/{tickerSymbol}/news"));
        assertThat(removedTemplate.getTemplateId(), is(nullValue()));
        assertThat(separator.getTemplateId(), is(nullValue()));
        assertThat(separator.isSeparator(), is(true));

        assertThat(settings.getBookmarks().size(), is(7));
    }

    private static Client clientWithLinkedAndUnlinkedBookmark()
    {
        var client = new Client();
        client.getSettings().clearBookmarks();
        client.getSettings().getBookmarks().add(template("justetf").toBookmark());
        client.getSettings().getBookmarks().add(new Bookmark("my bank", "https://example.com/{isin}"));
        return client;
    }

    private static void assertLinkedAndUnlinkedBookmark(Client client)
    {
        var bookmarks = client.getSettings().getBookmarks();
        assertThat(bookmarks.size(), is(2));

        assertThat(bookmarks.get(0).getTemplateId(), is("justetf"));
        assertThat(bookmarks.get(0).getPattern(), is(template("justetf").getPattern()));

        assertThat(bookmarks.get(1).getTemplateId(), is(nullValue()));
        assertThat(bookmarks.get(1).getLabel(), is("my bank"));
        assertThat(bookmarks.get(1).getPattern(), is("https://example.com/{isin}"));
    }

    @Test
    public void testProtobufKeepsTemplateLink() throws IOException
    {
        var writer = new ProtobufWriter();

        var out = new ByteArrayOutputStream();
        writer.save(clientWithLinkedAndUnlinkedBookmark(), out);

        assertLinkedAndUnlinkedBookmark(writer.load(new ByteArrayInputStream(out.toByteArray())));
    }

    @Test
    public void testXmlKeepsTemplateLink() throws IOException
    {
        var serialization = new ClientFactory.XmlSerialization(false);

        var out = new ByteArrayOutputStream();
        serialization.save(clientWithLinkedAndUnlinkedBookmark(), out);

        var in = new InputStreamReader(new ByteArrayInputStream(out.toByteArray()), StandardCharsets.UTF_8);
        assertLinkedAndUnlinkedBookmark(serialization.load(in));
    }
}
