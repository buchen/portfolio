package name.abuchen.portfolio.datatransfer;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.Assert.assertThrows;

import org.junit.Before;
import org.junit.Test;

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
    public void testThatSecurityIsMatchedByTickerSymbolOnlyIfISINMatches()
    {
        var sanofi = new Security("Sanofi", CurrencyUnit.EUR);
        sanofi.setIsin("FR0000120578");
        sanofi.setTickerSymbol("SAN.PA");

        var localClient = new Client();
        localClient.addSecurity(sanofi);

        var cache = new SecurityCache(localClient);
        var santander = cache.lookup("ES0113900J37", "SAN.MC", null, "Banco Santander",
                        () -> new Security(null, CurrencyUnit.EUR));

        assertThat(santander, not(is(sanofi)));
        assertThat(cache.wasCreated(santander), is(true));
        assertThat(santander.getIsin(), is("ES0113900J37"));
        assertThat(sanofi.getIsin(), is("FR0000120578"));

        var santanderAgain = cache.lookup("ES0113900J37", "SAN.MC", null, "Banco Santander",
                        () -> new Security(null, CurrencyUnit.EUR));
        assertThat(santanderAgain, is(santander));
    }

    @Test
    public void testThatSecurityWithoutISINIsStillMatchedByTickerSymbol()
    {
        var sanofi = new Security("Sanofi", CurrencyUnit.EUR);
        sanofi.setTickerSymbol("SAN");

        var localClient = new Client();
        localClient.addSecurity(sanofi);

        var cache = new SecurityCache(localClient);
        var matched = cache.lookup("FR0000120578", "SAN.PA", null, "Sanofi S.A.",
                        () -> new Security(null, CurrencyUnit.EUR));

        assertThat(matched, is(sanofi));
        assertThat(cache.wasCreated(matched), is(false));

        // empty ISIN is treated identically to null
        sanofi.setIsin("");
        var cacheWithEmptyIsin = new SecurityCache(localClient);
        var matchedEmpty = cacheWithEmptyIsin.lookup("FR0000120578", "SAN.PA", null, "Sanofi S.A.",
                        () -> new Security(null, CurrencyUnit.EUR));

        assertThat(matchedEmpty, is(sanofi));
    }

    @Test
    public void testThatSecurityIsMatchedByISINWithDifferentTickerSymbol()
    {
        SecurityCache cache = new SecurityCache(client);

        Security byDifferentExchange = cache.lookup("DE0007164600", "SAP.F", null, "SAP", () -> new Security());
        assertThat(byDifferentExchange, is(client.getSecurities().get(0)));

        Security withoutTicker = cache.lookup("DE0007164600", null, null, null, () -> new Security());
        assertThat(withoutTicker, is(client.getSecurities().get(0)));
    }

    @Test
    public void testThatSecurityIsMatchedByWKNOnlyIfISINMatches()
    {
        SecurityCache cache = new SecurityCache(client);

        Security differentIsin = cache.lookup("DE000BASF111", null, "716460", "Other Security", () -> new Security());
        assertThat(differentIsin, not(is(client.getSecurities().get(0))));
        assertThat(cache.wasCreated(differentIsin), is(true));

        Security differentWknWithTicker = cache.lookup(null, "SAP.DE", "BASF11", "Other Security", () -> new Security());
        assertThat(differentWknWithTicker, not(is(client.getSecurities().get(0))));
        assertThat(cache.wasCreated(differentWknWithTicker), is(true));
    }

    @Test
    public void testThatCreatingConflictingTickerMarksTickerAsDuplicateWithinSameBatch()
    {
        var sanofi = new Security("Sanofi", CurrencyUnit.EUR);
        sanofi.setIsin("FR0000120578");
        sanofi.setTickerSymbol("SAN.PA");

        var localClient = new Client();
        localClient.addSecurity(sanofi);

        var cache = new SecurityCache(localClient);
        var santander = cache.lookup("ES0113900J37", "SAN.MC", null, "Banco Santander",
                        () -> new Security(null, CurrencyUnit.EUR));
        assertThat(santander, not(is(sanofi)));

        assertThrows(DuplicateSecurityException.class,
                        () -> cache.lookup(null, "SAN", null, "Unknown", () -> new Security(null, CurrencyUnit.EUR)));
    }

    @Test
    public void testThatThirdISINCanBeCreatedWhenTwoExistingSecuritiesShareTicker()
    {
        var sanofi = new Security("Sanofi", CurrencyUnit.EUR);
        sanofi.setIsin("FR0000120578");
        sanofi.setTickerSymbol("SAN.PA");

        var santander = new Security("Banco Santander", CurrencyUnit.EUR);
        santander.setIsin("ES0113900J37");
        santander.setTickerSymbol("SAN.MC");

        var localClient = new Client();
        localClient.addSecurity(sanofi);
        localClient.addSecurity(santander);

        var cache = new SecurityCache(localClient);
        var third = cache.lookup("US0000000001", "SAN", null, "Third Corp",
                        () -> new Security(null, CurrencyUnit.USD));

        assertThat(third, not(is(sanofi)));
        assertThat(third, not(is(santander)));
        assertThat(cache.wasCreated(third), is(true));

        assertThrows(DuplicateSecurityException.class,
                        () -> cache.lookup(null, "SAN", null, "Unknown", () -> new Security(null, CurrencyUnit.EUR)));
    }

    @Test
    public void testThatDuplicateTickerWithoutISINThrowsDuplicateSecurityException()
    {
        var manual1 = new Security("Manual One", CurrencyUnit.EUR);
        manual1.setTickerSymbol("SAN.PA");

        var manual2 = new Security("Manual Two", CurrencyUnit.EUR);
        manual2.setTickerSymbol("SAN.MC");

        var localClient = new Client();
        localClient.addSecurity(manual1);
        localClient.addSecurity(manual2);

        var cache = new SecurityCache(localClient);
        assertThrows(DuplicateSecurityException.class, () -> cache.lookup("FR0000120578", "SAN", null, "Sanofi",
                        () -> new Security(null, CurrencyUnit.EUR)));
    }

    @Test
    public void testThatDuplicateISINIsNotDisambiguatedByTickerOrWKNWithoutISIN()
    {
        var sap1 = new Security("SAP One", CurrencyUnit.EUR);
        sap1.setIsin("DE0007164600");

        var sap2 = new Security("SAP Two", CurrencyUnit.EUR);
        sap2.setIsin("DE0007164600");

        var thirdWithoutIsin = new Security("Third Missing ISIN", CurrencyUnit.EUR);
        thirdWithoutIsin.setTickerSymbol("SAP.DE");
        thirdWithoutIsin.setWkn("716460");

        var localClient = new Client();
        localClient.addSecurity(sap1);
        localClient.addSecurity(sap2);
        localClient.addSecurity(thirdWithoutIsin);

        var cache = new SecurityCache(localClient);
        assertThrows(DuplicateSecurityException.class, () -> cache.lookup("DE0007164600", "SAP.DE", null, null,
                        () -> new Security(null, CurrencyUnit.EUR)));
        assertThrows(DuplicateSecurityException.class, () -> cache.lookup("DE0007164600", null, "716460", null,
                        () -> new Security(null, CurrencyUnit.EUR)));

        thirdWithoutIsin.setIsin("");
        var cacheWithEmptyIsin = new SecurityCache(localClient);
        assertThrows(DuplicateSecurityException.class, () -> cacheWithEmptyIsin.lookup("DE0007164600", "SAP.DE",
                        "716460", null, () -> new Security(null, CurrencyUnit.EUR)));

        // When one of the ISIN duplicates itself has a unique ticker, it can disambiguate
        sap1.setTickerSymbol("SAP.DE");
        var clientWithMatchingIsinTicker = new Client();
        clientWithMatchingIsinTicker.addSecurity(sap1);
        clientWithMatchingIsinTicker.addSecurity(sap2);
        var disambiguated = new SecurityCache(clientWithMatchingIsinTicker).lookup("DE0007164600", "SAP.DE", null,
                        null, () -> new Security(null, CurrencyUnit.EUR));
        assertThat(disambiguated, is(sap1));
    }

    @Test
    public void testThatThirdISINCanBeCreatedWhenTwoExistingSecuritiesShareWKN()
    {
        var first = new Security("First", "CHF");
        first.setIsin("CH0012005267");
        first.setWkn("904278");

        var second = new Security("Second", CurrencyUnit.EUR);
        second.setIsin("FR0000120578");
        second.setWkn("904278");

        var localClient = new Client();
        localClient.addSecurity(first);
        localClient.addSecurity(second);

        var cache = new SecurityCache(localClient);
        var third = cache.lookup("US0000000001", null, "904278", "Third",
                        () -> new Security(null, CurrencyUnit.USD));

        assertThat(third, not(is(first)));
        assertThat(third, not(is(second)));
        assertThat(cache.wasCreated(third), is(true));

        assertThrows(DuplicateSecurityException.class,
                        () -> cache.lookup(null, null, "904278", "Unknown", () -> new Security(null, CurrencyUnit.EUR)));
    }

    @Test
    public void testThatISINCaseDifferenceMatchesCaseInsensitivelyViaSecondaryAttribute()
    {
        var sanofi = new Security("Sanofi", CurrencyUnit.EUR);
        sanofi.setIsin("FR0000120578");
        sanofi.setTickerSymbol("SAN.PA");
        sanofi.setWkn("920657");

        var localClient = new Client();
        localClient.addSecurity(sanofi);

        var cache = new SecurityCache(localClient);
        var matchedByTicker = cache.lookup("fr0000120578", "SAN.PA", null, "Sanofi",
                        () -> new Security(null, CurrencyUnit.EUR));
        var matchedByWkn = cache.lookup("fr0000120578", null, "920657", "Sanofi",
                        () -> new Security(null, CurrencyUnit.EUR));

        assertThat(matchedByTicker, is(sanofi));
        assertThat(matchedByWkn, is(sanofi));
        assertThat(cache.wasCreated(matchedByTicker), is(false));
    }

    @Test
    public void testThatDuplicateRetiredTickerOrWKNWithoutISINThrowsDuplicateSecurityException()
    {
        var retired1 = new Security("Retired One", CurrencyUnit.EUR);
        retired1.setIsin("FR0000120578");
        retired1.setTickerSymbol("SAN.PA");
        retired1.setWkn("904278");
        retired1.setRetired(true);

        var retired2 = new Security("Retired Two", CurrencyUnit.EUR);
        retired2.setIsin("ES0113900J37");
        retired2.setTickerSymbol("SAN.MC");
        retired2.setWkn("904278");
        retired2.setRetired(true);

        var localClient = new Client();
        localClient.addSecurity(retired1);
        localClient.addSecurity(retired2);

        var cache = new SecurityCache(localClient);
        assertThrows(DuplicateSecurityException.class,
                        () -> cache.lookup(null, "SAN", null, "Unknown", () -> new Security(null, CurrencyUnit.EUR)));
        assertThrows(DuplicateSecurityException.class, () -> cache.lookup(null, null, "904278", "Unknown",
                        () -> new Security(null, CurrencyUnit.EUR)));

        var third = cache.lookup("US0000000001", "SAN", "904278", "Third",
                        () -> new Security(null, CurrencyUnit.USD));
        assertThat(cache.wasCreated(third), is(true));
        assertThat(cache.lookup(null, "SAN", null, "Third", () -> new Security(null, CurrencyUnit.USD)), is(third));
    }

    @Test
    public void testThatThreeActiveSecuritiesSharingKeyAreMarkedDuplicateRegardlessOfOrder()
    {
        var first = new Security("Shared Name", CurrencyUnit.EUR);
        first.setIsin("FR0000120578");
        first.setTickerSymbol("SAN.PA");
        first.setWkn("904278");

        var second = new Security("Shared Name", CurrencyUnit.EUR);
        second.setIsin("ES0113900J37");
        second.setTickerSymbol("SAN.MC");
        second.setWkn("904278");

        var third = new Security("Shared Name", CurrencyUnit.USD);
        third.setIsin("US0000000001");
        third.setTickerSymbol("SAN");
        third.setWkn("904278");

        var localClient = new Client();
        localClient.addSecurity(first);
        localClient.addSecurity(second);
        localClient.addSecurity(third);

        var cache = new SecurityCache(localClient);
        assertThrows(DuplicateSecurityException.class,
                        () -> cache.lookup(null, "SAN", null, "Other", () -> new Security(null, CurrencyUnit.EUR)));
        assertThrows(DuplicateSecurityException.class, () -> cache.lookup(null, null, "904278", "Other",
                        () -> new Security(null, CurrencyUnit.EUR)));

        // Shared name with multiple active securities must not match by name
        var byName = cache.lookup("DE0000000001", "UNQ", "UNQWKN", "Shared Name",
                        () -> new Security(null, CurrencyUnit.EUR));
        assertThat(cache.wasCreated(byName), is(true));

        // Two retired + one active must still resolve to the active security regardless of order
        first.setRetired(true);
        second.setRetired(true);
        var retiredBeforeActiveClient = new Client();
        retiredBeforeActiveClient.addSecurity(first);
        retiredBeforeActiveClient.addSecurity(second);
        retiredBeforeActiveClient.addSecurity(third);

        var resolved = new SecurityCache(retiredBeforeActiveClient).lookup(null, "SAN", null, "Shared Name",
                        () -> new Security(null, CurrencyUnit.USD));
        assertThat(resolved, is(third));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testThatSecurityWithDuplicateIdentiferAreNotMatched()
    {
        Security duplicate = new Security();
        duplicate.setName("Security Name");
        duplicate.setIsin("DE0007164600");
        duplicate.setTickerSymbol("SAP.DE");
        duplicate.setWkn("716460");
        client.addSecurity(duplicate);

        SecurityCache cache = new SecurityCache(client);
        cache.lookup("DE0007164600", null, null, null, () -> new Security());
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

    @Test(expected = IllegalArgumentException.class)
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
        cache.lookup("DE0007164600", null, null, null, () -> new Security());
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
}
