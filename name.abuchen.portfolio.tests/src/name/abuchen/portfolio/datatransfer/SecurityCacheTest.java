package name.abuchen.portfolio.datatransfer;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import name.abuchen.portfolio.datatransfer.Extractor.BuySellEntryItem;
import name.abuchen.portfolio.datatransfer.Extractor.InputFile;
import name.abuchen.portfolio.datatransfer.Extractor.Item;
import name.abuchen.portfolio.datatransfer.Extractor.SecurityItem;
import name.abuchen.portfolio.model.BuySellEntry;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.money.CurrencyUnit;

@SuppressWarnings("nls")
public class SecurityCacheTest
{
    private Client client;

    @Before
    public void setupClient()
    {
        client = new Client();

        Security security = new Security();
        security.setName("Security Name");
        security.setIsin("DE0007164600");
        security.setTickerSymbol("SAP.DE");
        security.setWkn("716460");
        client.addSecurity(security);
    }

    @Test
    public void testThatSecurityIsMatchedByNameOnlyIfISINMatches()
    {
        SecurityCache cache = new SecurityCache(client);
        Security lookup = cache.lookup("DE000BASF111", null, null, "Security Name", () -> new Security());
        assertThat(client.getSecurities().get(0), not(is(lookup)));
    }

    @Test
    public void testThatSecurityIsMatchedByNameOnlyIfWKNMatches()
    {
        SecurityCache cache = new SecurityCache(client);
        Security lookup = cache.lookup(null, null, "BASF11", "Security Name", () -> new Security());
        assertThat(client.getSecurities().get(0), not(is(lookup)));
    }

    @Test
    public void testThatSecurityIsMatchedByName()
    {
        SecurityCache cache = new SecurityCache(client);
        Security lookup = cache.lookup(null, null, null, "Security Name", () -> new Security());
        assertThat(client.getSecurities().get(0), is(lookup));
    }

    @Test
    public void testThatSecurityIsMatchedByTickerSymbol()
    {
        SecurityCache cache = new SecurityCache(client);
        Security lookup = cache.lookup(null, "SAP", null, null, () -> new Security());
        assertThat(client.getSecurities().get(0), is(lookup));
    }

    @Test
    public void testThatSecurityWithDuplicateIdentiferAreNotMatched()
    {
        Security duplicate = new Security();
        duplicate.setName("Security Name");
        duplicate.setIsin("DE0007164600");
        duplicate.setTickerSymbol("SAP.DE");
        duplicate.setWkn("716460");
        client.addSecurity(duplicate);

        SecurityCache cache = new SecurityCache(client);
        Security lookup = cache.lookup("DE0007164600", null, null, null, () -> new Security());

        assertThat(client.getSecurities().contains(lookup), is(false));
        assertThat(cache.wasCreated(lookup), is(true));

        var ambiguity = cache.getAmbiguity(lookup).orElseThrow();
        assertThat(ambiguity.candidates(), containsInAnyOrder(client.getSecurities().get(0), duplicate));
        assertThat(ambiguity.isNewSecurityAllowed(), is(false));
    }

    @Test
    public void testThatSecurityWithDuplicateIdentiferAreMatchedIfOneIsRetired()
    {
        Security duplicate = new Security();
        duplicate.setName("Security Name");
        duplicate.setIsin("DE0007164600");
        duplicate.setTickerSymbol("SAP.DE");
        duplicate.setWkn("716460");
        duplicate.setRetired(true);
        client.addSecurity(duplicate);

        SecurityCache cache = new SecurityCache(client);
        Security lookup = cache.lookup("DE0007164600", null, null, null, () -> new Security());
        assertThat(client.getSecurities().get(0), is(lookup));

        Security duplicate2 = new Security();
        duplicate2.setName("Security Name");
        duplicate2.setIsin("DE0007164600");
        duplicate2.setTickerSymbol("SAP.DE");
        duplicate2.setWkn("716460");
        duplicate2.setRetired(true);
        client.addSecurity(duplicate2);

        cache = new SecurityCache(client);
        lookup = cache.lookup("DE0007164600", null, null, null, () -> new Security());
        assertThat(client.getSecurities().get(0), is(lookup));
    }

    @Test
    public void testThatSecurityWithDuplicateIdentiferAreNotMatchedWithMultipleActive()
    {
        Security active2 = new Security();
        active2.setName("Security Name");
        active2.setIsin("DE0007164600");
        active2.setTickerSymbol("SAP.DE");
        active2.setWkn("716460");
        client.addSecurity(active2);
        
        Security duplicate = new Security();
        duplicate.setName("Security Name");
        duplicate.setIsin("DE0007164600");
        duplicate.setTickerSymbol("SAP.DE");
        duplicate.setWkn("716460");
        duplicate.setRetired(true);
        client.addSecurity(duplicate);

        Security duplicate2 = new Security();
        duplicate2.setName("Security Name");
        duplicate2.setIsin("DE0007164600");
        duplicate2.setTickerSymbol("SAP.DE");
        duplicate2.setWkn("716460");
        duplicate2.setRetired(true);
        client.addSecurity(duplicate2);

        SecurityCache cache = new SecurityCache(client);
        Security lookup = cache.lookup("DE0007164600", null, null, null, () -> new Security());

        // retired securities are no candidates as long as active ones match
        var ambiguity = cache.getAmbiguity(lookup).orElseThrow();
        assertThat(ambiguity.candidates(), containsInAnyOrder(client.getSecurities().get(0), active2));
    }

    @Test
    public void testWasCreatedFlag()
    {
        var existing = new Security("SAP SE", CurrencyUnit.EUR);
        existing.setIsin("DE0007164600");

        var client = new Client();
        client.addSecurity(existing);

        var cache = new SecurityCache(client);

        var matched = cache.lookup("DE0007164600", null, null, "SAP SE",
                        () -> new Security(null, CurrencyUnit.EUR));
        assertThat(cache.wasCreated(matched), is(false));
        assertThat(matched, is(existing));

        var created = cache.lookup("US0378331005", null, null, "Apple Inc.",
                        () -> new Security(null, CurrencyUnit.EUR));
        assertThat(cache.wasCreated(created), is(true));

        // second row, same new ISIN: returns the same object, still "created"
        var again = cache.lookup("US0378331005", null, null, "Apple Inc.",
                        () -> new Security(null, CurrencyUnit.EUR));
        assertThat(again, is(created));
        assertThat(cache.wasCreated(again), is(true));
    }

    @Test
    public void testThatSecurityWithIsinAndWknAndSecurityWithWknOnlyAreBothCandidates()
    {
        // setup security has ISIN, WKN, and ticker symbol
        var wknOnly = new Security("SAP", CurrencyUnit.EUR);
        wknOnly.setWkn("716460");
        client.addSecurity(wknOnly);

        var cache = new SecurityCache(client);

        var byIsinAndWkn = cache.lookup("DE0007164600", null, "716460", "SAP SE", () -> new Security());
        var ambiguity = cache.getAmbiguity(byIsinAndWkn).orElseThrow();
        assertThat(ambiguity.candidates(), containsInAnyOrder(client.getSecurities().get(0), wknOnly));
        assertThat(ambiguity.isNewSecurityAllowed(), is(false));

        // documents with the same candidates share the placeholder, so the
        // user chooses the security only once
        var byWkn = cache.lookup(null, null, "716460", "SAP SE", () -> new Security());
        assertThat(byWkn, is(byIsinAndWkn));

        // the WKN is derived from the German ISIN
        var byIsin = cache.lookup("DE0007164600", null, null, "SAP SE", () -> new Security());
        assertThat(byIsin, is(byIsinAndWkn));
    }

    @Test
    public void testThatTwoSecuritiesWithSameTickerSymbolOnlyAreBothCandidates()
    {
        var client = new Client();
        var first = new Security("Allianz", CurrencyUnit.EUR);
        first.setTickerSymbol("ALV.DE");
        client.addSecurity(first);
        var second = new Security("Allianz SE", CurrencyUnit.EUR);
        second.setTickerSymbol("ALV");
        client.addSecurity(second);

        var cache = new SecurityCache(client);
        var lookup = cache.lookup(null, "ALV", null, null, () -> new Security());

        var ambiguity = cache.getAmbiguity(lookup).orElseThrow();
        assertThat(ambiguity.candidates(), containsInAnyOrder(first, second));
        assertThat(ambiguity.isNewSecurityAllowed(), is(false));
    }

    @Test
    public void testThatTickerSymbolDoesNotMatchSecurityWithDifferentIsin()
    {
        var client = new Client();
        var allianz = new Security("Allianz SE", CurrencyUnit.EUR);
        allianz.setIsin("DE0008404005");
        allianz.setTickerSymbol("ALV");
        client.addSecurity(allianz);

        var cache = new SecurityCache(client);
        var autoliv = cache.lookup("US0528001094", "ALV", null, "Autoliv Inc.", () -> new Security());

        assertThat(autoliv, not(is(allianz)));
        assertThat(cache.getAmbiguity(autoliv).isPresent(), is(false));
        assertThat(autoliv.getIsin(), is("US0528001094"));
    }

    @Test
    public void testThatTickerSymbolOnlyMatchWithUnknownIsinOffersCandidatesAndNewSecurity()
    {
        var client = new Client();
        var allianz = new Security("Allianz SE", CurrencyUnit.EUR);
        allianz.setTickerSymbol("ALV");
        client.addSecurity(allianz);

        var cache = new SecurityCache(client);
        var autoliv = cache.lookup("US0528001094", "ALV", null, "Autoliv Inc.", () -> new Security());

        assertThat(autoliv, not(is(allianz)));
        var ambiguity = cache.getAmbiguity(autoliv).orElseThrow();
        assertThat(ambiguity.candidates(), is(List.of(allianz)));
        assertThat(ambiguity.isNewSecurityAllowed(), is(true));

        // a later document with the same ISIN finds the placeholder
        assertThat(cache.lookup("US0528001094", null, null, "Autoliv Inc.", () -> new Security()), is(autoliv));
    }

    @Test
    public void testThatTickerSymbolAndWknWithoutCommonIdentifierOffersCandidatesAndNewSecurity()
    {
        var client = new Client();
        var allianz = new Security("Allianz SE", CurrencyUnit.EUR);
        allianz.setTickerSymbol("ALV");
        allianz.setWkn("840400");
        client.addSecurity(allianz);

        var cache = new SecurityCache(client);
        var autoliv = cache.lookup("US0528001094", "ALV", null, "Autoliv Inc.", () -> new Security());

        var ambiguity = cache.getAmbiguity(autoliv).orElseThrow();
        assertThat(ambiguity.candidates(), is(List.of(allianz)));
        assertThat(ambiguity.isNewSecurityAllowed(), is(true));
    }

    @Test
    public void testThatTickerSymbolOnlyMatchesIfNameMatchesToo()
    {
        var client = new Client();
        var allianz = new Security("Allianz SE", CurrencyUnit.EUR);
        allianz.setTickerSymbol("ALV");
        client.addSecurity(allianz);

        var cache = new SecurityCache(client);
        var lookup = cache.lookup("DE0008404005", "ALV", null, "Allianz SE", () -> new Security());

        assertThat(lookup, is(allianz));
    }

    @Test
    public void testThatWknDerivedFromGermanIsinMatchesSecurity()
    {
        var client = new Client();
        var wknOnly = new Security("Allianz", CurrencyUnit.EUR);
        wknOnly.setWkn("840400");
        client.addSecurity(wknOnly);
        var isinOnly = new Security("SAP", CurrencyUnit.EUR);
        isinOnly.setIsin("DE0007164600");
        client.addSecurity(isinOnly);

        var cache = new SecurityCache(client);

        assertThat(cache.lookup("DE0008404005", null, null, "Allianz SE", () -> new Security()), is(wknOnly));
        assertThat(cache.lookup(null, null, "716460", "SAP SE", () -> new Security()), is(isinOnly));
    }

    @Test
    public void testThatDifferentWknIsIgnoredIfIsinMatches()
    {
        var client = new Client();
        var security = new Security("Apple", CurrencyUnit.USD);
        security.setIsin("US0378331005");
        security.setWkn("037833100"); // CUSIP
        client.addSecurity(security);

        var cache = new SecurityCache(client);

        assertThat(cache.lookup("US0378331005", null, "865985", "Apple Inc.", () -> new Security()), is(security));
    }

    @Test
    public void testThatDifferentWknExcludesSecurityWithoutIsin()
    {
        var client = new Client();
        var security = new Security("Apple", CurrencyUnit.USD);
        security.setWkn("037833100");
        security.setTickerSymbol("AAPL");
        client.addSecurity(security);

        var cache = new SecurityCache(client);
        var lookup = cache.lookup(null, "AAPL", "865985", "Apple Inc.", () -> new Security());

        assertThat(lookup, not(is(security)));
        assertThat(cache.getAmbiguity(lookup).isPresent(), is(false));
    }

    @Test
    public void testThatIsinIsMatchedIgnoringCase()
    {
        var cache = new SecurityCache(client);
        assertThat(cache.lookup("de0007164600", null, null, null, () -> new Security()),
                        is(client.getSecurities().get(0)));
    }

    @Test
    public void testThatRetiredSecuritiesAreCandidatesIfNoneIsActive()
    {
        var client = new Client();
        var first = new Security("SAP", CurrencyUnit.EUR);
        first.setIsin("DE0007164600");
        first.setRetired(true);
        client.addSecurity(first);
        var second = new Security("SAP SE", CurrencyUnit.EUR);
        second.setIsin("DE0007164600");
        second.setRetired(true);
        client.addSecurity(second);

        var cache = new SecurityCache(client);
        var lookup = cache.lookup("DE0007164600", null, null, null, () -> new Security());

        assertThat(cache.getAmbiguity(lookup).orElseThrow().candidates(), containsInAnyOrder(first, second));
    }

    @Test
    public void testThatSecurityItemOfPlaceholderCarriesCandidates()
    {
        var duplicate = new Security("Security Name", CurrencyUnit.EUR);
        duplicate.setIsin("DE0007164600");
        client.addSecurity(duplicate);

        var cache = new SecurityCache(client);
        var placeholder = cache.lookup("DE0007164600", null, null, null, () -> new Security());

        var entry = new BuySellEntry();
        entry.setSecurity(placeholder);

        List<Item> items = new ArrayList<>();
        items.add(new BuySellEntryItem(entry));

        Map<Extractor, List<Item>> extractor2items = new HashMap<>();
        extractor2items.put(new Extractor()
        {
            @Override
            public String getLabel()
            {
                return "test";
            }

            @Override
            public List<Item> extract(SecurityCache securityCache, InputFile file, List<Exception> errors)
            {
                return List.of();
            }
        }, items);

        cache.addMissingSecurityItems(extractor2items);

        assertThat(items.size(), is(2));
        var securityItem = (SecurityItem) items.get(1);
        assertThat(securityItem.getSecurity(), is(placeholder));
        assertThat(securityItem.getAmbiguity().candidates(),
                        containsInAnyOrder(client.getSecurities().get(0), duplicate));
    }

    @Test
    public void testThatTickerSymbolOnlyPlaceholderIsNotSharedByDifferentIsins()
    {
        var client = new Client();
        var allianz = new Security("Allianz SE", CurrencyUnit.EUR);
        allianz.setTickerSymbol("ALV");
        client.addSecurity(allianz);

        var cache = new SecurityCache(client);
        var autoliv = cache.lookup("US0528001094", "ALV", null, "Autoliv Inc.", () -> new Security());
        var other = cache.lookup("FR0000120073", "ALV", null, "Other", () -> new Security());

        // both may become new securities, therefore they must not be merged
        assertThat(other, not(is(autoliv)));
        assertThat(other.getIsin(), is("FR0000120073"));
        assertThat(cache.getAmbiguity(other).orElseThrow().candidates(), is(List.of(allianz)));

        // the same ISIN shares the placeholder
        assertThat(cache.lookup("US0528001094", "ALV", null, "Autoliv Inc.", () -> new Security()), is(autoliv));
    }

    @Test
    public void testThatExistingSecurityWinsOverSecurityCreatedDuringImport()
    {
        var client = new Client();
        var apple = new Security("Apple", CurrencyUnit.USD);
        apple.setIsin("US0378331005");
        client.addSecurity(apple);

        var cache = new SecurityCache(client);

        // the first document has only the WKN: a new security is created
        var created = cache.lookup(null, null, "865985", "Apple Inc.", () -> new Security());
        assertThat(cache.wasCreated(created), is(true));

        // the second document matches both, the existing security wins
        var lookup = cache.lookup("US0378331005", null, "865985", "Apple Inc.", () -> new Security());
        assertThat(lookup, is(apple));
        assertThat(cache.getAmbiguity(lookup).isPresent(), is(false));
    }

    @Test
    public void testThatRetiredSecuritiesAreNoTickerSymbolOnlyCandidatesIfActiveOnesExist()
    {
        var client = new Client();
        var active = new Security("Allianz SE", CurrencyUnit.EUR);
        active.setTickerSymbol("ALV");
        client.addSecurity(active);
        var retired = new Security("Allianz", CurrencyUnit.EUR);
        retired.setTickerSymbol("ALV.DE");
        retired.setRetired(true);
        client.addSecurity(retired);

        var cache = new SecurityCache(client);
        var lookup = cache.lookup("US0528001094", "ALV", null, "Autoliv Inc.", () -> new Security());

        assertThat(cache.getAmbiguity(lookup).orElseThrow().candidates(), is(List.of(active)));
    }

    @Test
    public void testThatEachGroupGetsSecurityItemOfPlaceholder()
    {
        var duplicate = new Security("Security Name", CurrencyUnit.EUR);
        duplicate.setIsin("DE0007164600");
        client.addSecurity(duplicate);

        var cache = new SecurityCache(client);
        var placeholder = cache.lookup("DE0007164600", null, null, null, () -> new Security());

        // documents of two banks are reviewed on two pages
        var bank1 = purchaseOf(placeholder);
        var bank2 = purchaseOf(placeholder);

        Map<Extractor, List<Item>> extractor2items = new HashMap<>();
        extractor2items.put(extractor("bank1"), bank1);
        extractor2items.put(extractor("bank2"), bank2);

        cache.addMissingSecurityItems(extractor2items);

        for (var items : List.of(bank1, bank2))
        {
            assertThat(items.size(), is(2));
            var securityItem = (SecurityItem) items.get(1);
            assertThat(securityItem.getSecurity(), is(placeholder));
            assertThat(securityItem.getAmbiguity().isNewSecurityAllowed(), is(false));
        }
    }

    private static List<Item> purchaseOf(Security security)
    {
        var entry = new BuySellEntry();
        entry.setSecurity(security);

        List<Item> items = new ArrayList<>();
        items.add(new BuySellEntryItem(entry));
        return items;
    }

    private static Extractor extractor(String label)
    {
        return new Extractor()
        {
            @Override
            public String getLabel()
            {
                return label;
            }

            @Override
            public List<Item> extract(SecurityCache securityCache, InputFile file, List<Exception> errors)
            {
                return List.of();
            }
        };
    }
}
