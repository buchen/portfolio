package name.abuchen.portfolio.datatransfer.pdf.kbcgroupnv;

import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.check;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.deposit;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.dividend;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.fee;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasAmount;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasCurrencyCode;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasDate;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasExDate;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasFees;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasForexGrossValue;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasGrossValue;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasIsin;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasName;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasNote;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasShares;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasSource;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasTaxes;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasTicker;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasWkn;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.purchase;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.removal;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.sale;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.security;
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

import name.abuchen.portfolio.datatransfer.ImportAction.Status;
import name.abuchen.portfolio.datatransfer.actions.AssertImportActions;
import name.abuchen.portfolio.datatransfer.actions.CheckCurrenciesAction;
import name.abuchen.portfolio.datatransfer.pdf.KBCGroupNVPDFExtractor;
import name.abuchen.portfolio.datatransfer.pdf.PDFInputFile;
import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.Security;

@SuppressWarnings("nls")
public class KBCGroupNVPDFExtractorTest
{
    @Test
    public void testAankoop01()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Aankoop01.txt"), errors);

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
                        hasIsin("NL0013654783"), hasWkn(null), hasTicker(null), //
                        hasName("PROSUS N.V. (AS)"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2022-02-02T14:50:02"), hasShares(15.00), //
                        hasSource("Aankoop01.txt"), //
                        hasNote("Borderel 275825809"), //
                        hasAmount("EUR", 868.50), hasGrossValue("EUR", 858.00), //
                        hasTaxes("EUR", 3.00), hasFees("EUR", 7.50))));
    }

    @Test
    public void testAankoop02()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Aankoop02.txt"), errors);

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
                        hasIsin("BE0974256852"), hasWkn(null), hasTicker(null), //
                        hasName("COLRUYT GROUP NV (BR)"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2025-03-13T10:33:16"), hasShares(395.00), //
                        hasSource("Aankoop02.txt"), //
                        hasNote("Borderel 019564655"), //
                        hasAmount("EUR", 15249.93), hasGrossValue("EUR", 15136.40), //
                        hasTaxes("EUR", 52.98), hasFees("EUR", 22.71 + 37.84))));
    }

    @Test
    public void testMultiblerAankoopVerkoop01()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "MultiblerAankoopVerkoop01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(6L));
        assertThat(countBuySell(results), is(6L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(12));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00B3F81R35"), hasWkn(null), hasTicker(null), //
                        hasName("ISHAR.III CORE EUR CORP BD UC ETF-D"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00B5BMR087"), hasWkn(null), hasTicker(null), //
                        hasName("IS CO S&P500 U.ETF USD(ACC-PTG.K"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("DE0001141836"), hasWkn(null), hasTicker(null), //
                        hasName("GERMANY 21-26 0% 10/04 REGS"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("ES0000012I08"), hasWkn(null), hasTicker(null), //
                        hasName("SPAIN 21-28 0% 31/01"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("EU000A3KWCF4"), hasWkn(null), hasTicker(null), //
                        hasName("EUROP UN 21-28 0% 04/10 REGS MTN"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("EU000A3KRJQ6"), hasWkn(null), hasTicker(null), //
                        hasName("EUROPEAN UNION 21-29 0% 04/07 REGS"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2024-09-02T10:01:45"), hasShares(1070.00), //
                        hasSource("MultiblerAankoopVerkoop01.txt"), //
                        hasNote("Borderel 040826294"), //
                        hasAmount("EUR", 125824.15), hasGrossValue("EUR", 127005.21), //
                        hasTaxes("EUR", 839.15 + 151.40), hasFees("EUR", 190.51))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2024-09-02T10:37:23"), hasShares(94.00), //
                        hasSource("MultiblerAankoopVerkoop01.txt"), //
                        hasNote("Borderel 040836544"), //
                        hasAmount("EUR", 50477.27), hasGrossValue("EUR", 50587.98), //
                        hasTaxes("EUR", 60.71), hasFees("EUR", 50.00))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-09-02T11:46:58"), hasShares(400.00), //
                        hasSource("MultiblerAankoopVerkoop01.txt"), //
                        hasNote("Borderel 040854432"), //
                        hasAmount("EUR", 38560.00), hasGrossValue("EUR", 38500.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 60.00))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-09-02T11:53:00"), hasShares(400.00), //
                        hasSource("MultiblerAankoopVerkoop01.txt"), //
                        hasNote("Borderel 040855313"), //
                        hasAmount("EUR", 36732.00), hasGrossValue("EUR", 36672.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 60.00))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-09-02T11:58:19"), hasShares(400.00), //
                        hasSource("MultiblerAankoopVerkoop01.txt"), //
                        hasNote("Borderel 040855874"), //
                        hasAmount("EUR", 36171.28), hasGrossValue("EUR", 36068.00), //
                        hasTaxes("EUR", 43.28), hasFees("EUR", 60.00))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-09-02T12:09:44"), hasShares(400.00), //
                        hasSource("MultiblerAankoopVerkoop01.txt"), //
                        hasNote("Borderel 040857050"), //
                        hasAmount("EUR", 35622.62), hasGrossValue("EUR", 35520.00), //
                        hasTaxes("EUR", 42.62), hasFees("EUR", 60.00))));
    }

    @Test
    public void testMultiblerAankoopVerkoop02()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "MultiblerAankoopVerkoop02.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(4L));
        assertThat(countBuySell(results), is(4L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(8));
        new AssertImportActions().check(results, "EUR", "USD");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IT0003128367"), hasWkn(null), hasTicker(null), //
                        hasName("ENEL SPA (MI)"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("BE0003810273"), hasWkn(null), hasTicker(null), //
                        hasName("PROXIMUS SA (BR)"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("US88160R1014"), hasWkn(null), hasTicker(null), //
                        hasName("TESLA INC (NY)"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin("CH0334081137"), hasWkn(null), hasTicker(null), //
                        hasName("CRISPR THERAPEUTICS AG (NY)"), //
                        hasCurrencyCode("USD"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2025-03-05T12:33:57"), hasShares(1000.00), //
                        hasSource("MultiblerAankoopVerkoop02.txt"), //
                        hasNote("Borderel 016789124"), //
                        hasAmount("EUR", 6727.17), hasGrossValue("EUR", 6778.00), //
                        hasTaxes("EUR", 23.72), hasFees("EUR", 2.11 + 25.00))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2025-03-05T12:33:57"), hasShares(520.00), //
                        hasSource("MultiblerAankoopVerkoop02.txt"), //
                        hasNote("Borderel 016789126"), //
                        hasAmount("EUR", 3133.31), hasGrossValue("EUR", 3169.40), //
                        hasTaxes("EUR", 11.09), hasFees("EUR", 25.00))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2025-03-05T15:30:00"), hasShares(39.00), //
                        hasSource("MultiblerAankoopVerkoop02.txt"), //
                        hasNote("Borderel 016841507"), //
                        hasAmount("USD", 10718.20), hasGrossValue("USD", 10638.42), //
                        hasTaxes("USD", 37.23), hasFees("USD", 15.95 + 26.60))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2025-03-05T15:30:01"), hasShares(36.00), //
                        hasSource("MultiblerAankoopVerkoop02.txt"), //
                        hasNote("Borderel 016844337"), //
                        hasAmount("USD", 1538.22), hasGrossValue("USD", 1570.32), //
                        hasTaxes("USD", 5.50), hasFees("USD", 26.55 + 0.05))));
    }

    @Test
    public void testMultiblerAankoopVerkoop02WithSecurityInEUR()
    {
        var security1 = new Security("TESLA INC (NY)", "USD");
        security1.setIsin("US88160R1014");

        var security2 = new Security("CRISPR THERAPEUTICS AG (NY)", "EUR");
        security2.setIsin("CH0334081137");

        var client = new Client();
        client.addSecurity(security1);
        client.addSecurity(security2);

        var extractor = new KBCGroupNVPDFExtractor(client);

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "MultiblerAankoopVerkoop02.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(2L));
        assertThat(countBuySell(results), is(4L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(6));
        new AssertImportActions().check(results, "EUR", "USD");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IT0003128367"), hasWkn(null), hasTicker(null), //
                        hasName("ENEL SPA (MI)"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("BE0003810273"), hasWkn(null), hasTicker(null), //
                        hasName("PROXIMUS SA (BR)"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2025-03-05T12:33:57"), hasShares(1000.00), //
                        hasSource("MultiblerAankoopVerkoop02.txt"), //
                        hasNote("Borderel 016789124"), //
                        hasAmount("EUR", 6727.17), hasGrossValue("EUR", 6778.00), //
                        hasTaxes("EUR", 23.72), hasFees("EUR", 2.11 + 25.00))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2025-03-05T12:33:57"), hasShares(520.00), //
                        hasSource("MultiblerAankoopVerkoop02.txt"), //
                        hasNote("Borderel 016789126"), //
                        hasAmount("EUR", 3133.31), hasGrossValue("EUR", 3169.40), //
                        hasTaxes("EUR", 11.09), hasFees("EUR", 25.00))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2025-03-05T15:30:00"), hasShares(39.00), //
                        hasSource("MultiblerAankoopVerkoop02.txt"), //
                        hasNote("Borderel 016841507"), //
                        hasAmount("USD", 10718.20), hasGrossValue("USD", 10638.42), //
                        hasTaxes("USD", 37.23), hasFees("USD", 15.95 + 26.60))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2025-03-05T15:30:01"), hasShares(36.00), //
                        hasSource("MultiblerAankoopVerkoop02.txt"), //
                        hasNote("Borderel 016844337"), //
                        hasAmount("USD", 1538.22), hasGrossValue("USD", 1570.32), //
                        hasTaxes("USD", 5.50), hasFees("USD", 26.55 + 0.05))));
    }

    @Test
    public void testMultiblerAankoopVerkoop03()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "MultiblerAankoopVerkoop03.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(2L));
        assertThat(countBuySell(results), is(2L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(4));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00B4K48X80"), hasWkn(null), hasTicker(null), //
                        hasName("IS.III-CO.MSCI E.UC.ETF EUR(ACC)"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("DE0001102580"), hasWkn(null), hasTicker(null), //
                        hasName("BUNDESREP.DEUTSCH.22-32 0% 15/2REGS"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-11-26T14:40:24"), hasShares(240.00), //
                        hasSource("MultiblerAankoopVerkoop03.txt"), //
                        hasNote("Borderel 121332432"), //
                        hasAmount("EUR", 42448.74), hasGrossValue("EUR", 42549.80), //
                        hasTaxes("EUR", 51.06), hasFees("EUR", 50.00))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-11-26T14:49:14"), hasShares(425.00), //
                        hasSource("MultiblerAankoopVerkoop03.txt"), //
                        hasNote("Borderel 937855568"), //
                        hasAmount("EUR", 36316.33), hasGrossValue("EUR", 36256.33), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 60.00))));
    }

    @Test
    public void testBuyNL01()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "BuyNL01.txt"), errors);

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
                        hasIsin(null), hasWkn("6387497000"), hasTicker(null), //
                        hasName("JD.C.19JAN29.US.AM.35"), //
                        hasCurrencyCode("USD"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-11-17T20:38:47"), hasShares(1000.00), //
                        hasSource("BuyNL01.txt"), //
                        hasNote("Borderel 150859418 | 10 contracts"), //
                        hasAmount("EUR", 2996.97), hasGrossValue("EUR", 2969.56), //
                        hasForexGrossValue("USD", 3250.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 27.41))));
    }

    @Test
    public void testBuyNL02()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "BuyNL02.txt"), errors);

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
                        hasIsin("US1200761047"), hasWkn(null), hasTicker(null), //
                        hasName("BUILD-A-BEAR WORKSHOP INC (NY)"), //
                        hasCurrencyCode("USD"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-12-04T15:30:26"), hasShares(250.00), //
                        hasSource("BuyNL02.txt"), //
                        hasNote("Borderel 160637413"), //
                        hasAmount("EUR", 4370.23), hasGrossValue("EUR", 4336.46), //
                        hasForexGrossValue("USD", 4664.91), //
                        hasTaxes("EUR", 15.18), hasFees("EUR", 18.59))));
    }

    @Test
    public void testBuyNL02WithSecurityInEUR()
    {
        var security = new Security("BUILD-A-BEAR WORKSHOP INC (NY)", "EUR");
        security.setIsin("US1200761047");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new KBCGroupNVPDFExtractor(client);

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "BuyNL02.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(1L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(1));
        new AssertImportActions().check(results, "EUR");

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-12-04T15:30:26"), hasShares(250.00), //
                        hasSource("BuyNL02.txt"), //
                        hasNote("Borderel 160637413"), //
                        hasAmount("EUR", 4370.23), hasGrossValue("EUR", 4336.46), //
                        hasTaxes("EUR", 15.18), hasFees("EUR", 18.59), //
                        check(tx -> {
                            var c = new CheckCurrenciesAction();
                            var s = c.process((PortfolioTransaction) tx, new Portfolio());
                            assertThat(s, is(Status.OK_STATUS));
                        }))));
    }

    @Test
    public void testSellNL01()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "SellNL01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(3L));
        assertThat(countBuySell(results), is(3L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(6));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn("6298369000"), hasTicker(null), //
                        hasName("QQQ.P.19MAR27.US.AM.600"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn("8282568000"), hasTicker(null), //
                        hasName("SOXX.P.19MAR27.US.AM.110"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn("8359558000"), hasTicker(null), //
                        hasName("SOXX.P.17SEP27.US.AM.133,33"), //
                        hasCurrencyCode("USD"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-11-25T18:01:36"), hasShares(300.00), //
                        hasSource("SellNL01.txt"), //
                        hasNote("Borderel 156200615 | 3 contracts"), //
                        hasAmount("EUR", 9566.69), hasGrossValue("EUR", 9574.84), //
                        hasForexGrossValue("USD", 10575.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 8.15))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-11-25T18:18:37"), hasShares(1200.00), //
                        hasSource("SellNL01.txt"), //
                        hasNote("Borderel 156210417 | 12 contracts"), //
                        hasAmount("EUR", 11267.08), hasGrossValue("EUR", 11299.68), //
                        hasForexGrossValue("USD", 12480.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 32.60))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-11-25T18:20"), hasShares(400.00), //
                        hasSource("SellNL01.txt"), //
                        hasNote("Borderel 156211155 | 4 contracts"), //
                        hasAmount("EUR", 9840.13), hasGrossValue("EUR", 9851.00), //
                        hasForexGrossValue("USD", 10880.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 10.87))));
    }

    @Test
    public void testMultipleTransactionsNL01()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "MultipleTransactionsNL01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(6L));
        assertThat(countBuySell(results), is(5L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(12));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("US98978V1035"), hasWkn(null), hasTicker(null), //
                        hasName("CP ZOETIS INC (NY) 30.10.26"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin("IE00B4ND3602"), hasWkn(null), hasTicker(null), //
                        hasName("ISHARES PHYSICAL GOLD EUR ETC (LO)"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn("6400207000"), hasTicker(null), //
                        hasName("AAPL.P.17SEP27.US.AM.250"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn("6400217000"), hasTicker(null), //
                        hasName("APO.P.19JAN29.US.AM.105"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn("6400291000"), hasTicker(null), //
                        hasName("MS.P.19JAN29.US.AM.150"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn("6400301000"), hasTicker(null), //
                        hasName("JPM.P.19JAN29.US.AM.260"), //
                        hasCurrencyCode("USD"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2026-12-01T02:37:35"), hasExDate("2026-10-30"), //
                        hasShares(60.00), //
                        hasSource("MultipleTransactionsNL01.txt"), //
                        hasNote("Borderel 157974250"), //
                        hasAmount("EUR", 16.93), hasGrossValue("EUR", 29.02), //
                        hasForexGrossValue("USD", 31.80), //
                        hasTaxes("EUR", 4.35 + 7.40 + 0.06), hasFees("EUR", 0.28))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-12-01T15:00:26"), hasShares(38.00), //
                        hasSource("MultipleTransactionsNL01.txt"), //
                        hasNote("Borderel 158336602"), //
                        hasAmount("EUR", 2479.28), hasGrossValue("EUR", 2463.16), //
                        hasTaxes("EUR", 8.62), hasFees("EUR", 7.50))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-12-01T17:24:34"), hasShares(1000.00), //
                        hasSource("MultipleTransactionsNL01.txt"), //
                        hasNote("Borderel 158450324 | 10 contracts"), //
                        hasAmount("EUR", 4145.11), hasGrossValue("EUR", 4117.35), //
                        hasForexGrossValue("USD", 4450.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 27.76))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-12-01T17:29:45"), hasShares(500.00), //
                        hasSource("MultipleTransactionsNL01.txt"), //
                        hasNote("Borderel 158453408 | 5 contracts"), //
                        hasAmount("EUR", 6860.72), hasGrossValue("EUR", 6846.84), //
                        hasForexGrossValue("USD", 7400.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 13.88))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-12-01T18:06:26"), hasShares(300.00), //
                        hasSource("MultipleTransactionsNL01.txt"), //
                        hasNote("Borderel 158470650 | 3 contracts"), //
                        hasAmount("EUR", 4648.54), hasGrossValue("EUR", 4640.20), //
                        hasForexGrossValue("USD", 5010.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 8.34))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-12-01T18:10:43"), hasShares(300.00), //
                        hasSource("MultipleTransactionsNL01.txt"), //
                        hasNote("Borderel 158472491 | 3 contracts"), //
                        hasAmount("EUR", 4537.40), hasGrossValue("EUR", 4529.06), //
                        hasForexGrossValue("USD", 4890.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 8.34))));
    }

    @Test
    public void testMultipleTransactionsNL02()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "MultipleTransactionsNL02.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(3L));
        assertThat(countBuySell(results), is(1L));
        assertThat(countAccountTransactions(results), is(2L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(6));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("LU1109942653"), hasWkn(null), hasTicker(null), //
                        hasName("XTRII E.HI.YI.COR.BD U.ETF(DR)-1D-D"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin("BE0390267368"), hasWkn(null), hasTicker(null), //
                        hasName("KINEPOLIS GROUP NV 25-30 5% 03/12"), //
                        hasCurrencyCode("EUR"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn("6402301000"), hasTicker(null), //
                        hasName("PANW.P.17DEC27.US.AM.300"), //
                        hasCurrencyCode("USD"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2026-12-03T02:35:27"), hasExDate("2026-11-18"), //
                        hasShares(780.00), //
                        hasSource("MultipleTransactionsNL02.txt"), //
                        hasNote("Borderel 159424811"), //
                        hasAmount("EUR", 110.60), hasGrossValue("EUR", 161.23), //
                        hasTaxes("EUR", 0.00 + 48.37 + 0.39), hasFees("EUR", 1.87))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2026-12-03T07:42:20"), hasExDate("2026-12-03"), //
                        hasShares(10.00), //
                        hasSource("MultipleTransactionsNL02.txt"), //
                        hasNote("Borderel 159622013"), //
                        hasAmount("EUR", 35.00), hasGrossValue("EUR", 50.00), //
                        hasTaxes("EUR", 15.00), hasFees("EUR", 0.00))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-12-03T17:01:42"), hasShares(200.00), //
                        hasSource("MultipleTransactionsNL02.txt"), //
                        hasNote("Borderel 159948309 | 2 contracts"), //
                        hasAmount("EUR", 5432.93), hasGrossValue("EUR", 5427.35), //
                        hasForexGrossValue("USD", 5840.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 5.58))));
    }

    @Test
    public void testDividende01()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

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
                        hasIsin("IE00B3F81R35"), hasWkn(null), hasTicker(null), //
                        hasName("ISHAR.III CORE EUR CORP BD UC ETF-D"), //
                        hasCurrencyCode("EUR"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2024-01-24T02:35:28"), hasExDate("2024-01-11"), //
                        hasShares(2065.00), //
                        hasSource("Dividende01.txt"), //
                        hasNote("Borderel 003308592"), //
                        hasAmount("EUR", 2862.79), hasGrossValue("EUR", 4173.16), //
                        hasTaxes("EUR", 1251.95 + 10.14), hasFees("EUR", 48.28))));
    }

    @Test
    public void testDividende02()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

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
        new AssertImportActions().check(results, "USD");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("CA32076V1031"), hasWkn(null), hasTicker(null), //
                        hasName("FIRST MAJESTIC SILVER CORP"), //
                        hasCurrencyCode("USD"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2025-03-14T02:39:42"), hasExDate("2025-02-28"), //
                        hasShares(2130.00), //
                        hasSource("Dividende02.txt"), //
                        hasNote("Borderel 019817049"), //
                        hasAmount("USD", 6.37), hasGrossValue("USD", 12.14), //
                        hasTaxes("USD", 3.04 + 2.73), hasFees("USD", 0.00))));
    }

    @Test
    public void testDividende02WithSecurityInEUR()
    {
        var security = new Security("FIRST MAJESTIC SILVER CORP", "EUR");
        security.setIsin("CA32076V1031");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new KBCGroupNVPDFExtractor(client);

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende02.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(1));
        new AssertImportActions().check(results, "USD");

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2025-03-14T02:39:42"), hasExDate("2025-02-28"), //
                        hasShares(2130.00), //
                        hasSource("Dividende02.txt"), //
                        hasNote("Borderel 019817049"), //
                        hasAmount("USD", 6.37), hasGrossValue("USD", 12.14), //
                        hasForexGrossValue("EUR", 11.14), //
                        hasTaxes("USD", 3.04 + 2.73), hasFees("USD", 0.00), //
                        check(tx -> {
                            var c = new CheckCurrenciesAction();
                            var account = new Account();
                            account.setCurrencyCode("USD");
                            var s = c.process((AccountTransaction) tx, account);
                            assertThat(s, is(Status.OK_STATUS));
                        }))));
    }

    @Test
    public void testDividende03()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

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
        new AssertImportActions().check(results, "USD");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("US0126531013"), hasWkn(null), hasTicker(null), //
                        hasName("CP ALBEMARLE CORP (NY) 14.12.23"), //
                        hasCurrencyCode("USD"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2024-01-02T02:38:33"), hasExDate("2023-12-14"), //
                        hasShares(43.00), //
                        hasSource("Dividende03.txt"), //
                        hasNote("Borderel 000167639"), //
                        hasAmount("USD", 10.23), hasGrossValue("USD", 17.20), //
                        hasTaxes("USD", 2.58 + 4.39), hasFees("USD", 0.00))));
    }

    @Test
    public void testDividende03WithSecurityInEUR()
    {
        var security = new Security("CP ALBEMARLE CORP (NY) 14.12.23", "EUR");
        security.setIsin("US0126531013");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new KBCGroupNVPDFExtractor(client);

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende03.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(1));
        new AssertImportActions().check(results, "USD");

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2024-01-02T02:38:33"), hasExDate("2023-12-14"), //
                        hasShares(43.00), //
                        hasSource("Dividende03.txt"), //
                        hasNote("Borderel 000167639"), //
                        hasAmount("USD", 10.23), hasGrossValue("USD", 17.20), //
                        hasForexGrossValue("EUR", 15.50), //
                        hasTaxes("USD", 2.58 + 4.39), hasFees("USD", 0.00), //
                        check(tx -> {
                            var c = new CheckCurrenciesAction();
                            var account = new Account();
                            account.setCurrencyCode("USD");
                            var s = c.process((AccountTransaction) tx, account);
                            assertThat(s, is(Status.OK_STATUS));
                        }))));
    }

    @Test
    public void testDividende04()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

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
                        hasIsin("IE00B3F81R35"), hasWkn(null), hasTicker(null), //
                        hasName("ISHAR.III CORE EUR CORP BD UC"), //
                        hasCurrencyCode("EUR"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2025-01-29T02:35:19"), hasExDate("2025-01-16"), //
                        hasShares(912.00), //
                        hasSource("Dividende04.txt"), //
                        hasNote("Borderel 006631462"), //
                        hasAmount("EUR", 1276.04), hasGrossValue("EUR", 1860.12), //
                        hasTaxes("EUR", 558.04 + 4.52), hasFees("EUR", 21.52))));
    }

    @Test
    public void testDividende05()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende05.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(2L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(2L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(4));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00B1XNHC34"), hasWkn(null), hasTicker(null), //
                        hasName("ISHARES PLCS P GL.CLEAN ENERGY T.-D"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin("BE0003717312"), hasWkn(null), hasTicker(null), //
                        hasName("CP SOFINA (BR) 27.05.26"), //
                        hasCurrencyCode("EUR"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2026-05-29T02:37:36"), hasExDate("2026-05-21"), //
                        hasShares(1000.00), //
                        hasSource("Dividende05.txt"), //
                        hasNote("Borderel 067498551"), //
                        hasAmount("EUR", 11.23), hasGrossValue("EUR", 16.37), //
                        hasForexGrossValue("USD", 19.20), //
                        hasTaxes("EUR", 0.00 + 4.91 + 0.04), hasFees("EUR", 0.19))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2026-05-29T09:57:53"), hasExDate("2026-05-27"), //
                        hasShares(25.00), //
                        hasSource("Dividende05.txt"), //
                        hasNote("Borderel 067784648"), //
                        hasAmount("EUR", 64.05), hasGrossValue("EUR", 91.50), //
                        hasTaxes("EUR", 27.45), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende05WithSecurityInEUR()
    {
        var security = new Security("ISHARES PLCS P GL.CLEAN ENERGY T.-D", "EUR");
        security.setIsin("IE00B1XNHC34");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new KBCGroupNVPDFExtractor(client);

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende05.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(2L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(3));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("BE0003717312"), hasWkn(null), hasTicker(null), //
                        hasName("CP SOFINA (BR) 27.05.26"), //
                        hasCurrencyCode("EUR"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2026-05-29T02:37:36"), hasExDate("2026-05-21"), //
                        hasShares(1000.00), //
                        hasSource("Dividende05.txt"), //
                        hasNote("Borderel 067498551"), //
                        hasAmount("EUR", 11.23), hasGrossValue("EUR", 16.37), //
                        hasTaxes("EUR", 0.00 + 4.91 + 0.04), hasFees("EUR", 0.19), //
                        check(tx -> {
                            var c = new CheckCurrenciesAction();
                            var account = new Account();
                            account.setCurrencyCode("EUR");
                            var s = c.process((AccountTransaction) tx, account);
                            assertThat(s, is(Status.OK_STATUS));
                        }))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2026-05-29T09:57:53"), hasExDate("2026-05-27"), //
                        hasShares(25.00), //
                        hasSource("Dividende05.txt"), //
                        hasNote("Borderel 067784648"), //
                        hasAmount("EUR", 64.05), hasGrossValue("EUR", 91.50), //
                        hasTaxes("EUR", 27.45), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende06()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende06.txt"), errors);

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
                        hasIsin("IE00B3VVMM84"), hasWkn(null), hasTicker(null), //
                        hasName("VANGUARD FD PLC FTSE EM.MKT.UC.ETFD"), //
                        hasCurrencyCode("USD"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2025-12-31T02:35:11"), hasExDate("2025-12-18"), //
                        hasShares(220.00), //
                        hasSource("Dividende06.txt"), //
                        hasNote("Borderel 492903377"), //
                        hasAmount("EUR", 41.80), hasGrossValue("EUR", 60.92), //
                        hasForexGrossValue("USD", 72.00), //
                        hasTaxes("EUR", 0.00 + 18.28 + 0.14), hasFees("EUR", 0.70))));
    }

    @Test
    public void testDividende06WithSecurityInEUR()
    {
        var security = new Security("VANGUARD FD PLC FTSE EM.MKT.UC.ETFD", "EUR");
        security.setIsin("IE00B3VVMM84");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new KBCGroupNVPDFExtractor(client);

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende06.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(1));
        new AssertImportActions().check(results, "EUR");

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2025-12-31T02:35:11"), hasExDate("2025-12-18"), //
                        hasShares(220.00), //
                        hasSource("Dividende06.txt"), //
                        hasNote("Borderel 492903377"), //
                        hasAmount("EUR", 41.80), hasGrossValue("EUR", 60.92), //
                        hasTaxes("EUR", 0.00 + 18.28 + 0.14), hasFees("EUR", 0.70), //
                        check(tx -> {
                            var c = new CheckCurrenciesAction();
                            var account = new Account();
                            account.setCurrencyCode("EUR");
                            var s = c.process((AccountTransaction) tx, account);
                            assertThat(s, is(Status.OK_STATUS));
                        }))));
    }

    @Test
    public void testRekeninguittreksel01()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Rekeninguittreksel01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(1));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2024-09-04"), hasAmount("EUR", 32339.70), //
                        hasSource("Rekeninguittreksel01.txt"), hasNote("Overschrijving naar klant"))));
    }

    @Test
    public void testRekeninguittreksel02()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Rekeninguittreksel02.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(1));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2022-08-18"), hasAmount("EUR", 50000.00), //
                        hasSource("Rekeninguittreksel02.txt"), hasNote("Provisionering rekening klant"))));
    }

    @Test
    public void testRekeninguittreksel03()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Rekeninguittreksel03.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(1L));
        assertThat(countAccountTransactions(results), is(2L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(4));
        new AssertImportActions().check(results, "EUR", "USD");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("IE00BKM4GZ66"), hasWkn(null), hasTicker(null), //
                        hasName("ISHARES PLC CORE MSC E.M.IM UC"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2023-06-12T11:55:21"), hasShares(2300.00), //
                        hasSource("Rekeninguittreksel03.txt"), //
                        hasNote("Borderel 017462864"), //
                        hasAmount("USD", 69606.12), hasGrossValue("USD", 69743.43), //
                        hasForexGrossValue("EUR", 65046.30), //
                        hasTaxes("USD", (78.06 / 0.932651)), hasFees("USD", (50.00 / 0.932651)))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-06-12"), hasAmount("EUR", 45000.00), //
                        hasSource("Rekeninguittreksel03.txt"), hasNote("Provisionering rekening klant"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-06-12"), hasAmount("EUR", 132673.91), //
                        hasSource("Rekeninguittreksel03.txt"), hasNote("Provisionering rekening klant"))));
    }

    @Test
    public void testRekeninguittreksel04()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Rekeninguittreksel04.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(1));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2024-09-05"), hasAmount("EUR", 5.00), //
                        hasSource("Rekeninguittreksel04.txt"), hasNote("Provisionering rekening klant"))));
    }

    @Test
    public void testRekeninguittreksel05()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Rekeninguittreksel05.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(1L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(3));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("DE000ENER6Y0"), hasWkn(null), hasTicker(null), //
                        hasName("SIEMENS ENERGY AG NA ON (FR)"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2024-08-05T09:05:43"), hasShares(1670.00), //
                        hasSource("Rekeninguittreksel05.txt"), //
                        hasNote("Borderel 036075923"), //
                        hasAmount("EUR", 37690.98), hasGrossValue("EUR", 37975.80), //
                        hasTaxes("EUR", 132.92), hasFees("EUR", 56.96 + 94.94))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2024-08-05"), //
                        hasSource("Rekeninguittreksel05.txt"), //
                        hasNote("Bewaarloon"), //
                        hasAmount("EUR", 179.48), hasGrossValue("EUR", 179.48), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testRekeninguittreksel06()
    {
        var extractor = new KBCGroupNVPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Rekeninguittreksel06.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(1));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2025-01-30"), hasAmount("EUR", 1275.00), //
                        hasSource("Rekeninguittreksel06.txt"), hasNote("Overschrijving naar klant"))));
    }
}
