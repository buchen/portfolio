package name.abuchen.portfolio.datatransfer.pdf.sutorbankgmbh;

import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.deposit;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.dividend;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.fee;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.feeRefund;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasAmount;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasCurrencyCode;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasDate;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasExDate;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasFeed;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasFeedProperty;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasFees;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasGrossValue;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasIsin;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasName;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasNote;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasShares;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasSource;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasTaxes;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasTicker;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasWkn;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.outboundDelivery;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.purchase;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.removal;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.sale;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.security;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.taxRefund;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.taxes;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.withFailureMessage;
import static name.abuchen.portfolio.datatransfer.ExtractorTestUtilities.countAccountTransactions;
import static name.abuchen.portfolio.datatransfer.ExtractorTestUtilities.countAccountTransfers;
import static name.abuchen.portfolio.datatransfer.ExtractorTestUtilities.countBuySell;
import static name.abuchen.portfolio.datatransfer.ExtractorTestUtilities.countItemsWithFailureMessage;
import static name.abuchen.portfolio.datatransfer.ExtractorTestUtilities.countSecurities;
import static name.abuchen.portfolio.datatransfer.ExtractorTestUtilities.countSkippedItems;
import static org.hamcrest.CoreMatchers.hasItem;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.collection.IsEmptyCollection.empty;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.datatransfer.actions.AssertImportActions;
import name.abuchen.portfolio.datatransfer.pdf.PDFInputFile;
import name.abuchen.portfolio.datatransfer.pdf.SutorBankGmbHPDFExtractor;
import name.abuchen.portfolio.datatransfer.pdf.TestCoinSearchProvider;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.online.SecuritySearchProvider;
import name.abuchen.portfolio.online.impl.CoinGeckoQuoteFeed;

@SuppressWarnings("nls")
public class SutorBankGmbHPDFExtractorTest
{
    SutorBankGmbHPDFExtractor extractor = new SutorBankGmbHPDFExtractor(new Client())
    {
        @Override
        protected List<SecuritySearchProvider> lookupCryptoProvider()
        {
            return TestCoinSearchProvider.cryptoProvider();
        }
    };

    @Test
    public void testWertpapierKauf01()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(1L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00B1FZS350"), hasWkn("A0LEW8"), hasTicker(null), //
                        hasName("ISHSII-DEV.MKTS PROP.YLD U.ETF REGISTERED SHS USD (DIST) O.N."), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-01-02T10:49:34"), hasShares(53.00), //
                        hasSource("Kauf01.txt"), hasNote(null), //
                        hasAmount("EUR", 1340.64), hasGrossValue("EUR", 1340.64), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testWertpapierKauf02()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf02.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(1L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00BK5BQT80"), hasWkn(null), hasTicker(null), //
                        hasName("Vanguard FTSE All-World U.ETF Re"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-06-03T09:27:01"), hasShares(29.00), //
                        hasSource("Kauf02.txt"), hasNote("Handelsreferenz: [0123456789abcdef01234567]"), //
                        hasAmount("EUR", 2083.94), hasGrossValue("EUR", 2083.94), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testWertpapierKauf03()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf03.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(1L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("DE0006069008"), hasWkn(null), hasTicker(null), //
                        hasName("FROSTA AG"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-03-01T18:23:36"), hasShares(30.00), //
                        hasSource("Kauf03.txt"), hasNote("Handelsreferenz: 603d2318e971a90019a6053b"), //
                        hasAmount("EUR", 2292.00), hasGrossValue("EUR", 2292.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testWertpapierKauf04()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf04.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(1L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("DE000CL9E825"), hasWkn(null), hasTicker(null), //
                        hasName("Leveraged Certificate auf DAX"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-06-01T20:37:32"), hasShares(300.00), //
                        hasSource("Kauf04.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 1902.40), hasGrossValue("EUR", 1901.40), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 12.51 - 11.51))));
    }

    @Test
    public void testWertpapierKauf05()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf05.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(1L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("US56035L1044"), hasWkn(null), hasTicker(null), //
                        hasName("Main Street Capital Corp."), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-06-26T21:11:58"), hasShares(5.00), //
                        hasSource("Kauf05.txt"), //
                        hasNote("Handelsreferenz: 547l78QW0n57EA12598N8822"), //
                        hasAmount("EUR", 234.22), hasGrossValue("EUR", 233.22), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 4.17 - 3.17))));
    }

    @Test
    public void testWertpapierVerkauf01()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Verkauf01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(1L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("DE000CL9E825"), hasWkn(null), hasTicker(null), //
                        hasName("Leveraged Certificate auf DAX"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-07-31T21:00:15"), hasShares(58), //
                        hasSource("Verkauf01.txt"), hasNote("Handelsreferenz: 5f245de9567c6400199b6ba9"), //
                        hasAmount("EUR", 2232.23), hasGrossValue("EUR", 2233.00), //
                        hasTaxes("EUR", 0.77), hasFees("EUR", 0.00))));
    }

    @Test
    public void testWertpapierVerkauf02()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Verkauf02.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(1L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("DE000VP63TQ3"), hasWkn(null), hasTicker(null), //
                        hasName("Discount Zertifikat auf Münchener Rückversicherungs AG"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2021-06-25"), hasShares(9), //
                        hasSource("Verkauf02.txt"), hasNote("Referenz 6709"), //
                        hasAmount("EUR", 2070.00), hasGrossValue("EUR", 2070.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testWertpapierVerkauf03()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Verkauf03.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(1L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("DE000CL9E825"), hasWkn(null), hasTicker(null), //
                        hasName("Leveraged Certificate auf DAX"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2023-06-01T21:20:42"), hasShares(300), //
                        hasSource("Verkauf03.txt"), hasNote(null), //
                        hasAmount("EUR", 1964.00), hasGrossValue("EUR", 1965.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 12.83 - 11.83))));
    }

    @Test
    public void testWertpapierVerkauf04()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Verkauf04.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(1L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("MHY6430L2029"), hasWkn(null), hasTicker(null), //
                        hasName("OceanPal Inc. Registered Shares DL -,01"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2023-06-13T11:10:52"), hasShares(0.4000), //
                        hasSource("Verkauf04.txt"), //
                        hasNote("Handelsreferenz: 11111111"), //
                        hasAmount("EUR", 1.26), hasGrossValue("EUR", 1.26), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testSammelabrechnung01()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Sammelabrechnung01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(8L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(9));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("DE000SR8YZ53"), hasWkn(null), hasTicker(null), //
                        hasName("Leveraged Certificate auf DAX / XDAX COMBI INDEX"), //
                        hasCurrencyCode("EUR"))));

        // check 1st buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-08-10T14:31:04"), hasShares(100), //
                        hasSource("Sammelabrechnung01.txt"), hasNote("Handelsreferenz: 5f313e083e83d00019d6835e"), //
                        hasAmount("EUR", 1228.00), hasGrossValue("EUR", 1228.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 2nd buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-08-10T15:48:16"), hasShares(125), //
                        hasSource("Sammelabrechnung01.txt"), hasNote("Handelsreferenz: 5f315020567c6400199c4044"), //
                        hasAmount("EUR", 1575.00), hasGrossValue("EUR", 1575.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 3rd buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-08-10T15:51:21"), hasShares(125), //
                        hasSource("Sammelabrechnung01.txt"), hasNote("Handelsreferenz: 5f3150d93e83d00019d68628"), //
                        hasAmount("EUR", 1573.75), hasGrossValue("EUR", 1573.75), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 4th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-08-10T16:51:20"), hasShares(150), //
                        hasSource("Sammelabrechnung01.txt"), hasNote("Handelsreferenz: 5f315ee83e83d00019d6885a"), //
                        hasAmount("EUR", 1830.00), hasGrossValue("EUR", 1830.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 5th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-08-10T15:33:52"), hasShares(100), //
                        hasSource("Sammelabrechnung01.txt"), hasNote("Handelsreferenz: 5f314b9f567c6400199c3fb1"), //
                        hasAmount("EUR", 1262.00), hasGrossValue("EUR", 1262.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 6th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-08-10T15:50:52"), hasShares(125), //
                        hasSource("Sammelabrechnung01.txt"), hasNote("Handelsreferenz: 5f31509a3e83d00019d6861b"), //
                        hasAmount("EUR", 1576.25), hasGrossValue("EUR", 1576.25), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 7th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-08-10T16:19:50"), hasShares(125), //
                        hasSource("Sammelabrechnung01.txt"), hasNote("Handelsreferenz: 5f3156b43e83d00019d686fa"), //
                        hasAmount("EUR", 1575.00), hasGrossValue("EUR", 1575.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 8th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-08-10T17:07:12"), hasShares(150), //
                        hasSource("Sammelabrechnung01.txt"), hasNote("Handelsreferenz: 5f3162a03e83d00019d68929"), //
                        hasAmount("EUR", 1833.00), hasGrossValue("EUR", 1833.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testSammelabrechnung02()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Sammelabrechnung02.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(2L));
        assertThat(countBuySell(results), is(2L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(4));
        new AssertImportActions().check(results, "EUR");

        // check 1st security
        assertThat(results, hasItem(security( //
                        hasIsin("DE000FE3Y020"), hasWkn(null), hasTicker(null), //
                        hasName("OE Turbo Call auf Cloudflare Inc."), //
                        hasCurrencyCode("EUR"))));

        // check 2nd security
        assertThat(results, hasItem(security( //
                        hasIsin("DE0007030009"), hasWkn(null), hasTicker(null), //
                        hasName("Rheinmetall AG"), //
                        hasCurrencyCode("EUR"))));

        // check 1st buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-11-09T11:19:32"), hasShares(64.00), //
                        hasSource("Sammelabrechnung02.txt"), //
                        hasNote("Handelsreferenz: 6af19e34775dbf47d9bf601c"), //
                        hasAmount("EUR", 510.16), hasGrossValue("EUR", 508.16), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 5.44 - 3.44))));

        // check 2nd buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-11-09T14:24:33"), hasShares(2.00), //
                        hasSource("Sammelabrechnung02.txt"), //
                        hasNote("Handelsreferenz: 6af1c991a926334bb282f233"), //
                        hasAmount("EUR", 1647.60), hasGrossValue("EUR", 1646.60), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 2.90 - 1.90))));
    }

    @Test
    public void testSammelabrechnung03()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Sammelabrechnung03.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(5L));
        assertThat(countBuySell(results), is(5L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(10));
        new AssertImportActions().check(results, "EUR");

        // check 1st security
        assertThat(results, hasItem(security( //
                        hasIsin("DE000MR3FNR4"), hasWkn(null), hasTicker(null), //
                        hasName("OE Turbo Call auf adesso SE"), //
                        hasCurrencyCode("EUR"))));

        // check 2nd security
        assertThat(results, hasItem(security( //
                        hasIsin("DE000UM1L1X3"), hasWkn(null), hasTicker(null), //
                        hasName("OE Turbo Call auf Rheinmetall AG"), //
                        hasCurrencyCode("EUR"))));

        // check 3rd security
        assertThat(results, hasItem(security( //
                        hasIsin("US81762P1021"), hasWkn(null), hasTicker(null), //
                        hasName("ServiceNow Inc."), //
                        hasCurrencyCode("EUR"))));

        // check 4th security
        assertThat(results, hasItem(security( //
                        hasIsin("DE000VY4Q9U7"), hasWkn(null), hasTicker(null), //
                        hasName("Turbo Call auf SPDR S&P Biotech ETF"), //
                        hasCurrencyCode("EUR"))));

        // check 5th security
        assertThat(results, hasItem(security( //
                        hasIsin("US02079K3059"), hasWkn(null), hasTicker(null), //
                        hasName("Alphabet Inc. Class A"), //
                        hasCurrencyCode("EUR"))));

        // check 1st buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-11-17T16:25:58"), hasShares(180.00), //
                        hasSource("Sammelabrechnung03.txt"), //
                        hasNote("Handelsreferenz: 6afc7206e7fa6ad8084bf8e4"), //
                        hasAmount("EUR", 514.80), hasGrossValue("EUR", 514.80), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 2nd buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-11-17T16:29:32"), hasShares(16.00), //
                        hasSource("Sammelabrechnung03.txt"), //
                        hasNote("Handelsreferenz: 6afc72dcfd14b856d59ee4f3"), //
                        hasAmount("EUR", 502.88), hasGrossValue("EUR", 502.88), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 3rd buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-11-17T16:41:21"), hasShares(7.00), //
                        hasSource("Sammelabrechnung03.txt"), //
                        hasNote("Handelsreferenz: 6ae894ca798ad26624f7f356"), //
                        hasAmount("EUR", 586.64), hasGrossValue("EUR", 589.54), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 2.90))));

        // check 4th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-11-17T16:47:43"), hasShares(123.00), //
                        hasSource("Sammelabrechnung03.txt"), //
                        hasNote("Handelsreferenz: 6acd07443dfe82764d870bbe"), //
                        hasAmount("EUR", 382.53), hasGrossValue("EUR", 382.53), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 5th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-11-17T16:47:59"), hasShares(3.00), //
                        hasSource("Sammelabrechnung03.txt"), //
                        hasNote("Handelsreferenz: 6ae8b424798ad26624f951e1"), //
                        hasAmount("EUR", 760.25), hasGrossValue("EUR", 761.25), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 2.90 - 1.90))));
    }

    @Test
    public void testSammelabrechnung04()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Sammelabrechnung04.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(14L));
        assertThat(countBuySell(results), is(14L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(28));
        new AssertImportActions().check(results, "EUR");

        // check 1st security
        assertThat(results, hasItem(security( //
                        hasIsin("LU0974299876"), hasWkn(null), hasTicker(null), //
                        hasName("Globant S.A."), //
                        hasCurrencyCode("EUR"))));

        // check 2nd security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00BM67HT60"), hasWkn(null), hasTicker(null), //
                        hasName("Xtrackers MSCI World Information Technology ETF (Acc)"), //
                        hasCurrencyCode("EUR"))));

        // check 3rd security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00BFMXXD54"), hasWkn(null), hasTicker(null), //
                        hasName("Vanguard S&P 500 ETF (Acc)"), //
                        hasCurrencyCode("EUR"))));

        // check 4th security
        assertThat(results, hasItem(security( //
                        hasIsin("CA4969024047"), hasWkn(null), hasTicker(null), //
                        hasName("Kinross Gold Corp."), //
                        hasCurrencyCode("EUR"))));

        // check 5th security
        assertThat(results, hasItem(security( //
                        hasIsin("JP3436100006"), hasWkn(null), hasTicker(null), //
                        hasName("SoftBank Group Corp."), //
                        hasCurrencyCode("EUR"))));

        // check 6th security
        assertThat(results, hasItem(security( //
                        hasIsin("JP3734800000"), hasWkn(null), hasTicker(null), //
                        hasName("Nidec Corp."), //
                        hasCurrencyCode("EUR"))));

        // check 7th security
        assertThat(results, hasItem(security( //
                        hasIsin("US5949724083"), hasWkn(null), hasTicker(null), //
                        hasName("Strategy Inc. Class A"), //
                        hasCurrencyCode("EUR"))));

        // check 8th security
        assertThat(results, hasItem(security( //
                        hasIsin("KYG6683N1034"), hasWkn(null), hasTicker(null), //
                        hasName("Nu Holdings Ltd."), //
                        hasCurrencyCode("EUR"))));

        // check 9th security
        assertThat(results, hasItem(security( //
                        hasIsin("PR30040P1032"), hasWkn(null), hasTicker(null), //
                        hasName("Evertec Inc."), //
                        hasCurrencyCode("EUR"))));

        // check 10th security
        assertThat(results, hasItem(security( //
                        hasIsin("JP3732000009"), hasWkn(null), hasTicker(null), //
                        hasName("Softbank Corp."), //
                        hasCurrencyCode("EUR"))));

        // check 11th security
        assertThat(results, hasItem(security( //
                        hasIsin("LU0322252924"), hasWkn(null), hasTicker(null), //
                        hasName("Xtrackers FTSE Vietnam Swap ETF (Acc)"), //
                        hasCurrencyCode("EUR"))));

        // check 12th security
        assertThat(results, hasItem(security( //
                        hasIsin("NL0012969182"), hasWkn(null), hasTicker(null), //
                        hasName("Adyen N.V."), //
                        hasCurrencyCode("EUR"))));

        // check 13th security
        assertThat(results, hasItem(security( //
                        hasIsin("US29275Y1029"), hasWkn(null), hasTicker(null), //
                        hasName("EnerSys"), //
                        hasCurrencyCode("EUR"))));

        // check 14th security
        assertThat(results, hasItem(security( //
                        hasIsin("DE000A0D9PT0"), hasWkn(null), hasTicker(null), //
                        hasName("MTU Aero Engines AG"), //
                        hasCurrencyCode("EUR"))));

        // check 1st buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-11-30T21:32:23"), hasShares(18.00), //
                        hasSource("Sammelabrechnung04.txt"), //
                        hasNote("Handelsreferenz: 6b0ddd57b7a30b745ef4483c"), //
                        hasAmount("EUR", 846.46), hasGrossValue("EUR", 845.46), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 2.90 - 1.90))));

        // check 2nd buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-12-01T16:20:08"), hasShares(0.851), //
                        hasSource("Sammelabrechnung04.txt"), //
                        hasNote("Handelsreferenz: 6b0ed710b0d613c3e2838d4c"), //
                        hasAmount("EUR", 99.99), hasGrossValue("EUR", 99.99), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 3rd buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-12-01T16:23:32"), hasShares(0.7613), //
                        hasSource("Sammelabrechnung04.txt"), //
                        hasNote("Handelsreferenz: 6b0ed70559a4d99820c09817"), //
                        hasAmount("EUR", 99.99), hasGrossValue("EUR", 99.99), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 4th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-11-30T20:13:16"), hasShares(23.00), //
                        hasSource("Sammelabrechnung04.txt"), //
                        hasNote("Handelsreferenz: 6b0dcaccb7a30b745ef3bb85"), //
                        hasAmount("EUR", 412.43), hasGrossValue("EUR", 413.43), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 1.00))));

        // check 5th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-11-30T20:53:22"), hasShares(27.00), //
                        hasSource("Sammelabrechnung04.txt"), //
                        hasNote("Handelsreferenz: 6b0dd431b7a30b745ef3f835"), //
                        hasAmount("EUR", 479.65), hasGrossValue("EUR", 480.65), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 1.00))));

        // check 6th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-11-30T21:12:15"), hasShares(70.00), //
                        hasSource("Sammelabrechnung04.txt"), //
                        hasNote("Handelsreferenz: 6b0dd89edd0173ecd6e3a043"), //
                        hasAmount("EUR", 649.23), hasGrossValue("EUR", 650.23), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 2.90 - 1.90))));

        // check 7th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-11-30T21:17:07"), hasShares(6.00), //
                        hasSource("Sammelabrechnung04.txt"), //
                        hasNote("Handelsreferenz: 6b0dd9c367753b80bb56a103"), //
                        hasAmount("EUR", 429.10), hasGrossValue("EUR", 432.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 2.90))));

        // check 8th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-11-30T21:25:18"), hasShares(42.00), //
                        hasSource("Sammelabrechnung04.txt"), //
                        hasNote("Handelsreferenz: 6b0ddbaeb7a30b745ef43d13"), //
                        hasAmount("EUR", 497.33), hasGrossValue("EUR", 498.33), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 1.00))));

        // check 9th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-11-30T21:26:58"), hasShares(20.00), //
                        hasSource("Sammelabrechnung04.txt"), //
                        hasNote("Handelsreferenz: 6b0ddc125aa33c80b063157e"), //
                        hasAmount("EUR", 581.10), hasGrossValue("EUR", 584.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 2.90))));

        // check 10th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-11-30T21:49:50"), hasShares(1000.00), //
                        hasSource("Sammelabrechnung04.txt"), //
                        hasNote("Handelsreferenz: 6b0de16e67753b80bb56ccd6"), //
                        hasAmount("EUR", 1327.00), hasGrossValue("EUR", 1328.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 2.90 - 1.90))));

        // check 11th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-12-01T09:42:37"), hasShares(80.00), //
                        hasSource("Sammelabrechnung04.txt"), //
                        hasNote("Handelsreferenz: 6b0e887df8f3419dd4fb49c8"), //
                        hasAmount("EUR", 2733.79), hasGrossValue("EUR", 2734.80), //
                        hasTaxes("EUR", 0.01), hasFees("EUR", 2.90 - 1.90))));

        // check 12th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-12-01T10:10:11"), hasShares(1.00), //
                        hasSource("Sammelabrechnung04.txt"), //
                        hasNote("Handelsreferenz: 6b0e8ef373b8abee5f7fe24d"), //
                        hasAmount("EUR", 854.80), hasGrossValue("EUR", 855.80), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 2.90 - 1.90))));

        // check 13th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-12-01T11:28:01"), hasShares(4.00), //
                        hasSource("Sammelabrechnung04.txt"), //
                        hasNote("Handelsreferenz: 6b0ea1311d55b5ec93fd68d7"), //
                        hasAmount("EUR", 483.00), hasGrossValue("EUR", 484.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 1.00))));

        // check 14th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-12-01T11:38:35"), hasShares(4.00), //
                        hasSource("Sammelabrechnung04.txt"), //
                        hasNote("Handelsreferenz: 6b0ea3ab73b8abee5f806da4"), //
                        hasAmount("EUR", 1365.00), hasGrossValue("EUR", 1366.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 2.90 - 1.90))));
    }

    @Test
    public void testDividende01()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("US4878361082"), hasWkn(null), hasTicker(null), //
                        hasName("Kellogg Co."), //
                        hasCurrencyCode("EUR"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2021-03-15T00:00"), hasExDate("2021-03-01T00:00"), //
                        hasShares(30.00), //
                        hasSource("Dividende01.txt"), //
                        hasNote("Vierteljährlich"), //
                        hasAmount("EUR", 12.15), hasGrossValue("EUR", 14.29), //
                        hasTaxes("EUR", 2.14), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende02()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende02.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("US92936U1097"), hasWkn(null), hasTicker(null), //
                        hasName("W.P. Carey Inc."), //
                        hasCurrencyCode("EUR"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2021-04-15T00:00"), hasExDate("2021-03-30T00:00"), //
                        hasShares(20.00), //
                        hasSource("Dividende02.txt"), //
                        hasNote("Vierteljährlich"), //
                        hasAmount("EUR", 13.00), hasGrossValue("EUR", 17.46), //
                        hasTaxes("EUR", 4.46), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende03()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende03.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("GB0007188757"), hasWkn(null), hasTicker(null), //
                        hasName("Rio Tinto PLC"), //
                        hasCurrencyCode("EUR"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2021-09-23T00:00"), hasExDate("2021-08-12T00:00"), //
                        hasShares(30.00), //
                        hasSource("Dividende03.txt"), //
                        hasNote("Interim"), //
                        hasAmount("EUR", 141.33), hasGrossValue("EUR", 141.33), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende04()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende04.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("US6516391066"), hasWkn(null), hasTicker(null), //
                        hasName("Newmont Corp."), //
                        hasCurrencyCode("EUR"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2021-09-23T00:00"), hasExDate("2021-09-08T00:00"), //
                        hasShares(40.00), //
                        hasSource("Dividende04.txt"), //
                        hasNote("Vierteljährlich"), //
                        hasAmount("EUR", 15.90), hasGrossValue("EUR", 18.71), //
                        hasTaxes("EUR", 2.81), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende05()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende05.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("US00206R1023"), hasWkn(null), hasTicker(null), //
                        hasName("AT & T Inc."), //
                        hasCurrencyCode("EUR"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2021-11-01T00:00"), hasExDate("2021-10-07T00:00"), //
                        hasShares(31.00), //
                        hasSource("Dividende05.txt"), //
                        hasNote("Vierteljährlich"), //
                        hasAmount("EUR", 10.34), hasGrossValue("EUR", 13.88), //
                        hasTaxes("EUR", (2.08 + 1.39 + 0.07)), hasFees("EUR", 0.00))));
    }

    @Test
    public void testVorabpauschale01()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Vorabpauschale01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00B4L5Y983"), hasWkn(null), hasTicker(null), //
                        hasName("iShares MSCI World (Acc)"), //
                        hasCurrencyCode("EUR"))));

        // check taxes transaction
        assertThat(results, hasItem(taxes( //
                        hasDate("2024-01-02T00:00"), hasShares(150), //
                        hasSource("Vorabpauschale01.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 34.25), hasGrossValue("EUR", 34.25), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testVorabpauschale02()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Vorabpauschale02.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE000BI8OT95"), hasWkn(null), hasTicker(null), //
                        hasName("Amundi MSCI World UCITS ETF acc"), //
                        hasCurrencyCode("EUR"))));

        // check taxes transaction
        assertThat(results, hasItem(taxes( //
                        hasDate("2026-01-02T00:00"), hasShares(22.00), //
                        hasSource("Vorabpauschale02.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 8.65), hasGrossValue("EUR", 8.65), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testSteuerausgleich01()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Steuerausgleich01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(1));
        new AssertImportActions().check(results, "EUR");

        // check tax refund transaction
        assertThat(results, hasItem(taxRefund( //
                        hasDate("2026-01-19T00:00"), hasShares(0.00), //
                        hasSource("Steuerausgleich01.txt"), //
                        hasNote("Steuerausgleich nach §43a EstG"), //
                        hasAmount("EUR", 8.65), hasGrossValue("EUR", 8.65), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testKapitalveraenderung01()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kapitalveraenderung01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(1L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("US69181V1070"), hasWkn(null), hasTicker(null), //
                        hasName("OXFORD SQUARE CAP. DL-,01"), //
                        hasCurrencyCode("EUR"))));

        // check unsupported transaction
        assertThat(results, hasItem(withFailureMessage( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        outboundDelivery( //
                                        hasDate("2023-05-25T00:00"), hasShares(500.00), //
                                        hasSource("Kapitalveraenderung01.txt"), //
                                        hasNote("Verhältnis Neu/ Alt 1 : 3,00"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testUebernahme01()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Uebernahme01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(1L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("US03990B1017"), hasWkn(null), hasTicker(null), //
                        hasName("Ares Management Corp."), //
                        hasCurrencyCode("EUR"))));

        // check unsupported transaction
        assertThat(results, hasItem(withFailureMessage( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        outboundDelivery( //
                                        hasDate("2023-12-14T00:00"), hasShares(50.00), //
                                        hasSource("Uebernahme01.txt"), //
                                        hasNote("Verhältnis Neu/ Alt 1,00 : 1,00"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testDepotauszug01()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Depotauszug01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(3L));
        assertThat(countBuySell(results), is(5L));
        assertThat(countAccountTransactions(results), is(5L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(13));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("iShares Core MSCI Emerging Markets"), //
                        hasCurrencyCode("EUR"))));

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("Lyxor Core Stoxx Europe 600 acc"), //
                        hasCurrencyCode("EUR"))));

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("Dimensional European Value Fund"), //
                        hasCurrencyCode("EUR"))));

        // check 1st buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2019-07-04"), hasShares(0.3308), //
                        hasSource("Depotauszug01.txt"), hasNote(null), //
                        hasAmount("EUR", 8.35), hasGrossValue("EUR", 8.35), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 2nd buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2019-07-03"), hasShares(1.5264), //
                        hasSource("Depotauszug01.txt"), hasNote(null), //
                        hasAmount("EUR", 242.09), hasGrossValue("EUR", 242.09), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 3rd buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2019-07-05"), hasShares(0.0387), //
                        hasSource("Depotauszug01.txt"), hasNote("Gebührentilgung"), //
                        hasAmount("EUR", 0.98), hasGrossValue("EUR", 0.98), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 4th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2019-07-06"), hasShares(0.0299), //
                        hasSource("Depotauszug01.txt"), hasNote("Gebührentilgung"), //
                        hasAmount("EUR", 4.78), hasGrossValue("EUR", 4.78), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 5th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2019-07-02"), hasShares(6.2631), //
                        hasSource("Depotauszug01.txt"), hasNote(null), //
                        hasAmount("EUR", 75.22), hasGrossValue("EUR", 75.22), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 1st deposit transaction
        assertThat(results, hasItem(deposit(hasDate("2019-02-01"), hasAmount("EUR", 160.42), //
                        hasSource("Depotauszug01.txt"), hasNote("automatischer Lastschrifteinzug"))));

        // check 2nd deposit transaction
        assertThat(results, hasItem(deposit(hasDate("2019-02-01"), hasAmount("EUR", 222.00), //
                        hasSource("Depotauszug01.txt"), hasNote("Zulage 2018"))));

        // check 1st fee transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2019-07-10"), //
                        hasSource("Depotauszug01.txt"), //
                        hasNote("Verwaltungsgebühr/Vertriebskosten"), //
                        hasAmount("EUR", 19.83), hasGrossValue("EUR", 19.83), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 2nd fee transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2019-01-10"), //
                        hasSource("Depotauszug01.txt"), //
                        hasNote("Verwaltgebühr/Vertriebskosten"), //
                        hasAmount("EUR", 2.12), hasGrossValue("EUR", 2.12), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 3rd fee transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2019-01-10"), //
                        hasSource("Depotauszug01.txt"), //
                        hasNote("Kontoführungs-u.Depotgebühren"), //
                        hasAmount("EUR", 13.50), hasGrossValue("EUR", 13.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDepotauszug02()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Depotauszug02.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(4L));
        assertThat(countBuySell(results), is(5L));
        assertThat(countAccountTransactions(results), is(3L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(12));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00BH04GL39"), hasWkn(null), hasTicker(null), //
                        hasName("Vanguard EUR Eurozone Gov Bond ETF"), //
                        hasCurrencyCode("EUR"))));

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("LU1681041627"), hasWkn(null), hasTicker(null), //
                        hasName("Amundi Solution MSCI Europe Min Vol"), //
                        hasCurrencyCode("EUR"))));

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00B8KGV557"), hasWkn(null), hasTicker(null), //
                        hasName("iShares Edge MSCI EM Min Vol ETF"), //
                        hasCurrencyCode("EUR"))));

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00BL25JN58"), hasWkn(null), hasTicker(null), //
                        hasName("Xtrackers MSCI World Min Vol ETF"), //
                        hasCurrencyCode("EUR"))));

        // check 1st buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-01T12:46"), hasShares(26.7524), //
                        hasSource("Depotauszug02.txt"), hasNote(null), //
                        hasAmount("EUR", 719.05), hasGrossValue("EUR", 719.05), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 2nd buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-01T12:53"), hasShares(1.4517), //
                        hasSource("Depotauszug02.txt"), hasNote(null), //
                        hasAmount("EUR", 145.32), hasGrossValue("EUR", 145.32), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 3rd buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-01T12:56"), hasShares(1.9784), //
                        hasSource("Depotauszug02.txt"), hasNote(null), //
                        hasAmount("EUR", 48.44), hasGrossValue("EUR", 48.44), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 4th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-07-01T13:20"), hasShares(34.7017), //
                        hasSource("Depotauszug02.txt"), hasNote(null), //
                        hasAmount("EUR", 1000.97), hasGrossValue("EUR", 1000.97), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 5th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-02T15:20"), hasShares(25.3618), //
                        hasSource("Depotauszug02.txt"), hasNote(null), //
                        hasAmount("EUR", 683.50), hasGrossValue("EUR", 683.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 1st deposit transaction
        assertThat(results, hasItem(deposit(hasDate("2020-03-02"), hasAmount("EUR", 175.00), //
                        hasSource("Depotauszug02.txt"), hasNote("automatischer Lastschrifteinzug"))));

        // check 1st fee transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2020-06-11"), //
                        hasSource("Depotauszug02.txt"), //
                        hasNote("Kontoführungs-u.Depotgebühren"), //
                        hasAmount("EUR", 18.00), hasGrossValue("EUR", 18.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 2nd fee transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2020-01-08"), //
                        hasSource("Depotauszug02.txt"), //
                        hasNote("Verwaltgebühr/Vertriebskosten"), //
                        hasAmount("EUR", 0.92), hasGrossValue("EUR", 0.92), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDepotauszug03()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Depotauszug03.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(5L));
        assertThat(countBuySell(results), is(58L));
        assertThat(countAccountTransactions(results), is(7L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(70));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("LU0925589839"), hasWkn(null), hasTicker(null), //
                        hasName("Xtr II iBoxx Euroz Gov Bd 1-3 ETF"), //
                        hasCurrencyCode("EUR"))));

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("LU1681041627"), hasWkn(null), hasTicker(null), //
                        hasName("Amundi Solution MSCI Europe Min Vol"), //
                        hasCurrencyCode("EUR"))));

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00B8KGV557"), hasWkn(null), hasTicker(null), //
                        hasName("iShares Edge MSCI EM Min Vol ETF"), //
                        hasCurrencyCode("EUR"))));

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00BL25JN58"), hasWkn(null), hasTicker(null), //
                        hasName("Xtrackers MSCI World Min Vol ETF"), //
                        hasCurrencyCode("EUR"))));

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("LU0290357846"), hasWkn(null), hasTicker(null), //
                        hasName("Xtr II iBoxx Euroz Gov Bd 25+ ETF"), //
                        hasCurrencyCode("EUR"))));

        // check 1st buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-10-01T14:14"), hasShares(0.0405), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 5.83), hasGrossValue("EUR", 5.83), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 2nd buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-10-01T14:19"), hasShares(0.0014), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.14), hasGrossValue("EUR", 0.14), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 3rd buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-10-01T14:24"), hasShares(0.0012), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.03), hasGrossValue("EUR", 0.03), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 4th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-10-01T14:29"), hasShares(0.0347), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 1.01), hasGrossValue("EUR", 1.01), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 5th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-02T15:50"), hasShares(0.0272), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 3.92), hasGrossValue("EUR", 3.92), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 6th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-02T15:53"), hasShares(0.0490), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 4.82), hasGrossValue("EUR", 4.82), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 7th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-02T15:56"), hasShares(0.0076), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.19), hasGrossValue("EUR", 0.19), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 8th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-02T15:58"), hasShares(0.1492), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 4.29), hasGrossValue("EUR", 4.29), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 9th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-04T13:30"), hasShares(0.1962), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 28.33), hasGrossValue("EUR", 28.33), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 10th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-04T13:34"), hasShares(0.0281), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 2.84), hasGrossValue("EUR", 2.84), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 11th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-04T13:36"), hasShares(0.0122), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.31), hasGrossValue("EUR", 0.31), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 12th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-04T13:42"), hasShares(0.1058), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 3.09), hasGrossValue("EUR", 3.09), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 13th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-10T16:54"), hasShares(29.2219), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 4217.89), hasGrossValue("EUR", 4217.89), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 14th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-10T17:05"), hasShares(2.7701), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 1308.16), hasGrossValue("EUR", 1308.16), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 15th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-10T17:10"), hasShares(0.0437), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 4.58), hasGrossValue("EUR", 4.58), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 16th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-10T17:16"), hasShares(0.0470), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 1.22), hasGrossValue("EUR", 1.22), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 17th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-10T17:20"), hasShares(0.1881), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 5.61), hasGrossValue("EUR", 5.61), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 18th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-11T12:50"), hasShares(29.2750), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 4227.89), hasGrossValue("EUR", 4227.89), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 19th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-11T13:01"), hasShares(2.7541), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 1308.59), hasGrossValue("EUR", 1308.59), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 20th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-11T13:08"), hasShares(0.0133), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 1.41), hasGrossValue("EUR", 1.41), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 21th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-11T13:12"), hasShares(0.0076), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.20), hasGrossValue("EUR", 0.20), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 22th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-11T13:17"), hasShares(0.0999), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 3.02), hasGrossValue("EUR", 3.02), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 23th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-12T16:43"), hasShares(29.2993), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 4231.40), hasGrossValue("EUR", 4231.40), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 24th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-12T16:53"), hasShares(4.9197), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 2360.50), hasGrossValue("EUR", 2360.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 25th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-12T16:56"), hasShares(0.0001), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.01), hasGrossValue("EUR", 0.01), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 26th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-12T16:59"), hasShares(0.0023), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.06), hasGrossValue("EUR", 0.06), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 27th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-12T17:01"), hasShares(0.0090), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.27), hasGrossValue("EUR", 0.27), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 28th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-13T13:35"), hasShares(4.8888), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 2363.26), hasGrossValue("EUR", 2363.26), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 29th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-13T13:44"), hasShares(0.0021), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.22), hasGrossValue("EUR", 0.22), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 30th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-13T13:46"), hasShares(0.0023), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.06), hasGrossValue("EUR", 0.06), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 31th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-13T13:54"), hasShares(0.0184), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.55), hasGrossValue("EUR", 0.55), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 32th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-16T13:43"), hasShares(4.9354), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 2372.02), hasGrossValue("EUR", 2372.02), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 33th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-16T13:50"), hasShares(0.0023), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.24), hasGrossValue("EUR", 0.24), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 34th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-16T13:56"), hasShares(0.0026), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.07), hasGrossValue("EUR", 0.07), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 35th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-11-16T14:08"), hasShares(0.0007), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.02), hasGrossValue("EUR", 0.02), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 36th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-17T14:47"), hasShares(4.8809), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 2372.62), hasGrossValue("EUR", 2372.62), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 37th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-17T14:53"), hasShares(0.0054), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.57), hasGrossValue("EUR", 0.57), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 38th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-17T14:55"), hasShares(0.0088), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.23), hasGrossValue("EUR", 0.23), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 39th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-17T14:59"), hasShares(0.0420), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 1.26), hasGrossValue("EUR", 1.26), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 40th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-18T12:55"), hasShares(1.2364), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 602.49), hasGrossValue("EUR", 602.49), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 41th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-18T12:58"), hasShares(0.0015), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.04), hasGrossValue("EUR", 0.04), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 42th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-18T13:06"), hasShares(0.0044), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.47), hasGrossValue("EUR", 0.47), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 43th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-18T13:11"), hasShares(0.0601), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 1.81), hasGrossValue("EUR", 1.81), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 44th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-26T13:34"), hasShares(0.0633), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 30.87), hasGrossValue("EUR", 30.87), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 45th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-26T13:44"), hasShares(0.0092), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.96), hasGrossValue("EUR", 0.96), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 46th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-11-26T13:53"), hasShares(0.0922), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 2.74), hasGrossValue("EUR", 2.74), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 47th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-12-01T15:07"), hasShares(0.0137), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 6.62), hasGrossValue("EUR", 6.62), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 48th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-12-01T15:20"), hasShares(0.0087), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.91), hasGrossValue("EUR", 0.91), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 49th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-12-01T15:24"), hasShares(0.0027), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.07), hasGrossValue("EUR", 0.07), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 50th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-12-01T15:30"), hasShares(0.0264), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.78), hasGrossValue("EUR", 0.78), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 51th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-12-04T13:41"), hasShares(0.0132), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 1.37), hasGrossValue("EUR", 1.37), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 52th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-12-04T13:49"), hasShares(0.0004), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.01), hasGrossValue("EUR", 0.01), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 53th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-12-04T13:55"), hasShares(0.1367), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 3.99), hasGrossValue("EUR", 3.99), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 54th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-12-04T14:04"), hasShares(0.0819), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 39.74), hasGrossValue("EUR", 39.74), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 55th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-12-16T13:21"), hasShares(0.0061), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.16), hasGrossValue("EUR", 0.16), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 56th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-12-16T13:29"), hasShares(0.0375), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 18.25), hasGrossValue("EUR", 18.25), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 57th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-12-16T13:33"), hasShares(0.0030), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.31), hasGrossValue("EUR", 0.31), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 58th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-12-16T13:36"), hasShares(0.0136), //
                        hasSource("Depotauszug03.txt"), hasNote(null), //
                        hasAmount("EUR", 0.40), hasGrossValue("EUR", 0.40), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 1st deposit transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-01"), hasAmount("EUR", 5.00), //
                        hasSource("Depotauszug03.txt"), hasNote("automatischer Lastschrifteinzug"))));

        // check 2nd deposit transaction
        assertThat(results, hasItem(deposit(hasDate("2020-11-02"), hasAmount("EUR", 5.00), //
                        hasSource("Depotauszug03.txt"), hasNote("automatischer Lastschrifteinzug"))));

        // check 3rd deposit transaction
        assertThat(results, hasItem(deposit(hasDate("2020-12-01"), hasAmount("EUR", 5.00), //
                        hasSource("Depotauszug03.txt"), hasNote("automatischer Lastschrifteinzug"))));

        // check 1th fee transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2020-11-04"), //
                        hasSource("Depotauszug03.txt"), //
                        hasNote("Verwaltungsgebühr/Vertriebskosten"), //
                        hasAmount("EUR", 34.57), hasGrossValue("EUR", 34.57), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 1st fee refund (Storno) transaction
        assertThat(results, hasItem(feeRefund( //
                        hasDate("2020-11-25"), //
                        hasSource("Depotauszug03.txt"), //
                        hasNote("Storno Verwaltungsgebühr/Vertriebskosten vom 04.11.2020"), //
                        hasAmount("EUR", 34.57), hasGrossValue("EUR", 34.57), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 2nd fee transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2020-12-03"), //
                        hasSource("Depotauszug03.txt"), //
                        hasNote("Verwaltungsgebühr/Vertriebskosten"), //
                        hasAmount("EUR", 34.39), hasGrossValue("EUR", 34.39), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 3nd fee transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2020-12-16"), //
                        hasSource("Depotauszug03.txt"), //
                        hasNote("Kontoführungs-u.Depotgebühren"), //
                        hasAmount("EUR", 18.00), hasGrossValue("EUR", 18.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDepotauszug04()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Depotauszug04.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(3L));
        assertThat(countBuySell(results), is(12L));
        assertThat(countAccountTransactions(results), is(7L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(3L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(22));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00BZ02LR44"), hasWkn(null), hasTicker(null), //
                        hasName("Xtr. (IE)-MSCI World ESG 1C"), //
                        hasCurrencyCode("EUR"))));

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00B52VJ196"), hasWkn(null), hasTicker(null), //
                        hasName("iShares MSCI Europe SRI UCITS acc"), //
                        hasCurrencyCode("EUR"))));

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00BYVJRP78"), hasWkn(null), hasTicker(null), //
                        hasName("iShares Sustainable MSCI EM SRI acc"), //
                        hasCurrencyCode("EUR"))));

        // check 1st buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-04-01T12:05"), hasShares(6.0208), //
                        hasSource("Depotauszug04.txt"), hasNote(null), //
                        hasAmount("EUR", 156.00), hasGrossValue("EUR", 156.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 2nd buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-04-01T12:16"), hasShares(0.9470), //
                        hasSource("Depotauszug04.txt"), hasNote(null), //
                        hasAmount("EUR", 52.00), hasGrossValue("EUR", 52.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 3rd buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-04-01T12:45"), hasShares(7.1448), //
                        hasSource("Depotauszug04.txt"), hasNote(null), //
                        hasAmount("EUR", 52.00), hasGrossValue("EUR", 52.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 4rd buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-04-12T12:08"), hasShares(0.0994), //
                        hasSource("Depotauszug04.txt"), hasNote(null), //
                        hasAmount("EUR", 5.54), hasGrossValue("EUR", 5.54), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 5th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-04-12T12:59"), hasShares(5.8650), //
                        hasSource("Depotauszug04.txt"), hasNote(null), //
                        hasAmount("EUR", 41.46), hasGrossValue("EUR", 41.46), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 6th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2021-04-12T13:18"), hasShares(1.7870), //
                        hasSource("Depotauszug04.txt"), hasNote(null), //
                        hasAmount("EUR", 47.00), hasGrossValue("EUR", 47.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 7th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-05-10T10:50"), hasShares(0.7947), //
                        hasSource("Depotauszug04.txt"), hasNote(null), //
                        hasAmount("EUR", 21.04), hasGrossValue("EUR", 21.04), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 8th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-05-10T11:31"), hasShares(1.0382), //
                        hasSource("Depotauszug04.txt"), hasNote(null), //
                        hasAmount("EUR", 7.48), hasGrossValue("EUR", 7.48), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 9th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2021-05-10T11:42"), hasShares(0.5025), //
                        hasSource("Depotauszug04.txt"), hasNote(null), //
                        hasAmount("EUR", 28.52), hasGrossValue("EUR", 28.52), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 10th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2021-05-13T08:00"), hasShares(0.4634), //
                        hasSource("Depotauszug04.txt"), hasNote(null), //
                        hasAmount("EUR", 11.82), hasGrossValue("EUR", 11.82), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 11th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2021-05-13T08:00"), hasShares(0.3840), //
                        hasSource("Depotauszug04.txt"), hasNote(null), //
                        hasAmount("EUR", 21.39), hasGrossValue("EUR", 21.39), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 12th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2021-05-13T08:26"), hasShares(1.7624), //
                        hasSource("Depotauszug04.txt"), hasNote(null), //
                        hasAmount("EUR", 12.11), hasGrossValue("EUR", 12.11), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 1st deposit transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-01"), hasAmount("EUR", 260.00), //
                        hasSource("Depotauszug04.txt"), hasNote("automatischer Lastschrifteinzug"))));

        // check 1th fee transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2021-05-17"), //
                        hasSource("Depotauszug04.txt"), //
                        hasNote("Depot- u. Verwaltgebühr"), //
                        hasAmount("EUR", 6.55), hasGrossValue("EUR", 6.55), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 2nd fee transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2021-05-17"), //
                        hasSource("Depotauszug04.txt"), //
                        hasNote("Kontoführungsgebühr"), //
                        hasAmount("EUR", 15.00), hasGrossValue("EUR", 15.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 3rd fee transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2021-06-15"), //
                        hasSource("Depotauszug04.txt"), //
                        hasNote("Umbuchung Geld"), //
                        hasAmount("EUR", 23.77), hasGrossValue("EUR", 23.77), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check unsupported transaction
        assertThat(results, hasItem(withFailureMessage( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        outboundDelivery( //
                                        hasDate("2021-06-01T00:00"), hasShares(241), //
                                        hasSource("Depotauszug04.txt"), //
                                        hasNote("Übertrag"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));

        // check unsupported transaction
        assertThat(results, hasItem(withFailureMessage( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        outboundDelivery( //
                                        hasDate("2021-06-01T00:00"), hasShares(37), //
                                        hasSource("Depotauszug04.txt"), //
                                        hasNote("Übertrag"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));

        // check unsupported transaction
        assertThat(results, hasItem(withFailureMessage( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        outboundDelivery( //
                                        hasDate("2021-06-01T00:00"), hasShares(295), //
                                        hasSource("Depotauszug04.txt"), //
                                        hasNote("Übertrag"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testDepotauszug05()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Depotauszug05.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(4L));
        assertThat(countBuySell(results), is(51L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(1L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(55));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00BH04GL39"), hasWkn(null), hasTicker(null), //
                        hasName("Vanguard EUR Eurozone Gov Bond ETF"), //
                        hasCurrencyCode("EUR"))));

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("LU1681041627"), hasWkn(null), hasTicker(null), //
                        hasName("Amundi Solution MSCI Europe Min Vol"), //
                        hasCurrencyCode("EUR"))));

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00B8KGV557"), hasWkn(null), hasTicker(null), //
                        hasName("iShares Edge MSCI EM Min Vol ETF"), //
                        hasCurrencyCode("EUR"))));

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00BL25JN58"), hasWkn(null), hasTicker(null), //
                        hasName("Xtrackers MSCI World Min Vol ETF"), //
                        hasCurrencyCode("EUR"))));

        // check 1st cancellation (Storno) transaction
        assertThat(results, hasItem(withFailureMessage( //
                        Messages.MsgErrorTransactionOrderCancellationUnsupported, //
                        purchase( //
                                        hasDate("2020-06-22T13:31"), hasShares(3.9988), //
                                        hasSource("Depotauszug05.txt"), hasNote(null), //
                                        hasAmount("EUR", 130.57), hasGrossValue("EUR", 130.57), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));

        // check 1st buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-01T12:46"), hasShares(26.7524), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 719.05), hasGrossValue("EUR", 719.05), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 2nd buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-01T12:53"), hasShares(1.4517), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 145.32), hasGrossValue("EUR", 145.32), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 3rd buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-01T12:56"), hasShares(1.9784), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 48.44), hasGrossValue("EUR", 48.44), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 4th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-07-01T13:20"), hasShares(34.7017), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 1000.97), hasGrossValue("EUR", 1000.97), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 5th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-02T15:20"), hasShares(25.3618), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 683.50), hasGrossValue("EUR", 683.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 6th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-02T15:24"), hasShares(1.5282), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 155.66), hasGrossValue("EUR", 155.66), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 7th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-02T15:36"), hasShares(2.0802), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 51.89), hasGrossValue("EUR", 51.89), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 8th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-02T15:38"), hasShares(0.7334), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 21.47), hasGrossValue("EUR", 21.47), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 9th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-03T13:43"), hasShares(24.2090), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 653.40), hasGrossValue("EUR", 653.40), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 10th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-03T13:45"), hasShares(1.6319), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 165.93), hasGrossValue("EUR", 165.93), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 11th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-03T13:48"), hasShares(2.2017), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 55.24), hasGrossValue("EUR", 55.24), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 12th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-03T13:50"), hasShares(1.3694), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 39.89), hasGrossValue("EUR", 39.89), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 13th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-06T14:15"), hasShares(4.2697), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 115.11), hasGrossValue("EUR", 115.11), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 14th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-06T14:19"), hasShares(3.3863), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 346.82), hasGrossValue("EUR", 346.82), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 15th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-06T14:21"), hasShares(4.5074), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 115.03), hasGrossValue("EUR", 115.03), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 16th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-06T14:24"), hasShares(13.1368), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 385.17), hasGrossValue("EUR", 385.17), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 17th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-07T15:51"), hasShares(29.6770), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 801.28), hasGrossValue("EUR", 801.28), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 18th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-07T15:59"), hasShares(0.8213), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 83.69), hasGrossValue("EUR", 83.69), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 19th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-07T16:11"), hasShares(1.0785), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 27.49), hasGrossValue("EUR", 27.49), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 20th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-07-07T18:47"), hasShares(12.0853), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 351.56), hasGrossValue("EUR", 351.56), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 21th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-08T14:37"), hasShares(29.0525), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 786.16), hasGrossValue("EUR", 786.16), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 22th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-08T14:44"), hasShares(0.8713), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 88.84), hasGrossValue("EUR", 88.84), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 23th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-08T14:49"), hasShares(1.1278), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 28.72), hasGrossValue("EUR", 28.72), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 24th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-08T14:58"), hasShares(0.3485), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 10.12), hasGrossValue("EUR", 10.12), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 25th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-09T13:24"), hasShares(26.7793), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 724.30), hasGrossValue("EUR", 724.30), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 26th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-09T13:30"), hasShares(1.0562), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 107.58), hasGrossValue("EUR", 107.58), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 27th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-09T13:34"), hasShares(1.3355), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 34.17), hasGrossValue("EUR", 34.17), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 28th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-09T13:38"), hasShares(1.6494), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 47.85), hasGrossValue("EUR", 47.85), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 29th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-10T14:28"), hasShares(31.6526), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 858.07), hasGrossValue("EUR", 858.07), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 30th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-10T15:01"), hasShares(0.1321), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 13.45), hasGrossValue("EUR", 13.45), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 31th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-10T15:06"), hasShares(0.2016), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 5.13), hasGrossValue("EUR", 5.13), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 32th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-07-10T15:13"), hasShares(3.7348), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 108.14), hasGrossValue("EUR", 108.14), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 33th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-07-13T15:19"), hasShares(10.2897), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 277.41), hasGrossValue("EUR", 277.41), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 34th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-13T15:34"), hasShares(5.5625), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 162.12), hasGrossValue("EUR", 162.12), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 35th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-13T15:43"), hasShares(0.8336), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 85.23), hasGrossValue("EUR", 85.23), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 36th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-13T15:49"), hasShares(1.1798), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 30.08), hasGrossValue("EUR", 30.08), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 37th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-14T15:01"), hasShares(15.9700), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 431.83), hasGrossValue("EUR", 431.83), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 38th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-07-14T15:11"), hasShares(1.3164), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 133.75), hasGrossValue("EUR", 133.75), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 39th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-07-14T15:23"), hasShares(1.7908), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 44.59), hasGrossValue("EUR", 44.59), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 40th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-07-14T15:36"), hasShares(8.8113), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 253.50), hasGrossValue("EUR", 253.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 41th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-07-15T14:15"), hasShares(13.0631), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 352.86), hasGrossValue("EUR", 352.86), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 42th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-15T14:22"), hasShares(0.9939), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 102.85), hasGrossValue("EUR", 102.85), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 43th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-15T14:28"), hasShares(1.6946), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 42.61), hasGrossValue("EUR", 42.61), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 44th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-15T14:35"), hasShares(7.0652), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 207.40), hasGrossValue("EUR", 207.40), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 45th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-07-17T13:46"), hasShares(9.7407), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 263.68), hasGrossValue("EUR", 263.68), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 46th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-17T13:53"), hasShares(0.7338), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 75.92), hasGrossValue("EUR", 75.92), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 47th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-17T14:00"), hasShares(1.1513), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 28.76), hasGrossValue("EUR", 28.76), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 48th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-17T14:07"), hasShares(5.4242), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 159.01), hasGrossValue("EUR", 159.01), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 49th buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2020-07-21T14:37"), hasShares(33.7619), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 915.96), hasGrossValue("EUR", 915.96), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check 50th buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-07-21T14:47"), hasShares(2.6196), //
                        hasSource("Depotauszug05.txt"), hasNote(null), //
                        hasAmount("EUR", 274.53), hasGrossValue("EUR", 274.53), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDepotauszug06()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Depotauszug06.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(8L));
        assertThat(countBuySell(results), is(31L));
        assertThat(countAccountTransactions(results), is(16L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(55));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("LU0274210672"), hasWkn(null), hasTicker(null), //
                        hasName("X-trackers MSCI USA Index"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("LU2089238385"), hasWkn(null), hasTicker(null), //
                        hasName("Amundi Prime Japan - UCITS ETF"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("LU2573966905"), hasWkn(null), hasTicker(null), //
                        hasName("Mul-Amundi MSCI Emerging Markets"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("LU0846194776"), hasWkn(null), hasTicker(null), //
                        hasName("X-trackers MSCI EMU INDEX dis"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("LU0476289540"), hasWkn(null), hasTicker(null), //
                        hasName("X-trackers MSCI CANADA"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00BF4RFH31"), hasWkn(null), hasTicker(null), //
                        hasName("iShares MSCI World Small Cap - USD"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("LU1681040223"), hasWkn(null), hasTicker(null), //
                        hasName("AIS-Amundi I.S.Stoxx Eur.600 ESG"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00B52MJY50"), hasWkn(null), hasTicker(null), //
                        hasName("iShares Core MSCI Pacific ex-Japan"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-01-02T11:47"), hasShares(0.1953), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 24.74), hasGrossValue("EUR", 24.74), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-01-02T12:00"), hasShares(0.0457), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 1.10), hasGrossValue("EUR", 1.10), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-01-02T12:02"), hasShares(0.0997), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 4.04), hasGrossValue("EUR", 4.04), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-01-02T12:36"), hasShares(0.1104), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 5.30), hasGrossValue("EUR", 5.30), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-01-02T13:18"), hasShares(0.0128), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 0.87), hasGrossValue("EUR", 0.87), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-01-02T13:44"), hasShares(0.4957), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 3.14), hasGrossValue("EUR", 3.14), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-01-02T13:51"), hasShares(0.0919), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 10.48), hasGrossValue("EUR", 10.48), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-01-02T14:12"), hasShares(0.0021), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 0.33), hasGrossValue("EUR", 0.33), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(taxes(hasDate("2024-01-20"), hasAmount("EUR", 0.26), //
                        hasSource("Depotauszug06.txt"), hasNote("Vorabpauschale AIS-Amundi I.S.Stoxx"))));

        // assert transaction
        assertThat(results, hasItem(taxes(hasDate("2024-01-20"), hasAmount("EUR", 0.06), //
                        hasSource("Depotauszug06.txt"), hasNote("Vorabpauschale Amundi Prime Japan -"))));

        // assert transaction
        assertThat(results, hasItem(taxes(hasDate("2024-01-20"), hasAmount("EUR", 0.05), //
                        hasSource("Depotauszug06.txt"), hasNote("Vorabpauschale X-trackers MSCI CANAD"))));

        // assert transaction
        assertThat(results, hasItem(taxes(hasDate("2024-01-20"), hasAmount("EUR", 0.68), //
                        hasSource("Depotauszug06.txt"), hasNote("Vorabpauschale X-trackers MSCI USA I"))));

        // assert transaction
        assertThat(results, hasItem(taxes(hasDate("2024-01-20"), hasAmount("EUR", 0.07), //
                        hasSource("Depotauszug06.txt"), hasNote("Vorabpauschale iShares Core MSCI Pac"))));

        // assert transaction
        assertThat(results, hasItem(taxes(hasDate("2024-01-20"), hasAmount("EUR", 0.20), //
                        hasSource("Depotauszug06.txt"), hasNote("Vorabpauschale iShares MSCI World Sm"))));

        // assert transaction
        assertThat(results, hasItem(taxes(hasDate("2024-01-20"), hasAmount("EUR", 0.01), //
                        hasSource("Depotauszug06.txt"), hasNote("Vorabpauschale AIS-Amundi I.S.Stoxx E"))));

        // assert transaction
        assertThat(results, hasItem(taxes(hasDate("2024-01-20"), hasAmount("EUR", 0.04), //
                        hasSource("Depotauszug06.txt"), hasNote("Vorabpauschale X-trackers MSCI USA In"))));

        // assert transaction
        assertThat(results, hasItem(taxes(hasDate("2024-01-20"), hasAmount("EUR", 0.01), //
                        hasSource("Depotauszug06.txt"), hasNote("Vorabpauschale iShares MSCI World Sma"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2024-01-02"), hasAmount("EUR", 50.00), //
                        hasSource("Depotauszug06.txt"), hasNote("automatischer Lastschrifteinzug"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2024-02-01"), hasAmount("EUR", 50.00), //
                        hasSource("Depotauszug06.txt"), hasNote("automatischer Lastschrifteinzug"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2024-02-01"), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote("Servicegebühr"), //
                        hasAmount("EUR", 1.54), hasGrossValue("EUR", 1.54), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2024-02-01"), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote("Vermögensverwaltungsgebühr"), //
                        hasAmount("EUR", 1.45), hasGrossValue("EUR", 1.45), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-02-02T11:07"), hasShares(0.0333), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 1.64), hasGrossValue("EUR", 1.64), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-02-02T11:12"), hasShares(0.0125), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 0.87), hasGrossValue("EUR", 0.87), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-02-02T12:35"), hasShares(0.0244), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 3.77), hasGrossValue("EUR", 3.77), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-02-02T12:39"), hasShares(1.3640), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 8.60), hasGrossValue("EUR", 8.60), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-02-02T13:20"), hasShares(0.0413), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 4.84), hasGrossValue("EUR", 4.84), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-02-02T14:28"), hasShares(0.6456), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 25.91), hasGrossValue("EUR", 25.91), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2024-03-01"), hasAmount("EUR", 50.00), //
                        hasSource("Depotauszug06.txt"), hasNote("automatischer Lastschrifteinzug"))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-03-01T11:31"), hasShares(0.0399), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 5.49), hasGrossValue("EUR", 5.49), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-03-01T11:52"), hasShares(0.0729), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 3.69), hasGrossValue("EUR", 3.69), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-03-01T12:01"), hasShares(0.0568), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 3.94), hasGrossValue("EUR", 3.94), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-03-01T13:44"), hasShares(0.2818), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 11.73), hasGrossValue("EUR", 11.73), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-03-01T14:34"), hasShares(0.0254), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 3.96), hasGrossValue("EUR", 3.96), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-03-01T14:42"), hasShares(1.5247), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 9.92), hasGrossValue("EUR", 9.92), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-03-01T15:02"), hasShares(0.0943), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 11.27), hasGrossValue("EUR", 11.27), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check dividends transactions
        assertThat(results, hasItem(dividend( //
                        hasDate("2024-03-07T00:00"), hasExDate(null), //
                        hasShares(0.00), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 0.64), hasGrossValue("EUR", 0.79), //
                        hasTaxes("EUR", 0.14 + 0.01), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-03-14T10:39"), hasShares(0.0044), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 0.61), hasGrossValue("EUR", 0.61), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-03-14T11:25"), hasShares(0.0046), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 0.03), hasGrossValue("EUR", 0.03), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2024-03-22T10:41"), hasShares(8.2731), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 1139.97), hasGrossValue("EUR", 1173.40), //
                        hasTaxes("EUR", 31.69 + 1.74), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2024-03-22T10:47"), hasShares(3.3986), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 172.65), hasGrossValue("EUR", 177.47), //
                        hasTaxes("EUR", 4.57 + 0.25), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2024-03-22T11:03"), hasShares(1.0288), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 72.27), hasGrossValue("EUR", 73.70), //
                        hasTaxes("EUR", 1.36 + 0.07), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2024-03-22T11:47"), hasShares(0.5101), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 79.56), hasGrossValue("EUR", 80.26), //
                        hasTaxes("EUR", 0.66 + 0.04), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2024-03-22T11:49"), hasShares(41.4252), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 270.98), hasGrossValue("EUR", 276.97), //
                        hasTaxes("EUR", 5.68 + 0.31), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2024-03-22T11:52"), hasShares(4.8891), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 130.70), hasGrossValue("EUR", 134.57), //
                        hasTaxes("EUR", 3.67 + 0.20), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2024-03-22T11:54"), hasShares(14.6442), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 615.34), hasGrossValue("EUR", 619.23), //
                        hasTaxes("EUR", 3.69 + 0.20), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2024-03-22T11:57"), hasShares(3.1475), //
                        hasSource("Depotauszug06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 377.48), hasGrossValue("EUR", 386.01), //
                        hasTaxes("EUR", 8.09 + 0.44), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2024-03-25"), hasAmount("EUR", 2858.95), //
                        hasSource("Depotauszug06.txt"), hasNote("Überweisung bei Kündigung"))));
    }

    @Test
    public void testDepotauszug07()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Depotauszug07.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(4L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(5));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00B6YX5D40"), hasWkn(null), hasTicker(null), //
                        hasName("SPDR S&P U.S. Dividend Aristoc."), //
                        hasCurrencyCode("EUR"))));

        // check dividends transactions
        assertThat(results, hasItem(dividend( //
                        hasDate("2023-09-27T00:00"), hasExDate(null), //
                        hasShares(0.00), //
                        hasSource("Depotauszug07.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 0.50), hasGrossValue("EUR", 0.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-11-07"), hasAmount("EUR", 0.11), //
                        hasSource("Depotauszug07.txt"), hasNote("Umbuchung Verrechnung Nachlasskapitale"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2023-12-19"), //
                        hasSource("Depotauszug07.txt"), //
                        hasNote("Kontoführungs-u.Depotgebühren"), //
                        hasAmount("EUR", 19.93), hasGrossValue("EUR", 19.93), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-12-19"), hasAmount("EUR", 500.00), //
                        hasSource("Depotauszug07.txt"), hasNote("DTA von rLXKpwaxL rLXKpwaxL, rLXKpwaxL rLXKpwaxL"))));
    }

    @Test
    public void testDepotauszug08()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Depotauszug08.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(1L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00B1W6CW87"), hasWkn(null), hasTicker(null), //
                        hasName("Dimensional European Value Fund"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2025-04-15T00:00"), hasShares(3.2387), //
                        hasSource("Depotauszug08.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 65.00), hasGrossValue("EUR", 65.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDepotauszug09()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Depotauszug09.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(8L));
        assertThat(countBuySell(results), is(11L));
        assertThat(countAccountTransactions(results), is(2L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(21));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00B1W6CW87"), hasWkn(null), hasTicker(null), //
                        hasName("Dimensional European Value Fund"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE0032769055"), hasWkn(null), hasTicker(null), //
                        hasName("Dimensional Europ.Small Comp. F acc"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00BYVJRP78"), hasWkn(null), hasTicker(null), //
                        hasName("iShares Sustainable MSCI EM SRI acc"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("LU0397221945"), hasWkn(null), hasTicker(null), //
                        hasName("x-tr. Portf.Total Ret. UCITS ETF"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("LU2082999306"), hasWkn(null), hasTicker(null), //
                        hasName("Lyxor Smart Overnight Return"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("LU0908500753"), hasWkn(null), hasTicker(null), //
                        hasName("AIS Amundi St. Europe 600 UCITS ETF"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("LU1829221024"), hasWkn(null), hasTicker(null), //
                        hasName("Multi Amundi Nasdaq-100 II UCITS"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00BKM4GZ66"), hasWkn(null), hasTicker(null), //
                        hasName("iShares Core MSCI Emerging Markets"), //
                        hasCurrencyCode("EUR"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2024-07-15"), hasAmount("EUR", 200.00), //
                        hasSource("Depotauszug09.txt"), hasNote("automatischer Lastschrifteinzug"))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-07-15T13:21"), hasShares(10.3781), //
                        hasSource("Depotauszug09.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 70.00), hasGrossValue("EUR", 70.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-07-15T00:00"), hasShares(1.2481), //
                        hasSource("Depotauszug09.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 65.00), hasGrossValue("EUR", 65.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-07-15T00:00"), hasShares(3.3960), //
                        hasSource("Depotauszug09.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 65.00), hasGrossValue("EUR", 65.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-07-24T10:43"), hasShares(33.0014), //
                        hasSource("Depotauszug09.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 9588.54), hasGrossValue("EUR", 9588.54), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2024-07-24T11:07"), hasShares(93.3271), //
                        hasSource("Depotauszug09.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 9588.54), hasGrossValue("EUR", 9588.54), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-07-29T10:39"), hasShares(8.7136), //
                        hasSource("Depotauszug09.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 2527.87), hasGrossValue("EUR", 2527.87), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-07-29T11:00"), hasShares(42.3428), //
                        hasSource("Depotauszug09.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 10111.46), hasGrossValue("EUR", 10111.46), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-07-29T11:16"), hasShares(319.8967), //
                        hasSource("Depotauszug09.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 10083.69), hasGrossValue("EUR", 10083.69), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-07-29T11:24"), hasShares(71.0274), //
                        hasSource("Depotauszug09.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 5055.73), hasGrossValue("EUR", 5055.73), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2024-07-29T11:29"), hasShares(4214.6388), //
                        hasSource("Depotauszug09.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 27778.74), hasGrossValue("EUR", 27778.74), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2024-08-15"), hasAmount("EUR", 200.00), //
                        hasSource("Depotauszug09.txt"), hasNote("automatischer Lastschrifteinzug"))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-08-15T11:52"), hasShares(10.6968), //
                        hasSource("Depotauszug09.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 70.00), hasGrossValue("EUR", 70.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDepotauszug10()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Depotauszug10.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(8L));
        assertThat(countBuySell(results), is(17L));
        assertThat(countAccountTransactions(results), is(7L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(32));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00BQN1K786"), hasWkn(null), hasTicker(null), //
                        hasName("iShares Edge MSCI Europe Momentum"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00B14X4T88"), hasWkn(null), hasTicker(null), //
                        hasName("iShares Asia Pacific Dividend ETF"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00B1W6CW87"), hasWkn(null), hasTicker(null), //
                        hasName("Dimensional European Value Fund"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("LU0397221945"), hasWkn(null), hasTicker(null), //
                        hasName("x-tr. Portf.Total Ret. UCITS ETF"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("LU1829221024"), hasWkn(null), hasTicker(null), //
                        hasName("Multi Amundi Nasdaq-100 II UCITS"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00BYVJRP78"), hasWkn(null), hasTicker(null), //
                        hasName("iShares Sustainable MSCI EM SRI acc"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00BKM4GZ66"), hasWkn(null), hasTicker(null), //
                        hasName("iShares Core MSCI Emerging Markets"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE0032769055"), hasWkn(null), hasTicker(null), //
                        hasName("Dimensional Europ.Small Comp. F acc"), //
                        hasCurrencyCode("EUR"))));

        // check dividends transactions
        assertThat(results, hasItem(dividend( //
                        hasDate("2025-06-26T00:00"), hasExDate(null), //
                        hasShares(0.00), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 353.38), hasGrossValue("EUR", 353.38), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2025-07-15"), hasAmount("EUR", 200.00), //
                        hasSource("Depotauszug10.txt"), hasNote("automatischer Lastschrifteinzug"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2025-07-15"), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote("Kontoführungs-u.Depotgeb.1.Hj. 2025"), //
                        hasAmount("EUR", 43.12), hasGrossValue("EUR", 43.12), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2025-07-15T11:46"), hasShares(3.8356), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 50.99), hasGrossValue("EUR", 50.99), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2025-07-15T12:44"), hasShares(19.0518), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 408.28), hasGrossValue("EUR", 408.28), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2025-07-15T00:00"), hasShares(2.2622), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 50.99), hasGrossValue("EUR", 50.99), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2025-07-16T10:56"), hasShares(0.07), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote("Gebührentilgung"), //
                        hasAmount("EUR", 21.24), hasGrossValue("EUR", 21.24), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2025-07-16T11:49"), hasShares(2.2309), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote("Gebührentilgung"), //
                        hasAmount("EUR", 29.56), hasGrossValue("EUR", 29.56), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2025-07-16T12:44"), hasShares(0.3221), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote("Gebührentilgung"), //
                        hasAmount("EUR", 25.66), hasGrossValue("EUR", 25.66), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2025-07-16T13:17"), hasShares(0.0685), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote("Gebührentilgung"), //
                        hasAmount("EUR", 0.50), hasGrossValue("EUR", 0.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2025-07-16T13:19"), hasShares(1.259), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote("Gebührentilgung"), //
                        hasAmount("EUR", 27.00), hasGrossValue("EUR", 27.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2025-07-16T13:43"), hasShares(1.0364), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote("Gebührentilgung"), //
                        hasAmount("EUR", 35.50), hasGrossValue("EUR", 35.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2025-07-16T00:00"), hasShares(0.7039), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote("Gebührentilgung"), //
                        hasAmount("EUR", 40.75), hasGrossValue("EUR", 40.75), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2025-07-17T00:00"), hasShares(1.3326), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote("Gebührentilgung"), //
                        hasAmount("EUR", 30.21), hasGrossValue("EUR", 30.21), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2025-07-23"), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote("Kontoführungs-u.Depotgebühren"), //
                        hasAmount("EUR", 210.42), hasGrossValue("EUR", 210.42), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2025-08-15"), hasAmount("EUR", 200.00), //
                        hasSource("Depotauszug10.txt"), hasNote("automatischer Lastschrifteinzug"))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2025-08-15T12:00"), hasShares(3.1306), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 70.00), hasGrossValue("EUR", 70.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2025-08-15T12:38"), hasShares(4.7095), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 65.00), hasGrossValue("EUR", 65.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2025-08-15T00:00"), hasShares(2.7554), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 65.00), hasGrossValue("EUR", 65.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2025-09-15"), hasAmount("EUR", 200.00), //
                        hasSource("Depotauszug10.txt"), hasNote("automatischer Lastschrifteinzug"))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2025-09-15T11:05"), hasShares(4.6952), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 65.00), hasGrossValue("EUR", 65.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2025-09-15T11:51"), hasShares(3.0574), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 70.00), hasGrossValue("EUR", 70.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2025-09-15T00:00"), hasShares(2.7507), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 65.00), hasGrossValue("EUR", 65.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check dividends transactions
        assertThat(results, hasItem(dividend( //
                        hasDate("2025-09-25T00:00"), hasExDate(null), //
                        hasShares(0.00), //
                        hasSource("Depotauszug10.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 124.85), hasGrossValue("EUR", 124.85), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDepotauszug11()
    {
        var extractor = new SutorBankGmbHPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Depotauszug11.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(13L));
        assertThat(countBuySell(results), is(37L));
        assertThat(countAccountTransactions(results), is(3L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(53));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00B7T1D258"), hasWkn(null), hasTicker(null), //
                        hasName("Dimensional Gl. Sust. Core Eq. Fd €"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00B18GC888"), hasWkn(null), hasTicker(null), //
                        hasName("Vanguard Global Bond Index EUR acc"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("LU0950674332"), hasWkn(null), hasTicker(null), //
                        hasName("UBS MSCI World Social Resp ETF acc"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("LU0290358224"), hasWkn(null), hasTicker(null), //
                        hasName("x-tr.II-iBoxx Eur.Infl.-Link.UCI"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("LU0290355717"), hasWkn(null), hasTicker(null), //
                        hasName("x-trackers II Eurozone Gov. Bond"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00BCBJG560"), hasWkn(null), hasTicker(null), //
                        hasName("SPDR MSCI World Small Cap UCITS ETF"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("LU1829221024"), hasWkn(null), hasTicker(null), //
                        hasName("M.U.L.-Lyxor Nasdaq-100 UCITS"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00B3F81409"), hasWkn(null), hasTicker(null), //
                        hasName("iShares Core Gl. Aggr Bond EUR"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00BYVJRP78"), hasWkn(null), hasTicker(null), //
                        hasName("iShares Sustainable MSCI EM SRI acc"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00BP3QZ825"), hasWkn(null), hasTicker(null), //
                        hasName("iShares Edge MSCI World Momentum"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00BCRY6003"), hasWkn(null), hasTicker(null), //
                        hasName("iShares $ Short Duration High Yield"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00B3F81R35"), hasWkn(null), hasTicker(null), //
                        hasName("iShares Core Euro Corporate Bond"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00B3DKXQ41"), hasWkn(null), hasTicker(null), //
                        hasName("iShares Euro Aggregate Bond UCITS"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2022-12-30T00:00"), hasShares(185.541), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 4757.27), hasGrossValue("EUR", 4757.27), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2022-12-30T00:00"), hasShares(99.5464), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 2552.37), hasGrossValue("EUR", 2552.37), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2022-12-30T00:00"), hasShares(32.6904), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 3015.38), hasGrossValue("EUR", 3015.38), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2022-12-30T11:32"), hasShares(202.5371), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 4221.88), hasGrossValue("EUR", 4221.88), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2022-12-30T11:37"), hasShares(19.8396), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 4470.66), hasGrossValue("EUR", 4470.66), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2022-12-30T11:57"), hasShares(14.4865), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 2946.12), hasGrossValue("EUR", 2946.12), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2022-12-30T12:10"), hasShares(116.1478), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 9344.10), hasGrossValue("EUR", 9344.10), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2022-12-30T12:11"), hasShares(120.3699), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 9670.52), hasGrossValue("EUR", 9670.52), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2022-12-30T12:26"), hasShares(45.2757), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 1846.57), hasGrossValue("EUR", 1846.57), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2022-12-30T12:27"), hasShares(76.3133), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 3110.91), hasGrossValue("EUR", 3110.91), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2022-12-30T12:34"), hasShares(517.5462), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 2090.95), hasGrossValue("EUR", 2090.95), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2022-12-30T12:35"), hasShares(2842.6072), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 18255.21), hasGrossValue("EUR", 18255.21), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2022-12-30T12:35"), hasShares(1028.385), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 6604.28), hasGrossValue("EUR", 6604.28), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2022-12-30T12:36"), hasShares(41.9621), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 2166.93), hasGrossValue("EUR", 2166.93), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2022-12-30T12:36"), hasShares(76.5027), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 3949.06), hasGrossValue("EUR", 3949.06), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2022-12-30T12:45"), hasShares(64.12), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 5029.61), hasGrossValue("EUR", 5029.61), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2022-12-30T12:46"), hasShares(54.2402), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 4245.55), hasGrossValue("EUR", 4245.55), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2022-12-30T13:03"), hasShares(12.1896), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 1402.78), hasGrossValue("EUR", 1402.78), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(sale( //
                        hasDate("2022-12-30T13:11"), hasShares(19.8285), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 2060.55), hasGrossValue("EUR", 2060.55), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-01-16"), hasAmount("EUR", 200.00), //
                        hasSource("Depotauszug11.txt"), hasNote("automatischer Lastschrifteinzug"))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-01-16T11:16"), hasShares(0.5331), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 45.00), hasGrossValue("EUR", 45.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-01-16T13:41"), hasShares(0.5532), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 44.00), hasGrossValue("EUR", 44.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-01-16T14:18"), hasShares(0.3875), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 20.00), hasGrossValue("EUR", 20.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-01-16T14:19"), hasShares(7.3779), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 50.00), hasGrossValue("EUR", 50.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-01-16T14:27"), hasShares(0.3524), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 15.00), hasGrossValue("EUR", 15.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-01-17T00:00"), hasShares(0.9687), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 26.00), hasGrossValue("EUR", 26.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-02-15"), hasAmount("EUR", 200.00), //
                        hasSource("Depotauszug11.txt"), hasNote("automatischer Lastschrifteinzug"))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-02-15T10:52"), hasShares(0.515), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 45.00), hasGrossValue("EUR", 45.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-02-15T12:01"), hasShares(0.3206), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 15.00), hasGrossValue("EUR", 15.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-02-15T12:09"), hasShares(7.6266), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 50.00), hasGrossValue("EUR", 50.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-02-15T12:11"), hasShares(0.3853), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 20.00), hasGrossValue("EUR", 20.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-02-15T12:23"), hasShares(0.554), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 44.00), hasGrossValue("EUR", 44.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-02-15T00:00"), hasShares(0.9269), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 26.00), hasGrossValue("EUR", 26.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-03-15"), hasAmount("EUR", 200.00), //
                        hasSource("Depotauszug11.txt"), hasNote("automatischer Lastschrifteinzug"))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-03-15T11:17"), hasShares(0.3311), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 15.00), hasGrossValue("EUR", 15.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-03-15T11:24"), hasShares(8.1726), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 50.00), hasGrossValue("EUR", 50.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-03-15T11:25"), hasShares(0.4077), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 20.00), hasGrossValue("EUR", 20.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-03-15T11:32"), hasShares(0.5545), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 44.00), hasGrossValue("EUR", 44.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-03-15T11:38"), hasShares(0.5578), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 45.00), hasGrossValue("EUR", 45.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check buy sell transactions
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-03-15T00:00"), hasShares(0.9912), //
                        hasSource("Depotauszug11.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 26.00), hasGrossValue("EUR", 26.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testCryptoKauf01()
    {
        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "CryptoKauf01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(1L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker("XLM"), //
                        hasName("Stellar"), //
                        hasCurrencyCode("EUR"), //
                        hasFeed(CoinGeckoQuoteFeed.ID), //
                        hasFeedProperty(CoinGeckoQuoteFeed.COINGECKO_COIN_ID, "stellar"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-12-30T01:03:19"), hasShares(1200), //
                        hasSource("CryptoKauf01.txt"), hasNote("Handelsreferenz: 61ccf74741c06f001232ead6"), //
                        hasAmount("EUR", 282.23), hasGrossValue("EUR", 282.23), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testCryptoVerkauf01()
    {
        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "CryptoVerkauf01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(1L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker("BTC"), //
                        hasName("Bitcoin"), //
                        hasCurrencyCode("EUR"), //
                        hasFeed(CoinGeckoQuoteFeed.ID), //
                        hasFeedProperty(CoinGeckoQuoteFeed.COINGECKO_COIN_ID, "bitcoin"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2021-02-13T04:21:59"), hasShares(0.031), //
                        hasSource("CryptoVerkauf01.txt"), hasNote("Handelsreferenz: 602745d566400f001a9eea76"), //
                        hasAmount("EUR", 1220.89), hasGrossValue("EUR", 1220.89), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }
}
