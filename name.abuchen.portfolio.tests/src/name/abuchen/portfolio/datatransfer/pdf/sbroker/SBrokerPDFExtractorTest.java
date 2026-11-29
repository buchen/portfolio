package name.abuchen.portfolio.datatransfer.pdf.sbroker;

import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.check;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.deposit;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.dividend;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.fee;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.feeRefund;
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
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.interest;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.interestCharge;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.purchase;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.removal;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.sale;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.security;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.skippedItem;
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
import name.abuchen.portfolio.datatransfer.ImportAction.Status;
import name.abuchen.portfolio.datatransfer.actions.AssertImportActions;
import name.abuchen.portfolio.datatransfer.actions.CheckCurrenciesAction;
import name.abuchen.portfolio.datatransfer.pdf.PDFInputFile;
import name.abuchen.portfolio.datatransfer.pdf.SBrokerPDFExtractor;
import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.Security;

@SuppressWarnings("nls")
public class SBrokerPDFExtractorTest
{
    @Test
    public void testWertpapierKauf01()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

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
                        hasIsin("DE000A0H0785"), hasWkn(null), hasTicker(null), //
                        hasName("iS.EO G.B.C.1.5-10.5y.U.ETF DE Inhaber-Anteile"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2014-09-29T20:35"), hasShares(16), //
                        hasSource("Kauf01.txt"), hasNote("Abrechnungs-Nr. 10000000"), //
                        hasAmount("EUR", 1930.17), hasGrossValue("EUR", 1926.40), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 3.77))));
    }

    @Test
    public void testWertpapierKauf02()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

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
                        hasIsin("US5801351017"), hasWkn(null), hasTicker(null), //
                        hasName("McDonald's Corp. Registered Shares DL-,01"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2011-11-11T09:02"), hasShares(18), //
                        hasSource("Kauf02.txt"), hasNote("Abrechnungs-Nr. 28116496"), //
                        hasAmount("EUR", 1249.30), hasGrossValue("EUR", 1238.40), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 10.90))));
    }

    @Test
    public void testWertpapierKauf03()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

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
                        hasIsin("LU0171310443"), hasWkn("A0BMAN"), hasTicker(null), //
                        hasName("BGF - WORLD TECHNOLOGY FUND ACT. NOM. CLASSE A2 EUR O.N."), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-03-01"), hasShares(7.1535), //
                        hasSource("Kauf03.txt"), hasNote(null), //
                        hasAmount("EUR", 500.00), hasGrossValue("EUR", 485.44), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 14.56))));
    }

    @Test
    public void testWertpapierKauf04()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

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
                        hasIsin("DE000ETFL508"), hasWkn(null), hasTicker(null), //
                        hasName("Deka MSCI World UCITS ETF Inhaber-Anteile"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-05-05T09:04"), hasShares(19.916), //
                        hasSource("Kauf04.txt"), hasNote("Abrechnungs-Nr. 65091167"), //
                        hasAmount("EUR", 498.20), hasGrossValue("EUR", 498.20), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testWertpapierKauf05()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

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
                        hasIsin("DE000ETFL342"), hasWkn(null), hasTicker(null), //
                        hasName("Deka MSCI Em. Mkts. UCITS ETF Inhaber-Anteile"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-04-12T10:06"), hasShares(66), //
                        hasSource("Kauf05.txt"), hasNote("Abrechnungs-Nr. 54229911"), //
                        hasAmount("EUR", 3186.41), hasGrossValue("EUR", 3171.30), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 14.40 + 0.71))));
    }

    @Test
    public void testWertpapierKauf06()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf06.txt"), errors);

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
                        hasIsin("US45781V1017"), hasWkn("A2DGXH"), hasTicker(null), //
                        hasName("INNOVATIVE INDL PROPERTIES REGISTERED SHARES DL -,001"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2022-01-10T20:56:38"), hasShares(30), //
                        hasSource("Kauf06.txt"), hasNote("Auftragsnummer | Limit 189,40 EUR"), //
                        hasAmount("EUR", 5683.48), hasGrossValue("EUR", 5682.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 1.48))));
    }

    @Test
    public void testWertpapierKauf07()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf07.txt"), errors);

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
                        hasIsin("US74144T1088"), hasWkn("870967"), hasTicker(null), //
                        hasName("T. ROWE PRICE GROUP INC. REGISTERED SHARES DL -,20"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2022-02-01T21:03:07"), hasShares(25), //
                        hasSource("Kauf07.txt"), hasNote("Auftragsnummer | Limit 138,75 EUR"), //
                        hasAmount("EUR", 3469.73), hasGrossValue("EUR", 3468.75), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.98))));
    }

    @Test
    public void testWertpapierKauf08()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf08.txt"), errors);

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
                        hasIsin("DE000A2YN900"), hasWkn("A2YN90"), hasTicker(null), //
                        hasName("TEAMVIEWER AG INHABER-AKTIEN O.N."), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-10-14T09:00:12"), hasShares(20), //
                        hasSource("Kauf08.txt"), hasNote("Auftragsnummer XXXXXX/XX.XX | Limit billigst"), //
                        hasAmount("EUR", 298.12), hasGrossValue("EUR", 282.40), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 15.00 + 0.60 + 0.12))));
    }

    @Test
    public void testWertpapierKauf09()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf09.txt"), errors);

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
                        hasIsin("LU0552385295"), hasWkn("A1H6XK"), hasTicker(null), //
                        hasName("MOR.ST.INV.-GLOBAL OPPORTUNITY ACTIONS NOMINATIVES A USD O.N."), //
                        hasCurrencyCode("USD"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-07-27"), hasShares(125), //
                        hasSource("Kauf09.txt"), hasNote("Auftragsnummer 999999/99.99"), //
                        hasAmount("EUR", 15181.54), hasGrossValue("EUR", 14757.27), //
                        hasForexGrossValue("USD", 17357.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 424.27))));
    }

    @Test
    public void testWertpapierKauf09WithSecurityInEUR()
    {
        var security = new Security("MOR.ST.INV.-GLOBAL OPPORTUNITY ACTIONS NOMINATIVES A USD O.N.", "EUR");
        security.setIsin("LU0552385295");
        security.setWkn("A1H6XK");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new SBrokerPDFExtractor(client);

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf09.txt"), errors);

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
                        hasDate("2021-07-27"), hasShares(125), //
                        hasSource("Kauf09.txt"), hasNote("Auftragsnummer 999999/99.99"), //
                        hasAmount("EUR", 15181.54), hasGrossValue("EUR", 14757.27), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 424.27), //
                        check(tx -> {
                            var c = new CheckCurrenciesAction();
                            var s = c.process((PortfolioTransaction) tx, new Portfolio());
                            assertThat(s, is(Status.OK_STATUS));
                        }))));
    }

    @Test
    public void testWertpapierKauf10()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf10.txt"), errors);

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
                        hasIsin("US1941621039"), hasWkn("850667"), hasTicker(null), //
                        hasName("COLGATE-PALMOLIVE CO. SHARES REGISTERED SHARES DL 1"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2022-09-05T12:07:49"), hasShares(0.6304), //
                        hasSource("Kauf10.txt"), hasNote(null), //
                        hasAmount("EUR", 51.25), hasGrossValue("EUR", 50.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 1.25))));
    }

    @Test
    public void testWertpapierKauf11()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf11.txt"), errors);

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
                        hasIsin("DE000A0D8Q49"), hasWkn("A0D8Q4"), hasTicker(null), //
                        hasName("ISH.DJ U.S.SELECT DIV.U.ETF DE INHABER-ANTEILE"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-11-05"), hasShares(0.6798), //
                        hasSource("Kauf11.txt"), hasNote(null), //
                        hasAmount("EUR", 51.30), hasGrossValue("EUR", 50.05), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 1.25))));
    }

    @Test
    public void testWertpapierKauf12()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf12.txt"), errors);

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
                        hasIsin("DE000A0D8Q49"), hasWkn("A0D8Q4"), hasTicker(null), //
                        hasName("ISH.DJ U.S.SELECT DIV.U.ETF DE INHABER-ANTEILE"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-11-05"), hasShares(0.7769), //
                        hasSource("Kauf12.txt"), hasNote(null), //
                        hasAmount("EUR", 58.63), hasGrossValue("EUR", 57.20), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 1.43))));
    }

    @Test
    public void testWertpapierKauf13()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf13.txt"), errors);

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
                        hasIsin("LU0292096186"), hasWkn(null), hasTicker(null), //
                        hasName("Xtr.Stoxx Gbl Sel.Div.100 Swap Inhaber-Anteile 1D o.N."), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2020-05-05T09:06"), hasShares(21.413), //
                        hasSource("Kauf13.txt"), hasNote("Abrechnungs-Nr. 15651559"), //
                        hasAmount("EUR", 460.91), hasGrossValue("EUR", 460.91), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testWertpapierKauf14()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf14.txt"), errors);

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
                        hasIsin("US4781601046"), hasWkn(null), hasTicker(null), //
                        hasName("Johnson & Johnson Registered Shares DL 1"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-04-08T21:20"), hasShares(8.000), //
                        hasSource("Kauf14.txt"), //
                        hasNote("Abrechnungs-Nr. 21461152"), //
                        hasAmount("EUR", 1106.31), hasGrossValue("EUR", 1095.84), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 10.47))));
    }

    @Test
    public void testWertpapierKauf15()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf15.txt"), errors);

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
                        hasIsin("GB00B24CGK77"), hasWkn(null), hasTicker(null), //
                        hasName("Reckitt Benckiser Group Registered Shares LS -,10"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-08-03T09:04"), hasShares(15.000), //
                        hasSource("Kauf15.txt"), //
                        hasNote("Abrechnungs-Nr. 53941243"), //
                        hasAmount("EUR", 1007.47), hasGrossValue("EUR", 997.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 9.97))));
    }

    @Test
    public void testWertpapierKauf16()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf16.txt"), errors);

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
                        hasIsin("LU1479563717"), hasWkn("A2AQF1"), hasTicker(null), //
                        hasName("AGIF - ALLIANZ THEMATICA INHABER-ANTEILE A(EUR) O.N."), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2024-01-02"), hasShares(0.7381), //
                        hasSource("Kauf16.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 150.00), hasGrossValue("EUR", 148.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 1.50))));
    }

    @Test
    public void testWertpapierKauf17()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf17.txt"), errors);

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
                        hasIsin("US50125G1094"), hasWkn("A2QRSQ"), hasTicker(null), //
                        hasName("KULR TECHNOLOGY GROUP INC. REGISTERED SHARES DL -,0001"), //
                        hasCurrencyCode("USD"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2025-04-21T15:30"), hasShares(8000.000), //
                        hasSource("Kauf17.txt"), //
                        hasNote("Auftragsnummer 435080/83.00 | Limit 1,22 USD"), //
                        hasAmount("EUR", 8451.17), hasGrossValue("EUR", 8393.08), //
                        hasForexGrossValue("USD", 9600.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 51.97 + 6.12))));
    }

    @Test
    public void testWertpapierKauf17withSecurityInEUR()
    {
        var security = new Security("KULR", "EUR");
        security.setIsin("US50125G1094");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new SBrokerPDFExtractor(client);

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf17.txt"), errors);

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
                        hasDate("2025-04-21T15:30"), hasShares(8000.000), //
                        hasSource("Kauf17.txt"), //
                        hasNote("Auftragsnummer 435080/83.00 | Limit 1,22 USD"), //
                        hasAmount("EUR", 8451.17), hasGrossValue("EUR", 8393.08), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 51.97 + 6.12))));
    }

    @Test
    public void testWertpapierKauf18()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf18.txt"), errors);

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
                        hasIsin("SE0000667891"), hasWkn(null), hasTicker(null), //
                        hasName("Sandvik AB Namn-Aktier o.N."), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2014-01-20T09:38"), hasShares(400.00), //
                        hasSource("Kauf18.txt"), //
                        hasNote("Abrechnungs-Nr. 21404248"), //
                        hasAmount("EUR", 4238.53), hasGrossValue("EUR", 4220.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 16.45 + 2.08))));
    }

    @Test
    public void testWertpapierKauf19()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Kauf19.txt"), errors);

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
                        hasIsin("DE000ENAG999"), hasWkn(null), hasTicker(null), //
                        hasName("E.ON AG Namens-Aktien o.N."), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2011-03-07T12:10"), hasShares(170.00), //
                        hasSource("Kauf19.txt"), //
                        hasNote("Abrechnungs-Nr. 56742941"), //
                        hasAmount("EUR", 3959.51), hasGrossValue("EUR", 3943.15), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 15.76 + 0.60))));
    }

    @Test
    public void testWertpapierVerkauf01()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Verkauf01.txt"), errors);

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
                        hasIsin("DE000A0H0785"), hasWkn(null), hasTicker(null), //
                        hasName("iS.EO G.B.C.1.5-10.5y.U.ETF DE Inhaber-Anteile"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2015-06-02T08:05"), hasShares(47), //
                        hasSource("Verkauf01.txt"), hasNote("Abrechnungs-Nr. 10000000"), //
                        hasAmount("EUR", 5648.24), hasGrossValue("EUR", 5656.45), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 8.21))));

        // check tax refund transaction
        assertThat(results, hasItem(taxRefund( //
                        hasDate("2015-06-03"), //
                        hasShares(47), //
                        hasSource("Verkauf01.txt"), //
                        hasNote("Abrechnungs-Nr. 10000000"), //
                        hasAmount("EUR", 11.48), hasGrossValue("EUR", 11.48), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testWertpapierVerkauf02()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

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
                        hasIsin("DE000ETFL110"), hasWkn(null), hasTicker(null), //
                        hasName("Deka iB.EO L.Sov.D.1-10 U.ETF Inhaber-Anteile"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2021-04-26T14:10"), hasShares(0.836), //
                        hasSource("Verkauf02.txt"), hasNote("Abrechnungs-Nr. 94703363"), //
                        hasAmount("EUR", 98.87), hasGrossValue("EUR", 99.58), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.71))));
    }

    @Test
    public void testWertpapierVerkauf03()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Verkauf03.txt"), errors);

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
                        hasIsin("FR0013495298"), hasWkn(null), hasTicker(null), //
                        hasName("Gaussin S.A. Actions au Port. EO 1"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2021-05-11T18:08"), hasShares(200), //
                        hasSource("Verkauf03.txt"), hasNote(null), //
                        hasAmount("EUR", 1757.25), hasGrossValue("EUR", 1767.20), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 9.95))));

        // check tax refund transaction
        assertThat(results, hasItem(taxRefund( //
                        hasDate("2021-05-11"), //
                        hasShares(200), //
                        hasSource("Verkauf03.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 74.02), hasGrossValue("EUR", 74.02), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testWertpapierVerkauf04()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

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
                        hasIsin("BMG667211046"), hasWkn("A1KBL8"), hasTicker(null), //
                        hasName("NORWEGIAN CRUISE LINE HOLDINGS REGISTERED SHARES O.N."), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2023-01-03T12:15:16"), hasShares(2), //
                        hasSource("Verkauf04.txt"), //
                        hasNote("Auftragsnummer 123456/38.00 | Limit bestens"), //
                        hasAmount("EUR", 13.69), hasGrossValue("EUR", 23.79), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 10.10))));
    }

    @Test
    public void testWertpapierVerkauf05()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Verkauf05.txt"), errors);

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
                        hasIsin("DE000ENER6Y0"), hasWkn("ENER6Y"), hasTicker(null), //
                        hasName("SIEMENS ENERGY AG NAMENS-AKTIEN O.N."), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2024-05-10T17:37:13"), hasShares(1000.00), //
                        hasSource("Verkauf05.txt"), //
                        hasNote("Auftragsnummer 188320/63.00 | Limit 24,27 EUR"), //
                        hasAmount("EUR", 24060.40), hasGrossValue("EUR", 24270.00), //
                        hasTaxes("EUR", 192.09 + 10.56), hasFees("EUR", 6.95))));
    }

    @Test
    public void testWertpapierVerkauf06()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Verkauf06.txt"), errors);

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
                        hasIsin("DE000UNSE0T2"), hasWkn(null), hasTicker(null), //
                        hasName("Uniper SE Inhaber-Teilrechte"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2016-09-12T15:42"), hasShares(0.70), //
                        hasSource("Verkauf06.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 7.39), hasGrossValue("EUR", 7.39), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testFondsparplan01()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Fondsparplan01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(4L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(5));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("DE000DK0ECU8"), hasWkn("DK0ECU"), hasTicker(null), //
                        hasName("DEKA-GLOBALCHAMPIONS"), //
                        hasCurrencyCode("EUR"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-07-02T00:00"), hasShares(0.5269), //
                        hasSource("Fondsparplan01.txt"), //
                        hasNote("Auftragsnummer 172520/34.00"), //
                        hasAmount("EUR", 148.76), hasGrossValue("EUR", 145.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 3.76))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-08-03T00:00"), hasShares(0.5277), //
                        hasSource("Fondsparplan01.txt"), //
                        hasNote("Auftragsnummer 209798/72.00"), //
                        hasAmount("EUR", 148.76), hasGrossValue("EUR", 145.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 3.76))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-09-02T00:00"), hasShares(0.5108), //
                        hasSource("Fondsparplan01.txt"), //
                        hasNote("Auftragsnummer 242199/94.00"), //
                        hasAmount("EUR", 148.76), hasGrossValue("EUR", 145.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 3.76))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2021-10-04T00:00"), hasShares(0.5241), //
                        hasSource("Fondsparplan01.txt"), //
                        hasNote("Auftragsnummer 285851/23.00"), //
                        hasAmount("EUR", 148.76), hasGrossValue("EUR", 145.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 3.76))));
    }

    @Test
    public void testDividende01()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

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
                        hasIsin("DE000A0H0785"), hasWkn(null), hasTicker(null), //
                        hasName("iS.EO G.B.C.1.5-10.5y.U.ETF DE Inhaber-Anteile"), //
                        hasCurrencyCode("EUR"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2014-11-17"), hasExDate("2014-11-17"), //
                        hasShares(16), //
                        hasSource("Dividende01.txt"), //
                        hasNote("Ertrag für 2014/15 (12,70 EUR)"), //
                        hasAmount("EUR", 12.70), hasGrossValue("EUR", 12.70), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende02()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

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
                        hasIsin("US5801351017"), hasWkn(null), hasTicker(null), //
                        hasName("McDonald's Corp. Registered Shares DL-,01"), //
                        hasCurrencyCode("USD"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2014-12-15"), hasExDate("2014-11-26"), //
                        hasShares(103), //
                        hasSource("Dividende02.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 52.36), hasGrossValue("EUR", 70.32), //
                        hasForexGrossValue("USD", 87.54), //
                        hasTaxes("EUR", (13.13 / 1.24495) + 7.03 + 0.38), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende02WithSecurityInEUR()
    {
        var security = new Security("McDonald's Corp. Registered Shares DL-,01", "EUR");
        security.setIsin("US5801351017");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new SBrokerPDFExtractor(client);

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
        new AssertImportActions().check(results, "EUR");

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2014-12-15"), hasExDate("2014-11-26"), //
                        hasShares(103), //
                        hasSource("Dividende02.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 52.36), hasGrossValue("EUR", 70.32), //
                        hasTaxes("EUR", (13.13 / 1.24495) + 7.03 + 0.38), hasFees("EUR", 0.00), //
                        check(tx -> {
                            var c = new CheckCurrenciesAction();
                            var account = new Account();
                            account.setCurrencyCode("EUR");
                            var s = c.process((AccountTransaction) tx, account);
                            assertThat(s, is(Status.OK_STATUS));
                        }))));
    }

    @Test
    public void testDividende03()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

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
                        hasIsin("US7427181091"), hasWkn(null), hasTicker(null), //
                        hasName("Procter & Gamble Co., The Registered Shares o.N."), //
                        hasCurrencyCode("USD"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2021-05-17"), hasExDate("2021-04-22"), //
                        hasShares(25), //
                        hasSource("Dividende03.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 13.39), hasGrossValue("EUR", 17.99), //
                        hasForexGrossValue("USD", 21.75), //
                        hasTaxes("EUR", 2.70 + 1.80 + 0.10), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende03WithSecurityInEUR()
    {
        var security = new Security("Procter & Gamble Co., The Registered Shares o.N.", "EUR");
        security.setIsin("US7427181091");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new SBrokerPDFExtractor(client);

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
        new AssertImportActions().check(results, "EUR");

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2021-05-17"), hasExDate("2021-04-22"), //
                        hasShares(25), //
                        hasSource("Dividende03.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 13.39), hasGrossValue("EUR", 17.99), //
                        hasTaxes("EUR", 2.70 + 1.80 + 0.10), hasFees("EUR", 0.00), //
                        check(tx -> {
                            var c = new CheckCurrenciesAction();
                            var account = new Account();
                            account.setCurrencyCode("EUR");
                            var s = c.process((AccountTransaction) tx, account);
                            assertThat(s, is(Status.OK_STATUS));
                        }))));
    }

    @Test
    public void testDividende04()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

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
                        hasIsin("US3765361080"), hasWkn("260884"), hasTicker(null), //
                        hasName("GLADSTONE COMMERCIAL CORP. REGISTERED SHARES DL -,01"), //
                        hasCurrencyCode("USD"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2021-12-31"), hasExDate("2021-12-22"), //
                        hasShares(250), //
                        hasSource("Dividende04.txt"), //
                        hasNote("Abrechnungsnr."), //
                        hasAmount("EUR", 20.31), hasGrossValue("EUR", 27.48), //
                        hasForexGrossValue("USD", 31.32), //
                        hasTaxes("EUR", (4.70 / 1.1396) + 2.70 + 0.14 + 0.21), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende04WithSecurityInEUR()
    {
        var security = new Security("GLADSTONE COMMERCIAL CORP. REGISTERED SHARES DL -,01", "EUR");
        security.setIsin("US3765361080");
        security.setWkn("260884");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new SBrokerPDFExtractor(client);

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende04.txt"), errors);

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
                        hasDate("2021-12-31"), hasExDate("2021-12-22"), //
                        hasShares(250), //
                        hasSource("Dividende04.txt"), //
                        hasNote("Abrechnungsnr."), //
                        hasAmount("EUR", 20.31), hasGrossValue("EUR", 27.48), //
                        hasTaxes("EUR", (4.70 / 1.1396) + 2.70 + 0.14 + 0.21), hasFees("EUR", 0.00), //
                        check(tx -> {
                            var c = new CheckCurrenciesAction();
                            var account = new Account();
                            account.setCurrencyCode("EUR");
                            var s = c.process((AccountTransaction) tx, account);
                            assertThat(s, is(Status.OK_STATUS));
                        }))));
    }

    @Test
    public void testDividende05()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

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
                        hasIsin("US5021751020"), hasWkn("884625"), hasTicker(null), //
                        hasName("LTC PROPERTIES INC. REGISTERED SHARES DL -,01"), //
                        hasCurrencyCode("USD"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2021-12-31"), hasExDate("2021-12-22"), //
                        hasShares(150), //
                        hasSource("Dividende05.txt"), //
                        hasNote("Abrechnungsnr."), //
                        hasAmount("EUR", 18.50), hasGrossValue("EUR", 25.01), //
                        hasForexGrossValue("USD", 28.50), //
                        hasTaxes("EUR", 3.75 + 2.44 + 0.13 + 0.19), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende05WithSecurityInEUR()
    {
        var security = new Security("LTC PROPERTIES INC. REGISTERED SHARES DL -,01", "EUR");
        security.setIsin("US5021751020");
        security.setWkn("884625");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new SBrokerPDFExtractor(client);

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende05.txt"), errors);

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
                        hasDate("2021-12-31"), hasExDate("2021-12-22"), //
                        hasShares(150), //
                        hasSource("Dividende05.txt"), //
                        hasNote("Abrechnungsnr."), //
                        hasAmount("EUR", 18.50), hasGrossValue("EUR", 25.01), //
                        hasTaxes("EUR", 3.75 + 2.44 + 0.13 + 0.19), hasFees("EUR", 0.00), //
                        check(tx -> {
                            var c = new CheckCurrenciesAction();
                            var account = new Account();
                            account.setCurrencyCode("EUR");
                            var s = c.process((AccountTransaction) tx, account);
                            assertThat(s, is(Status.OK_STATUS));
                        }))));
    }

    @Test
    public void testDividende06()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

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
                        hasIsin("US83012A1097"), hasWkn("A2P60W"), hasTicker(null), //
                        hasName("SIXTH STREET SPECIALITY LEND. REGISTERED SHARES DL -,01"), //
                        hasCurrencyCode("USD"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2021-12-31"), hasExDate("2021-11-29"), //
                        hasShares(250), //
                        hasSource("Dividende06.txt"), //
                        hasNote("Abrechnungsnr."), //
                        hasAmount("EUR", 11.36), hasGrossValue("EUR", 15.36), //
                        hasForexGrossValue("USD", 17.50), //
                        hasTaxes("EUR", 2.30 + 1.50 + 0.08 + 0.12), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende06WithSecurityInEUR()
    {
        var security = new Security("SIXTH STREET SPECIALITY LEND. REGISTERED SHARES DL -,01", "EUR");
        security.setIsin("US83012A1097");
        security.setWkn("A2P60W");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new SBrokerPDFExtractor(client);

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
                        hasDate("2021-12-31"), hasExDate("2021-11-29"), //
                        hasShares(250), //
                        hasSource("Dividende06.txt"), //
                        hasNote("Abrechnungsnr."), //
                        hasAmount("EUR", 11.36), hasGrossValue("EUR", 15.36), //
                        hasTaxes("EUR", 2.30 + 1.50 + 0.08 + 0.12), hasFees("EUR", 0.00), //
                        check(tx -> {
                            var c = new CheckCurrenciesAction();
                            var account = new Account();
                            account.setCurrencyCode("EUR");
                            var s = c.process((AccountTransaction) tx, account);
                            assertThat(s, is(Status.OK_STATUS));
                        }))));
    }

    @Test
    public void testDividende07()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende07.txt"), errors);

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
                        hasIsin("US02209S1033"), hasWkn("200417"), hasTicker(null), //
                        hasName("ALTRIA GROUP INC. REGISTERED SHARES DL -,333"), //
                        hasCurrencyCode("USD"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2022-01-10"), hasExDate("2021-12-22"), //
                        hasShares(100), //
                        hasSource("Dividende07.txt"), //
                        hasNote("Abrechnungsnr. | Quartalsdividende"), //
                        hasAmount("EUR", 58.37), hasGrossValue("EUR", 79.01), //
                        hasForexGrossValue("USD", 90.00), //
                        hasTaxes("EUR", 11.85 + 7.75 + 0.42 + 0.62), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende07WithSecurityInEUR()
    {
        var security = new Security("ALTRIA GROUP INC. REGISTERED SHARES DL -,333", "EUR");
        security.setIsin("US02209S1033");
        security.setWkn("200417");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new SBrokerPDFExtractor(client);

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende07.txt"), errors);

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
                        hasDate("2022-01-10"), hasExDate("2021-12-22"), //
                        hasShares(100), //
                        hasSource("Dividende07.txt"), //
                        hasNote("Abrechnungsnr. | Quartalsdividende"), //
                        hasAmount("EUR", 58.37), hasGrossValue("EUR", 79.01), //
                        hasTaxes("EUR", 11.85 + 7.75 + 0.42 + 0.62), hasFees("EUR", 0.00), //
                        check(tx -> {
                            var c = new CheckCurrenciesAction();
                            var account = new Account();
                            account.setCurrencyCode("EUR");
                            var s = c.process((AccountTransaction) tx, account);
                            assertThat(s, is(Status.OK_STATUS));
                        }))));
    }

    @Test
    public void testDividende08()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende08.txt"), errors);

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
                        hasIsin("BMG9156K1018"), hasWkn("A2PNW9"), hasTicker(null), //
                        hasName("2020 BULKERS LTD. REGISTERED SHARES DL 1"), //
                        hasCurrencyCode("NOK"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2023-01-31"), hasExDate("2023-01-20"), //
                        hasShares(57), //
                        hasSource("Dividende08.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 4.67), hasGrossValue("EUR", 4.67), //
                        hasForexGrossValue("NOK", 50.77), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende08WithSecurityInEUR()
    {
        var security = new Security("2020 BULKERS LTD. REGISTERED SHARES DL 1", "EUR");
        security.setIsin("BMG9156K1018");
        security.setWkn("A2PNW9");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new SBrokerPDFExtractor(client);

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende08.txt"), errors);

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
                        hasDate("2023-01-31"), hasExDate("2023-01-20"), //
                        hasShares(57), //
                        hasSource("Dividende08.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 4.67), hasGrossValue("EUR", 4.67), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00), //
                        check(tx -> {
                            var c = new CheckCurrenciesAction();
                            var account = new Account();
                            account.setCurrencyCode("EUR");
                            var s = c.process((AccountTransaction) tx, account);
                            assertThat(s, is(Status.OK_STATUS));
                        }))));
    }

    @Test
    public void testDividende09()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende09.txt"), errors);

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
                        hasIsin("DE000A0D8Q49"), hasWkn(null), hasTicker(null), //
                        hasName("iSh.DJ U.S.Select Div.U.ETF DE Inhaber-Anteile"), //
                        hasCurrencyCode("USD"))));

        // check dividends transaction
        assertThat(results, hasItem(taxes( //
                        hasDate("2018-01-15"), //
                        hasShares(62.489), //
                        hasSource("Dividende09.txt"), //
                        hasNote("Abrechnungs-Nr. 70314707 | Ertragsthesaurierung für 2017 (54,16 USD)"), //
                        hasAmount("EUR", 0.65), hasGrossValue("EUR", 0.65), //
                        hasForexGrossValue("USD", 0.78), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende09WithSecurityInEUR()
    {
        var security = new Security("iSh.DJ U.S.Select Div.U.ETF DE Inhaber-Anteile", "EUR");
        security.setIsin("DE000A0D8Q49");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new SBrokerPDFExtractor(client);

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende09.txt"), errors);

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
        assertThat(results, hasItem(taxes( //
                        hasDate("2018-01-15"), //
                        hasShares(62.489), //
                        hasSource("Dividende09.txt"), //
                        hasNote("Abrechnungs-Nr. 70314707 | Ertragsthesaurierung für 2017 (54,16 USD)"), //
                        hasAmount("EUR", 0.65), hasGrossValue("EUR", 0.65), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00), //
                        check(tx -> {
                            var c = new CheckCurrenciesAction();
                            var account = new Account();
                            account.setCurrencyCode("EUR");
                            var s = c.process((AccountTransaction) tx, account);
                            assertThat(s, is(Status.OK_STATUS));
                        }))));
    }

    @Test
    public void testDividende10()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende10.txt"), errors);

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
                        hasIsin("DE0005933923"), hasWkn(null), hasTicker(null), //
                        hasName("iShares MDAX UCITS ETF DE Inhaber-Anteile"), //
                        hasCurrencyCode("EUR"))));

        // check dividends transaction
        assertThat(results, hasItem(taxes( //
                        hasDate("2018-01-15"), //
                        hasShares(0.254), //
                        hasSource("Dividende10.txt"), //
                        hasNote("Abrechnungs-Nr. 61314054 | Ertragsthesaurierung für 2017 (0,68 EUR)"), //
                        hasAmount("EUR", 0.01), hasGrossValue("EUR", 0.01), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende11()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende11.txt"), errors);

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
                        hasIsin("FI0009000459"), hasWkn("870740"), hasTicker(null), //
                        hasName("HUHTAMAEKI OYJ REGISTERED SHARES O.N."), //
                        hasCurrencyCode("EUR"))));

        // check dividende transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2023-05-09T00:00"), hasExDate("2023-04-28T00:00"), //
                        hasShares(28), //
                        hasSource("Dividende11.txt"), //
                        hasNote("Abrechnungsnr. 12345678 | Zwischendividende"), //
                        hasAmount("EUR", 9.10), hasGrossValue("EUR", 14.00), //
                        hasTaxes("EUR", 4.90), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende12()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende12.txt"), errors);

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
                        hasIsin("IE00B14X4T88"), hasWkn(null), hasTicker(null), //
                        hasName("iShs-Asia Pacific Div.U.ETF Registered Shares USD (Dist)oN"), //
                        hasCurrencyCode("USD"))));

        // check cancellation (Amount = 0,00) transaction
        assertThat(results, hasItem(withFailureMessage( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        taxes( //
                                        hasDate("2017-12-31"), hasShares(6.064), //
                                        hasSource("Dividende12.txt"), //
                                        hasNote("Thesaurierung (0,52 EUR)"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasForexGrossValue("USD", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testDividende13()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende13.txt"), errors);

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
                        hasIsin("US4781601046"), hasWkn(null), hasTicker(null), //
                        hasName("Johnson & Johnson Registered Shares DL 1"), //
                        hasCurrencyCode("USD"))));

        // check dividende transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2021-09-07T00:00"), hasExDate("2021-08-23"), //
                        hasShares(8.000), //
                        hasSource("Dividende13.txt"), //
                        hasNote(null), //
                        hasAmount("EUR", 5.30), hasGrossValue("EUR", 7.12), //
                        hasForexGrossValue("USD", 8.47), //
                        hasTaxes("EUR", 1.07 + 0.71 + 0.04), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende14()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende14.txt"), errors);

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
                        hasIsin("US9884981013"), hasWkn("909190"), hasTicker(null), //
                        hasName("YUM! BRANDS, INC. REGISTERED SHARES O.N."), //
                        hasCurrencyCode("USD"))));

        // check dividende transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2023-12-08T00:00"), hasExDate("2023-11-27T00:00"), //
                        hasShares(105.000), //
                        hasSource("Dividende14.txt"), //
                        hasNote("Abrechnungsnr. 84528768080 | Quartalsdividende"), //
                        hasAmount("EUR", 43.51), hasGrossValue("EUR", 58.89), //
                        hasForexGrossValue("USD", 63.53), //
                        hasTaxes("EUR", 8.83 + 5.78 + 0.31 + 0.46), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende14WithSecurityInEUR()
    {
        var security = new Security("YUM! BRANDS, INC. REGISTERED SHARES O.N.", "EUR");
        security.setIsin("US9884981013");
        security.setWkn("909190");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new SBrokerPDFExtractor(client);

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende14.txt"), errors);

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
                        hasDate("2023-12-08T00:00"), hasExDate("2023-11-27T00:00"), //
                        hasShares(105.000), //
                        hasSource("Dividende14.txt"), //
                        hasNote("Abrechnungsnr. 84528768080 | Quartalsdividende"), //
                        hasAmount("EUR", 43.51), hasGrossValue("EUR", 58.89), //
                        hasTaxes("EUR", 8.83 + 5.78 + 0.31 + 0.46), hasFees("EUR", 0.00), //
                        check(tx -> {
                            var c = new CheckCurrenciesAction();
                            var account = new Account();
                            account.setCurrencyCode("EUR");
                            var s = c.process((AccountTransaction) tx, account);
                            assertThat(s, is(Status.OK_STATUS));
                        }))));
    }

    @Test
    public void testDividende15()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende15.txt"), errors);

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
                        hasIsin("US5949181045"), hasWkn("870747"), hasTicker(null), //
                        hasName("MICROSOFT CORP. REGISTERED SHARES DL-,00000625"), //
                        hasCurrencyCode("USD"))));

        // check dividende transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2023-12-14T00:00"), hasExDate("2023-11-15T00:00"), //
                        hasShares(47.00), //
                        hasSource("Dividende15.txt"), //
                        hasNote("Abrechnungsnr. 84953682750 | Quartalsdividende"), //
                        hasAmount("EUR", 23.64), hasGrossValue("EUR", 31.99), //
                        hasForexGrossValue("USD", 35.25), //
                        hasTaxes("EUR", 4.80 + 3.13 + 0.17 + 0.25), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende15WithSecurityInEUR()
    {
        var security = new Security("MICROSOFT CORP. REGISTERED SHARES DL-,00000625", "EUR");
        security.setIsin("US5949181045");
        security.setWkn("870747");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new SBrokerPDFExtractor(client);

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende15.txt"), errors);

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
                        hasDate("2023-12-14T00:00"), hasExDate("2023-11-15T00:00"), //
                        hasShares(47.00), //
                        hasSource("Dividende15.txt"), //
                        hasNote("Abrechnungsnr. 84953682750 | Quartalsdividende"), //
                        hasAmount("EUR", 23.64), hasGrossValue("EUR", 31.99), //
                        hasTaxes("EUR", 4.80 + 3.13 + 0.17 + 0.25), hasFees("EUR", 0.00), //
                        check(tx -> {
                            var c = new CheckCurrenciesAction();
                            var account = new Account();
                            account.setCurrencyCode("EUR");
                            var s = c.process((AccountTransaction) tx, account);
                            assertThat(s, is(Status.OK_STATUS));
                        }))));
    }

    @Test
    public void testDividende16()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende16.txt"), errors);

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
                        hasIsin("DE000A0H0785"), hasWkn(null), hasTicker(null), //
                        hasName("iS.EO G.B.C.1.5-10.5y.U.ETF DE Inhaber-Anteile"), //
                        hasCurrencyCode("EUR"))));

        // check dividende transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2016-11-15T00:00"), hasExDate("2016-11-15"), //
                        hasShares(105.00), //
                        hasSource("Dividende16.txt"), //
                        hasNote("Ertrag für 2016/17 (57,56 EUR)"), //
                        hasAmount("EUR", 41.44), hasGrossValue("EUR", 57.56), //
                        hasTaxes("EUR", 14.08 + 0.77 + 1.27), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende17()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende17.txt"), errors);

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
                        hasIsin("DE000ETFL235"), hasWkn(null), hasTicker(null), //
                        hasName("Deka DAXplus Maximum Div.U.ETF Inhaber-Anteile"), //
                        hasCurrencyCode("EUR"))));

        // check dividende transaction
        assertThat(results, hasItem(taxRefund( //
                        hasDate("2018-01-15T00:00"), hasShares(165.00), //
                        hasSource("Dividende17.txt"), //
                        hasNote("Abrechnungs-Nr. 13753098 | Ertragsthesaurierung für 2017 (0,94 EUR)"), //
                        hasAmount("EUR", 4.69), hasGrossValue("EUR", 4.69), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende18()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende18.txt"), errors);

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
                        hasIsin("XS3068771271"), hasWkn("A4AN04"), hasTicker(null), //
                        hasName("LEVERAGE SHARES PLC ETP 19.06.75 INCOMESHARES 20+"), //
                        hasCurrencyCode("USD"))));

        // check dividende transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2026-04-10T00:00"), hasExDate(null), //
                        hasShares(100.00), //
                        hasSource("Dividende18.txt"), //
                        hasNote("Abrechnungsnr. 60357534450"), //
                        hasAmount("EUR", 32.50), hasGrossValue("EUR", 32.50), //
                        hasForexGrossValue("USD", 38.07), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testDividende18WithSecurityInEUR()
    {
        var security = new Security("LEVERAGE SHARES PLC ETP 19.06.75 INCOMESHARES 20+", "EUR");
        security.setIsin("XS3068771271");
        security.setWkn("A4AN04");

        var client = new Client();
        client.addSecurity(security);

        var extractor = new SBrokerPDFExtractor(client);

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Dividende18.txt"), errors);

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
                        hasDate("2026-04-10T00:00"), hasExDate(null), //
                        hasShares(100.00), //
                        hasSource("Dividende18.txt"), //
                        hasNote("Abrechnungsnr. 60357534450"), //
                        hasAmount("EUR", 32.50), hasGrossValue("EUR", 32.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00), //
                        check(tx -> {
                            var c = new CheckCurrenciesAction();
                            var account = new Account();
                            account.setCurrencyCode("EUR");
                            var s = c.process((AccountTransaction) tx, account);
                            assertThat(s, is(Status.OK_STATUS));
                        }))));
    }

    @Test
    public void testVorabpauschale01()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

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
                        hasIsin("IE00BYZK4552"), hasWkn("A2ANH0"), hasTicker(null), //
                        hasName("ISHSIV-AUTOMATION&ROBOT.U.ETF REGISTERED SHARES O.N."), //
                        hasCurrencyCode("EUR"))));

        // check taxes transaction
        assertThat(results, hasItem(taxes( //
                        hasDate("2024-01-02T00:00"), hasShares(155), //
                        hasSource("Vorabpauschale01.txt"), //
                        hasNote("Abrechnungsnr. 51274930950"), //
                        hasAmount("EUR", 4.86), hasGrossValue("EUR", 4.86), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testVorabpauschale02()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Vorabpauschale02.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(1L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("LU0629459743"), hasWkn("A1JA1R"), hasTicker(null), //
                        hasName("UBS(L)FS-MSCI WLD SOC.RSP.UETF NAMENS-ANTEILE (USD) A-DIS O.N"), //
                        hasCurrencyCode("EUR"))));

        // check skipped item
        assertThat(results, hasItem(skippedItem( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        taxes( //
                                        hasDate("2024-01-02T00:00"), hasShares(8.781), //
                                        hasSource("Vorabpauschale02.txt"), //
                                        hasNote("Abrechnungsnr. 51265850630"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testVorabpauschale03()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "Vorabpauschale03.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(0L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(1L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin("DE0005933923"), hasWkn("593392"), hasTicker(null), //
                        hasName("ISHARES MDAX UCITS ETF DE"), //
                        hasCurrencyCode("EUR"))));

        // check skipped item
        assertThat(results, hasItem(skippedItem( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        taxes( //
                                        hasDate("2024-01-02T00:00"), hasShares(12.2335), //
                                        hasSource("Vorabpauschale03.txt"), //
                                        hasNote("Abrechnungsnr. 51299965770"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testDividendeStorno01()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "DividendeStorno01.txt"), errors);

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
                        hasIsin("DE000A0D8QZ7"), hasWkn(null), hasTicker(null), //
                        hasName("iSh.ST.Euro.Small 200 U.ETF DE Inhaber-Anteile"), //
                        hasCurrencyCode("EUR"))));

        // check cancellation (Storno) transaction
        assertThat(results, hasItem(withFailureMessage( //
                        Messages.MsgErrorTransactionOrderCancellationUnsupported, //
                        dividend( //
                                        hasDate("2016-06-15"), hasExDate("2016-06-15"), hasShares(84.092), //
                                        hasSource("DividendeStorno01.txt"), //
                                        hasNote("Abrechnungs-Nr. 60667425 | Ertrag für 2015/16 (20,24 EUR)"), //
                                        hasAmount("EUR", 20.24), hasGrossValue("EUR", 20.28), //
                                        hasTaxes("EUR", 0.04), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testDividendeStorno02()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "DividendeStorno02.txt"), errors);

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
                        hasIsin("DE0002635281"), hasWkn(null), hasTicker(null), //
                        hasName("iSh.EO ST.Sel.Div.30 U.ETF DE Inhaber-Anteile"), //
                        hasCurrencyCode("EUR"))));

        // check cancellation (Storno) transaction
        assertThat(results, hasItem(withFailureMessage( //
                        Messages.MsgErrorTransactionOrderCancellationUnsupported, //
                        taxRefund( //
                                        hasDate("2018-01-15"), hasShares(195.419), //
                                        hasSource("DividendeStorno02.txt"), //
                                        hasNote("Abrechnungs-Nr. 26495157 | Ertragsthesaurierung für 2017 (20,73 EUR)"), //
                                        hasAmount("EUR", 0.05), hasGrossValue("EUR", 0.05), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testGiroKontoauszug01()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(19L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(1L));
        assertThat(results.size(), is(20));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-03-01"), hasAmount("EUR", 250.00), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-03-01"), hasAmount("EUR", 35.50), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-03-03"), hasAmount("EUR", 91.80), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-03-06"), hasAmount("EUR", 32.00), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-03-06"), hasAmount("EUR", 30.00), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-03-08"), hasAmount("EUR", 4000.00), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-03-08"), hasAmount("EUR", 30.00), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-03-14"), hasAmount("EUR", 10.00), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-03-14"), hasAmount("EUR", 8.60), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-03-20"), hasAmount("EUR", 224.00), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-03-20"), hasAmount("EUR", 189.90), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-03-21"), hasAmount("EUR", 70.87), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-03-23"), hasAmount("EUR", 90.18), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-03-23"), hasAmount("EUR", 189.90), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-03-27"), hasAmount("EUR", 181.00), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-03-28"), hasAmount("EUR", 8.60), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-03-30"), hasAmount("EUR", 1000.00), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-03-30"), hasAmount("EUR", 2566.63), //
                        hasSource("GiroKontoauszug01.txt"), hasNote("Lohn, Gehalt, Rente"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2023-03-31"), //
                        hasSource("GiroKontoauszug01.txt"), //
                        hasNote("Entgelte vom 01.03.2023 bis 31.03.2023"), //
                        hasAmount("EUR", 5.40), hasGrossValue("EUR", 5.40), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check skipped item
        assertThat(results, hasItem(skippedItem( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        interest( //
                                        hasDate("2023-03-31"), hasShares(0.00), //
                                        hasSource("GiroKontoauszug01.txt"), //
                                        hasNote("Abrechnungszeitraum vom 01.01.2023 bis 31.03.2023"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testGiroKontoauszug02()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug02.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(16L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(16));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-03-02"), hasAmount("EUR", 260.00), //
                        hasSource("GiroKontoauszug02.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-03-02"), hasAmount("EUR", 175.00), //
                        hasSource("GiroKontoauszug02.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-03-02"), hasAmount("EUR", 34.50), //
                        hasSource("GiroKontoauszug02.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-03-04"), hasAmount("EUR", 8.60), //
                        hasSource("GiroKontoauszug02.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-03-09"), hasAmount("EUR", 1000.00), //
                        hasSource("GiroKontoauszug02.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-03-09"), hasAmount("EUR", 490.00), //
                        hasSource("GiroKontoauszug02.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-03-09"), hasAmount("EUR", 59.96), //
                        hasSource("GiroKontoauszug02.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-03-12"), hasAmount("EUR", 500.00), //
                        hasSource("GiroKontoauszug02.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-03-19"), hasAmount("EUR", 224.00), //
                        hasSource("GiroKontoauszug02.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-03-19"), hasAmount("EUR", 8.60), //
                        hasSource("GiroKontoauszug02.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-03-30"), hasAmount("EUR", 3.15), //
                        hasSource("GiroKontoauszug02.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-03-30"), hasAmount("EUR", 2352.37), //
                        hasSource("GiroKontoauszug02.txt"), hasNote("Lohn, Gehalt, Rente"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-03-31"), hasAmount("EUR", 1500.00), //
                        hasSource("GiroKontoauszug02.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-03-31"), hasAmount("EUR", 6.99), //
                        hasSource("GiroKontoauszug02.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2020-03-31"), //
                        hasSource("GiroKontoauszug02.txt"), //
                        hasNote("Entgelte vom 29.02.2020 bis 31.03.2020"), //
                        hasAmount("EUR", 4.70), hasGrossValue("EUR", 4.70), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(interestCharge( //
                        hasDate("2020-03-31"), //
                        hasSource("GiroKontoauszug02.txt"), //
                        hasNote("Abrechnungszeitraum vom 01.01.2020 bis 31.03.2020"), //
                        hasAmount("EUR", 0.66), hasGrossValue("EUR", 0.66), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug03()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug03.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(7L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(1L));
        assertThat(results.size(), is(8));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-09-15"), hasAmount("EUR", 39.52), //
                        hasSource("GiroKontoauszug03.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-09-21"), hasAmount("EUR", 28.68), //
                        hasSource("GiroKontoauszug03.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-09-25"), hasAmount("EUR", 9.75), //
                        hasSource("GiroKontoauszug03.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-09-28"), hasAmount("EUR", 3830.16), //
                        hasSource("GiroKontoauszug03.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-09-29"), hasAmount("EUR", 2343.22), //
                        hasSource("GiroKontoauszug03.txt"), hasNote("Lohn, Gehalt, Rente"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-09-30"), hasAmount("EUR", 500.00), //
                        hasSource("GiroKontoauszug03.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2020-09-30"), //
                        hasSource("GiroKontoauszug03.txt"), //
                        hasNote("Entgelte vom 01.09.2020 bis 30.09.2020"), //
                        hasAmount("EUR", 3.20), hasGrossValue("EUR", 3.20), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check skipped item
        assertThat(results, hasItem(skippedItem( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        interest( //
                                        hasDate("2020-09-30"), hasShares(0.00), //
                                        hasSource("GiroKontoauszug03.txt"), //
                                        hasNote("Abrechnungszeitraum vom 01.07.2020 bis 30.09.2020"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testGiroKontoauszug04()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug04.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(12L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(12));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-08-05"), hasAmount("EUR", 10.49), //
                        hasSource("GiroKontoauszug04.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-08-06"), hasAmount("EUR", 40.99), //
                        hasSource("GiroKontoauszug04.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-08-07"), hasAmount("EUR", 8.60), //
                        hasSource("GiroKontoauszug04.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-08-09"), hasAmount("EUR", 180.99), //
                        hasSource("GiroKontoauszug04.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-08-09"), hasAmount("EUR", 14.38), //
                        hasSource("GiroKontoauszug04.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-08-14"), hasAmount("EUR", 13.20), //
                        hasSource("GiroKontoauszug04.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-08-16"), hasAmount("EUR", 12.37), //
                        hasSource("GiroKontoauszug04.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-08-19"), hasAmount("EUR", 4.60), //
                        hasSource("GiroKontoauszug04.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-08-21"), hasAmount("EUR", 2000.00), //
                        hasSource("GiroKontoauszug04.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-08-27"), hasAmount("EUR", 3.60), //
                        hasSource("GiroKontoauszug04.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2019-08-29"), hasAmount("EUR", 4684.55), //
                        hasSource("GiroKontoauszug04.txt"), hasNote("Lohn, Gehalt, Rente"))));

        // assert transaction
        assertThat(results, hasItem(fee(hasDate("2019-08-30"), hasAmount("EUR", 5.60), //
                        hasSource("GiroKontoauszug04.txt"), hasNote("Entgelte vom 01.08.2019 bis 30.08.2019"))));
    }

    @Test
    public void testGiroKontoauszug05()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug05.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(3L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(3));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-03-01"), hasAmount("EUR", 119.00), //
                        hasSource("GiroKontoauszug05.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-03-01"), hasAmount("EUR", 130.00), //
                        hasSource("GiroKontoauszug05.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(fee(hasDate("2016-02-29"), hasAmount("EUR", 4.40), //
                        hasSource("GiroKontoauszug05.txt"), hasNote("Entgelte vom 30.01.2016 bis 29.02.2016"))));
    }

    @Test
    public void testGiroKontoauszug06()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug06.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(2L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2017-04-06"), hasAmount("EUR", 3000.00), //
                        hasSource("GiroKontoauszug06.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(fee(hasDate("2017-03-31"), hasAmount("EUR", 4.40), //
                        hasSource("GiroKontoauszug06.txt"), hasNote("Entgelte vom 01.03.2017 bis 31.03.2017"))));
    }

    @Test
    public void testGiroKontoauszug07()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug07.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(2L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-11-22"), hasAmount("EUR", 17.95), //
                        hasSource("GiroKontoauszug07.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-11-29"), hasAmount("EUR", 896.91), //
                        hasSource("GiroKontoauszug07.txt"), hasNote("Lohn, Gehalt, Rente"))));
    }

    @Test
    public void testGiroKontoauszug08()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug08.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(4L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(1L));
        assertThat(results.size(), is(5));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2018-12-04"), hasAmount("EUR", 33.40), //
                        hasSource("GiroKontoauszug08.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2018-12-06"), hasAmount("EUR", 330.37), //
                        hasSource("GiroKontoauszug08.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2018-12-27"), hasAmount("EUR", 1111.11), //
                        hasSource("GiroKontoauszug08.txt"), hasNote("Lohn, Gehalt, Rente"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2018-12-28"), //
                        hasSource("GiroKontoauszug08.txt"), //
                        hasNote("Entgelte vom 01.12.2018 bis 28.12.2018"), //
                        hasAmount("EUR", 4.40), hasGrossValue("EUR", 4.40), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check skipped item
        assertThat(results, hasItem(skippedItem( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        interest( //
                                        hasDate("2018-12-31"), hasShares(0.00), //
                                        hasSource("GiroKontoauszug08.txt"), //
                                        hasNote("Abrechnungszeitraum vom 01.10.2018 bis 31.12.2018"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testGiroKontoauszug09()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug09.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(2L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(1L));
        assertThat(results.size(), is(3));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2019-12-27"), hasAmount("EUR", 1111.11), //
                        hasSource("GiroKontoauszug09.txt"), hasNote("Lohn, Gehalt, Rente"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2019-12-30"), //
                        hasSource("GiroKontoauszug09.txt"), //
                        hasNote("Entgelte vom 30.11.2019 bis 30.12.2019"), //
                        hasAmount("EUR", 6.20), hasGrossValue("EUR", 6.20), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check skipped item
        assertThat(results, hasItem(skippedItem( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        interest( //
                                        hasDate("2019-12-31"), hasShares(0.00), //
                                        hasSource("GiroKontoauszug09.txt"), //
                                        hasNote("Abrechnungszeitraum vom 01.10.2019 bis 31.12.2019"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testGiroKontoauszug10()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug10.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(6L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(1L));
        assertThat(results.size(), is(7));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2014-06-30"), hasAmount("EUR", 14.99), //
                        hasSource("GiroKontoauszug10.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2014-06-30"), hasAmount("EUR", 400.00), //
                        hasSource("GiroKontoauszug10.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2014-07-01"), hasAmount("EUR", 119.00), //
                        hasSource("GiroKontoauszug10.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2014-07-01"), hasAmount("EUR", 28.50), //
                        hasSource("GiroKontoauszug10.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2014-07-07"), hasAmount("EUR", 500.00), //
                        hasSource("GiroKontoauszug10.txt"), hasNote("Geldautomat"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2014-06-30"), //
                        hasSource("GiroKontoauszug10.txt"), //
                        hasNote("Entgelte vom 31.05.2014 bis 30.06.2014"), //
                        hasAmount("EUR", 4.05), hasGrossValue("EUR", 4.05), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check skipped item
        assertThat(results, hasItem(skippedItem( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        interest( //
                                        hasDate("2014-06-30"), hasShares(0.00), //
                                        hasSource("GiroKontoauszug10.txt"), //
                                        hasNote("Abrechnungszeitraum vom 01.04.2014 bis 30.06.2014"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testGiroKontoauszug11()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug11.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(2L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(1L));
        assertThat(results.size(), is(3));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2015-06-23"), hasAmount("EUR", 500.00), //
                        hasSource("GiroKontoauszug11.txt"), hasNote("Barumsatz"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2015-06-30"), //
                        hasSource("GiroKontoauszug11.txt"), //
                        hasNote("Entgelte vom 30.05.2015 bis 30.06.2015"), //
                        hasAmount("EUR", 3.55), hasGrossValue("EUR", 3.55), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check skipped item
        assertThat(results, hasItem(skippedItem( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        interest( //
                                        hasDate("2015-06-30"), hasShares(0.00), //
                                        hasSource("GiroKontoauszug11.txt"), //
                                        hasNote("Abrechnungszeitraum vom 01.04.2015 bis 30.06.2015"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testGiroKontoauszug12()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug12.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(9L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(9));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2018-04-24"), hasAmount("EUR", 87.59), //
                        hasSource("GiroKontoauszug12.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2018-04-27"), hasAmount("EUR", 1111.11), //
                        hasSource("GiroKontoauszug12.txt"), hasNote("Lohn, Gehalt, Rente"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2018-04-30"), hasAmount("EUR", 400.00), //
                        hasSource("GiroKontoauszug12.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2018-04-30"), hasAmount("EUR", 91.35), //
                        hasSource("GiroKontoauszug12.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2018-05-02"), hasAmount("EUR", 260.00), //
                        hasSource("GiroKontoauszug12.txt"), hasNote("Basislastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2018-05-02"), hasAmount("EUR", 33.48), //
                        hasSource("GiroKontoauszug12.txt"), hasNote("Basislastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2018-05-03"), hasAmount("EUR", 4000.00), //
                        hasSource("GiroKontoauszug12.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2018-05-03"), hasAmount("EUR", 11.90), //
                        hasSource("GiroKontoauszug12.txt"), hasNote("Basislastschrift"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2018-04-30"), //
                        hasSource("GiroKontoauszug12.txt"), //
                        hasNote("Entgelte vom 30.03.2018 bis 30.04.2018"), //
                        hasAmount("EUR", 4.40), hasGrossValue("EUR", 4.40), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug13()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug13.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(3L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(3));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2017-01-23"), hasAmount("EUR", 303.70), //
                        hasSource("GiroKontoauszug13.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2017-02-01"), //
                        hasSource("GiroKontoauszug13.txt"), //
                        hasNote("sonstige Entgelte"), //
                        hasAmount("EUR", 5.00), hasGrossValue("EUR", 5.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2017-01-31"), //
                        hasSource("GiroKontoauszug13.txt"), //
                        hasNote("Entgelte vom 31.12.2016 bis 31.01.2017"), //
                        hasAmount("EUR", 4.10), hasGrossValue("EUR", 4.10), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug14()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug14.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(7L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(7));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-01-14"), hasAmount("EUR", 5.71), //
                        hasSource("GiroKontoauszug14.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-01-14"), hasAmount("EUR", 7.90), //
                        hasSource("GiroKontoauszug14.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-01-15"), hasAmount("EUR", 29.70), //
                        hasSource("GiroKontoauszug14.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-01-22"), hasAmount("EUR", 483.99), //
                        hasSource("GiroKontoauszug14.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-01-25"), hasAmount("EUR", 304.02), //
                        hasSource("GiroKontoauszug14.txt"), hasNote("sonstige Buchung"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-01-28"), hasAmount("EUR", 1981.40), //
                        hasSource("GiroKontoauszug14.txt"), hasNote("Lohn, Gehalt, Rente"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-01-28"), hasAmount("EUR", 420.25), //
                        hasSource("GiroKontoauszug14.txt"), hasNote("Zahlungseingang"))));
    }

    @Test
    public void testGiroKontoauszug15()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug15.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(8L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(1L));
        assertThat(results.size(), is(9));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-03-04"), hasAmount("EUR", 3000.00), //
                        hasSource("GiroKontoauszug15.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-03-05"), hasAmount("EUR", 2200.00), //
                        hasSource("GiroKontoauszug15.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-03-18"), hasAmount("EUR", 750.00), //
                        hasSource("GiroKontoauszug15.txt"), hasNote("Bargeldauszahlung (Debitkarte)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-03-18"), hasAmount("EUR", 64.71), //
                        hasSource("GiroKontoauszug15.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-03-18"), hasAmount("EUR", 25.75), //
                        hasSource("GiroKontoauszug15.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2019-03-22"), hasAmount("EUR", 2092.00), //
                        hasSource("GiroKontoauszug15.txt"), hasNote("Bargeldeinzahlung"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2019-03-28"), hasAmount("EUR", 25.75), //
                        hasSource("GiroKontoauszug15.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2019-03-29"), //
                        hasSource("GiroKontoauszug15.txt"), //
                        hasNote("Entgelte vom 01.03.2019 bis 29.03.2019"), //
                        hasAmount("EUR", 5.00), hasGrossValue("EUR", 5.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check skipped item
        assertThat(results, hasItem(skippedItem( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        interest( //
                                        hasDate("2019-03-31"), hasShares(0.00), //
                                        hasSource("GiroKontoauszug15.txt"), //
                                        hasNote("Abrechnungszeitraum vom 01.01.2019 bis 31.03.2019"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testGiroKontoauszug16()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug16.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(15L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(15));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-11-02"), hasAmount("EUR", 600.00), //
                        hasSource("GiroKontoauszug16.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-11-02"), hasAmount("EUR", 34.50), //
                        hasSource("GiroKontoauszug16.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-11-08"), hasAmount("EUR", 1000.00), //
                        hasSource("GiroKontoauszug16.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-11-16"), hasAmount("EUR", 57.30), //
                        hasSource("GiroKontoauszug16.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-11-16"), hasAmount("EUR", 8.30), //
                        hasSource("GiroKontoauszug16.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-11-23"), hasAmount("EUR", 86.39), //
                        hasSource("GiroKontoauszug16.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-11-23"), hasAmount("EUR", 12.34), //
                        hasSource("GiroKontoauszug16.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-11-24"), hasAmount("EUR", 73.73), //
                        hasSource("GiroKontoauszug16.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-11-29"), hasAmount("EUR", 250.00), //
                        hasSource("GiroKontoauszug16.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-11-29"), hasAmount("EUR", 10.00), //
                        hasSource("GiroKontoauszug16.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-11-29"), hasAmount("EUR", 3499.31), //
                        hasSource("GiroKontoauszug16.txt"), hasNote("Lohn, Gehalt, Rente"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-11-30"), hasAmount("EUR", 1000.00), //
                        hasSource("GiroKontoauszug16.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-11-30"), hasAmount("EUR", 600.00), //
                        hasSource("GiroKontoauszug16.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-11-30"), hasAmount("EUR", 10.96), //
                        hasSource("GiroKontoauszug16.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2021-11-30"), //
                        hasSource("GiroKontoauszug16.txt"), //
                        hasNote("Entgelte vom 30.10.2021 bis 30.11.2021"), //
                        hasAmount("EUR", 5.10), hasGrossValue("EUR", 5.10), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug17()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug17.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(8L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(1L));
        assertThat(results.size(), is(9));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-12-09"), hasAmount("EUR", 10.00), //
                        hasSource("GiroKontoauszug17.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-12-12"), hasAmount("EUR", 98.07), //
                        hasSource("GiroKontoauszug17.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-12-27"), hasAmount("EUR", 250.00), //
                        hasSource("GiroKontoauszug17.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2022-12-28"), hasAmount("EUR", 23.35), //
                        hasSource("GiroKontoauszug17.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2022-12-29"), hasAmount("EUR", 3088.20), //
                        hasSource("GiroKontoauszug17.txt"), hasNote("Lohn, Gehalt, Rente"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-12-30"), hasAmount("EUR", 600.00), //
                        hasSource("GiroKontoauszug17.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2022-12-30"), //
                        hasSource("GiroKontoauszug17.txt"), //
                        hasNote("Entgelte vom 01.12.2022 bis 30.12.2022"), //
                        hasAmount("EUR", 4.60), hasGrossValue("EUR", 4.60), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2022-12-28"), //
                        hasSource("GiroKontoauszug17.txt"), //
                        hasNote("Auslandszahlungsverkehr"), //
                        hasAmount("EUR", 10.00), hasGrossValue("EUR", 10.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check skipped item
        assertThat(results, hasItem(skippedItem( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        interest( //
                                        hasDate("2022-12-31"), hasShares(0.00), //
                                        hasSource("GiroKontoauszug17.txt"), //
                                        hasNote("Abrechnungszeitraum vom 01.10.2022 bis 31.12.2022"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testGiroKontoauszug18()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug18.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(2L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2008-07-08"), hasAmount("EUR", 103.75), //
                        hasSource("GiroKontoauszug18.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2008-07-08"), hasAmount("EUR", 100.00), //
                        hasSource("GiroKontoauszug18.txt"), hasNote("Zahlungseingang"))));
    }

    @Test
    public void testGiroKontoauszug19()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug19.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(11L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(11));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2008-09-24"), hasAmount("EUR", 72.00), //
                        hasSource("GiroKontoauszug19.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2008-09-25"), hasAmount("EUR", 259.85), //
                        hasSource("GiroKontoauszug19.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2008-09-25"), hasAmount("EUR", 21.98), //
                        hasSource("GiroKontoauszug19.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2008-09-29"), hasAmount("EUR", 418.16), //
                        hasSource("GiroKontoauszug19.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2008-09-29"), hasAmount("EUR", 227.21), //
                        hasSource("GiroKontoauszug19.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2008-09-30"), hasAmount("EUR", 12.00), //
                        hasSource("GiroKontoauszug19.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2008-09-30"), hasAmount("EUR", 1111.06), //
                        hasSource("GiroKontoauszug19.txt"), hasNote("Lohn, Gehalt, Rente"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2008-10-02"), hasAmount("EUR", 39.00), //
                        hasSource("GiroKontoauszug19.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2008-10-02"), hasAmount("EUR", 13.28), //
                        hasSource("GiroKontoauszug19.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2008-10-06"), hasAmount("EUR", 356.25), //
                        hasSource("GiroKontoauszug19.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(interestCharge( //
                        hasDate("2008-09-30"), //
                        hasSource("GiroKontoauszug19.txt"), //
                        hasNote("Abrechnungszeitraum vom 01.07.2008 bis 30.09.2008"), //
                        hasAmount("EUR", 0.15), hasGrossValue("EUR", 0.15), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug20()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug20.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(4L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(4));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2015-08-31"), hasAmount("EUR", 54.69), //
                        hasSource("GiroKontoauszug20.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2015-09-01"), hasAmount("EUR", 29.50), //
                        hasSource("GiroKontoauszug20.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2015-09-01"), hasAmount("EUR", 200.00), //
                        hasSource("GiroKontoauszug20.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2015-08-31"), //
                        hasSource("GiroKontoauszug20.txt"), //
                        hasNote("Entgelte vom 01.08.2015 bis 31.08.2015"), //
                        hasAmount("EUR", 6.20), hasGrossValue("EUR", 6.20), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug21()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug21.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(4L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(4));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2014-12-01"), hasAmount("EUR", 400.00), //
                        hasSource("GiroKontoauszug21.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2014-12-01"), hasAmount("EUR", 119.00), //
                        hasSource("GiroKontoauszug21.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2014-12-01"), hasAmount("EUR", 28.50), //
                        hasSource("GiroKontoauszug21.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2014-11-28"), //
                        hasSource("GiroKontoauszug21.txt"), //
                        hasNote("Entgelte vom 01.11.2014 bis 28.11.2014"), //
                        hasAmount("EUR", 3.55 - 1.80), hasGrossValue("EUR", 3.55 - 1.80), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug22()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug22.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(3L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(3));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2012-11-26"), hasAmount("EUR", 440.00), //
                        hasSource("GiroKontoauszug22.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2012-11-30"), hasAmount("EUR", 1111.110), //
                        hasSource("GiroKontoauszug22.txt"), hasNote("Lohn, Gehalt, Rente"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2012-11-30"), //
                        hasSource("GiroKontoauszug22.txt"), //
                        hasNote("Entgelte vom 01.11.2012 bis 30.11.2012"), //
                        hasAmount("EUR", 4.30 - 1.80), hasGrossValue("EUR", 4.30 - 1.80), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug23()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug23.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(3L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(3));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2013-12-27"), hasAmount("EUR", 187.20), //
                        hasSource("GiroKontoauszug23.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2013-12-30"), //
                        hasSource("GiroKontoauszug23.txt"), //
                        hasNote("Entgelte vom 30.11.2013 bis 30.12.2013"), //
                        hasAmount("EUR", 5.30), hasGrossValue("EUR", 5.30), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(interestCharge( //
                        hasDate("2013-12-31"), //
                        hasSource("GiroKontoauszug23.txt"), //
                        hasNote("Abrechnungszeitraum vom 01.10.2013 bis 31.12.2013"), //
                        hasAmount("EUR", 0.74), hasGrossValue("EUR", 0.74), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug24()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug24.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(2L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(1L));
        assertThat(results.size(), is(3));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2012-12-17"), hasAmount("EUR", 750.00), //
                        hasSource("GiroKontoauszug24.txt"), hasNote("Geldautomat"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2012-12-28"), //
                        hasSource("GiroKontoauszug24.txt"), //
                        hasNote("Entgelte vom 01.12.2012 bis 28.12.2012"), //
                        hasAmount("EUR", 4.30 - 1.80), hasGrossValue("EUR", 4.30 - 1.80), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check skipped item
        assertThat(results, hasItem(skippedItem( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        interest( //
                                        hasDate("2012-12-31"), hasShares(0.00), //
                                        hasSource("GiroKontoauszug24.txt"), //
                                        hasNote("Abrechnungszeitraum vom 01.10.2012 bis 31.12.2012"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testGiroKontoauszug25()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug25.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(9L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(1L));
        assertThat(results.size(), is(10));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2011-06-24"), hasAmount("EUR", 35.00), //
                        hasSource("GiroKontoauszug25.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2011-06-27"), hasAmount("EUR", 223.32), //
                        hasSource("GiroKontoauszug25.txt"), hasNote("Eigene Kreditkartenabrechnung"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2011-06-27"), hasAmount("EUR", 44.00), //
                        hasSource("GiroKontoauszug25.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2011-06-30"), hasAmount("EUR", 1111.11), //
                        hasSource("GiroKontoauszug25.txt"), hasNote("Lohn, Gehalt, Rente"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2011-06-30"), hasAmount("EUR", 254.00), //
                        hasSource("GiroKontoauszug25.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2011-07-01"), hasAmount("EUR", 400.00), //
                        hasSource("GiroKontoauszug25.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2011-07-01"), hasAmount("EUR", 26.00), //
                        hasSource("GiroKontoauszug25.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2011-07-04"), hasAmount("EUR", 2100.00), //
                        hasSource("GiroKontoauszug25.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2011-06-30"), //
                        hasSource("GiroKontoauszug25.txt"), //
                        hasNote("Entgelte vom 01.06.2011 bis 30.06.2011"), //
                        hasAmount("EUR", 4.05), hasGrossValue("EUR", 4.05), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check skipped item
        assertThat(results, hasItem(skippedItem( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        interest( //
                                        hasDate("2011-06-30"), hasShares(0.00), //
                                        hasSource("GiroKontoauszug25.txt"), //
                                        hasNote("Abrechnungszeitraum vom 01.04.2011 bis 30.06.2011"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testGiroKontoauszug26()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug26.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(5L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(5));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2011-06-15"), hasAmount("EUR", 33.43), //
                        hasSource("GiroKontoauszug26.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2011-06-16"), hasAmount("EUR", 260.95), //
                        hasSource("GiroKontoauszug26.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2011-06-20"), hasAmount("EUR", 40.20), //
                        hasSource("GiroKontoauszug26.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2011-06-20"), hasAmount("EUR", 9.85), //
                        hasSource("GiroKontoauszug26.txt"), hasNote("entgeltfreie Buchung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2011-06-21"), hasAmount("EUR", 65.28), //
                        hasSource("GiroKontoauszug26.txt"), hasNote("Kartenzahlung"))));
    }

    @Test
    public void testGiroKontoauszug27()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug27.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(3L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(3));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2012-09-18"), hasAmount("EUR", 200.00), //
                        hasSource("GiroKontoauszug27.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2012-09-24"), hasAmount("EUR", 119.73), //
                        hasSource("GiroKontoauszug27.txt"), hasNote("Scheckeinzug"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2012-08-31"), //
                        hasSource("GiroKontoauszug27.txt"), //
                        hasNote("Entgelte vom 01.08.2012 bis 31.08.2012"), //
                        hasAmount("EUR", 4.55), hasGrossValue("EUR", 4.55), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug28()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug28.txt"), errors);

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
        assertThat(results, hasItem(deposit(hasDate("2011-05-10"), hasAmount("EUR", 35.00), //
                        hasSource("GiroKontoauszug28.txt"), hasNote("SEPA Gutschrift"))));
    }

    @Test
    public void testGiroKontoauszug29()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug29.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(28L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(28));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-05-03"), hasAmount("EUR", 400.00), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-05-03"), hasAmount("EUR", 300.00), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-05-03"), hasAmount("EUR", 198.33), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-05-03"), hasAmount("EUR", 25.00), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-05-03"), hasAmount("EUR", 242.49), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-05-06"), hasAmount("EUR", 330.14), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-05-07"), hasAmount("EUR", 7.00), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-05-07"), hasAmount("EUR", 77.00), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-05-07"), hasAmount("EUR", 197.35), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-05-10"), hasAmount("EUR", 42.00), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-05-10"), hasAmount("EUR", 43.48), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-05-10"), hasAmount("EUR", 90.00), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-05-10"), hasAmount("EUR", 1701.89), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-05-09"), hasAmount("EUR", 2000.00), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Bargeldeinzahlung SB"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-05-11"), hasAmount("EUR", 136.14), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-05-11"), hasAmount("EUR", 121.65), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-05-11"), hasAmount("EUR", 16.60), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-05-17"), hasAmount("EUR", 59.97), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-05-17"), hasAmount("EUR", 15.00), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-05-20"), hasAmount("EUR", 99.04), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-05-20"), hasAmount("EUR", 216.06), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-05-26"), hasAmount("EUR", 216.06), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-05-28"), hasAmount("EUR", 55.00), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-05-31"), hasAmount("EUR", 45.98), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-05-31"), hasAmount("EUR", 26.69), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-05-31"), hasAmount("EUR", 25.20), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-05-31"), hasAmount("EUR", 125.00), //
                        hasSource("GiroKontoauszug29.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2021-05-31"), //
                        hasSource("GiroKontoauszug29.txt"), //
                        hasNote("Entgelte vom 01.05.2021 bis 31.05.2021"), //
                        hasAmount("EUR", 8.50), hasGrossValue("EUR", 8.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug30()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug30.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(40L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(40));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-01"), hasAmount("EUR", 400.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-01"), hasAmount("EUR", 300.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-01"), hasAmount("EUR", 72.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-01"), hasAmount("EUR", 67.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-01"), hasAmount("EUR", 41.03), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-01"), hasAmount("EUR", 25.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-01"), hasAmount("EUR", 9.99), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-01"), hasAmount("EUR", 100.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-01"), hasAmount("EUR", 100.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-01"), hasAmount("EUR", 242.49), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-06"), hasAmount("EUR", 104.99), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-06"), hasAmount("EUR", 43.82), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-06"), hasAmount("EUR", 50.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-06"), hasAmount("EUR", 78.21), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-07"), hasAmount("EUR", 212.90), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-08"), hasAmount("EUR", 1651.64), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-09"), hasAmount("EUR", 76.43), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-09"), hasAmount("EUR", 57.99), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-09"), hasAmount("EUR", 150.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-09"), hasAmount("EUR", 1726.81), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-12"), hasAmount("EUR", 42.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-12"), hasAmount("EUR", 50.70), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-12"), hasAmount("EUR", 212.90), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-16"), hasAmount("EUR", 59.97), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-19"), hasAmount("EUR", 15.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-19"), hasAmount("EUR", 6000.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-20"), hasAmount("EUR", 24.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-20"), hasAmount("EUR", 15.44), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-21"), hasAmount("EUR", 10668.97), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-21"), hasAmount("EUR", 40.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-22"), hasAmount("EUR", 3.05), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-22"), hasAmount("EUR", 32.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-23"), hasAmount("EUR", 135.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-23"), hasAmount("EUR", 30.00), //
                        hasSource("GiroKontoauszug30.txt"),
                        hasNote("Bargeldauszahlung (Debitkarte & Fremd-Geldautomat)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-26"), hasAmount("EUR", 20.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-27"), hasAmount("EUR", 88.12), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-04-28"), hasAmount("EUR", 55.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-29"), hasAmount("EUR", 39.00), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-04-30"), hasAmount("EUR", 136.14), //
                        hasSource("GiroKontoauszug30.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2021-04-30"), //
                        hasSource("GiroKontoauszug30.txt"), //
                        hasNote("Entgelte vom 01.04.2021 bis 30.04.2021"), //
                        hasAmount("EUR", 8.50), hasGrossValue("EUR", 8.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug31()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug31.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(2L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2019-03-30"), hasAmount("EUR", 500.00), //
                        hasSource("GiroKontoauszug31.txt"), hasNote("Bargeldeinzahlung SB"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2019-04-30"), //
                        hasSource("GiroKontoauszug31.txt"), //
                        hasNote("Entgelte vom 30.03.2019 bis 30.04.2019"), //
                        hasAmount("EUR", 8.50), hasGrossValue("EUR", 8.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug32()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug32.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(2L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-06-13"), hasAmount("EUR", 800.00), //
                        hasSource("GiroKontoauszug32.txt"), hasNote("Überweisung Vordruck"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2019-06-28"), //
                        hasSource("GiroKontoauszug32.txt"), //
                        hasNote("Entgelte vom 01.06.2019 bis 28.06.2019"), //
                        hasAmount("EUR", 8.50), hasGrossValue("EUR", 8.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug33()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug33.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(2L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2017-01-20"), hasAmount("EUR", 831.01), //
                        hasSource("GiroKontoauszug33.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2017-01-20"), hasAmount("EUR", 50.00), //
                        hasSource("GiroKontoauszug33.txt"), hasNote("Überweisung"))));
    }

    @Test
    public void testGiroKontoauszug34()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug34.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(3L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(1L));
        assertThat(results.size(), is(4));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-03-21"), hasAmount("EUR", 500.00), //
                        hasSource("GiroKontoauszug34.txt"),
                        hasNote("Bargeldauszahlung (Debitkarte & Fremd-Geldautomat)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2019-03-22"), hasAmount("EUR", 1608.00), //
                        hasSource("GiroKontoauszug34.txt"), hasNote("Bargeldeinzahlung"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2019-03-29"), //
                        hasSource("GiroKontoauszug34.txt"), //
                        hasNote("Entgelte vom 01.03.2019 bis 29.03.2019"), //
                        hasAmount("EUR", 8.50), hasGrossValue("EUR", 8.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check skipped item
        assertThat(results, hasItem(skippedItem( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        interest( //
                                        hasDate("2019-03-31"), hasShares(0.00), //
                                        hasSource("GiroKontoauszug34.txt"), //
                                        hasNote("Abrechnungszeitraum vom 01.01.2019 bis 31.03.2019"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testGiroKontoauszug35()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug35.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(39L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(39));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-10-01"), hasAmount("EUR", 200.00), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-10-01"), hasAmount("EUR", 25.00), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-01"), hasAmount("EUR", 44.01), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-01"), hasAmount("EUR", 70.54), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-05"), hasAmount("EUR", 17.31), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-05"), hasAmount("EUR", 51.99), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-05"), hasAmount("EUR", 98.99), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-10-06"), hasAmount("EUR", 1276.87), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-06"), hasAmount("EUR", 71.78), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-08"), hasAmount("EUR", 1664.54), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-09"), hasAmount("EUR", 104.20), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-10-12"), hasAmount("EUR", 42.00), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-10-12"), hasAmount("EUR", 10.00), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-13"), hasAmount("EUR", 34.91), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-13"), hasAmount("EUR", 103.98), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-10-14"), hasAmount("EUR", 0.01), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-14"), hasAmount("EUR", 10.00), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-14"), hasAmount("EUR", 41.20), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-14"), hasAmount("EUR", 51.20), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-14"), hasAmount("EUR", 55.00), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-10-15"), hasAmount("EUR", 52.90), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-10-15"), hasAmount("EUR", 19.49), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-10-15"), hasAmount("EUR", 11.54), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-10-15"), hasAmount("EUR", 9.24), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-16"), hasAmount("EUR", 24.00), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-20"), hasAmount("EUR", 22.49), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-10-21"), hasAmount("EUR", 34.98), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-10-23"), hasAmount("EUR", 11.00), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-26"), hasAmount("EUR", 7.00), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-10-27"), hasAmount("EUR", 34.10), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-27"), hasAmount("EUR", 12.99), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-27"), hasAmount("EUR", 171.75), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-27"), hasAmount("EUR", 350.00), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-10-28"), hasAmount("EUR", 9.35), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-10-28"), hasAmount("EUR", 8.87), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-10-28"), hasAmount("EUR", 4.60), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-10-28"), hasAmount("EUR", 5.00), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-10-29"), hasAmount("EUR", 127.19), //
                        hasSource("GiroKontoauszug35.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2020-10-30"), //
                        hasSource("GiroKontoauszug35.txt"), //
                        hasNote("Entgelte vom 01.10.2020 bis 30.10.2020"), //
                        hasAmount("EUR", 8.50), hasGrossValue("EUR", 8.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug36()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug36.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(27L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(27));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-03"), hasAmount("EUR", 455.00), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-03"), hasAmount("EUR", 300.00), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-03"), hasAmount("EUR", 45.90), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-03"), hasAmount("EUR", 43.00), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-03"), hasAmount("EUR", 25.00), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-07-03"), hasAmount("EUR", 242.49), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-07-04"), hasAmount("EUR", 15.00), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-06"), hasAmount("EUR", 1372.04), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-06"), hasAmount("EUR", 6.01), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-07-07"), hasAmount("EUR", 74.59), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-10"), hasAmount("EUR", 42.00), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-10"), hasAmount("EUR", 30.52), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-13"), hasAmount("EUR", 4833.87), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-07-13"), hasAmount("EUR", 2028.01), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-14"), hasAmount("EUR", 52.97), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-17"), hasAmount("EUR", 2000.00), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-07-17"), hasAmount("EUR", 15.00), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-20"), hasAmount("EUR", 99.04), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-07-21"), hasAmount("EUR", 450.34), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-24"), hasAmount("EUR", 50.00), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-26"), hasAmount("EUR", 13.00), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-07-26"), hasAmount("EUR", 50.00), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2023-07-26"), hasAmount("EUR", 70.00), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-27"), hasAmount("EUR", 9000.00), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Bargeldauszahlung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-28"), hasAmount("EUR", 151.32), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2023-07-31"), hasAmount("EUR", 3.50), //
                        hasSource("GiroKontoauszug36.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2023-07-31"), //
                        hasSource("GiroKontoauszug36.txt"), //
                        hasNote("Entgelte vom 01.07.2023 bis 31.07.2023"), //
                        hasAmount("EUR", 8.50), hasGrossValue("EUR", 8.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug38()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug38.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(30L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(30));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2017-11-02"), hasAmount("EUR", 200.00), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-02"), hasAmount("EUR", 100.00), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2017-11-06"), hasAmount("EUR", 200.00), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Geldautomat"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2017-11-06"), hasAmount("EUR", 20.00), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-07"), hasAmount("EUR", 35.00), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-08"), hasAmount("EUR", 1506.42), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-09"), hasAmount("EUR", 16.01), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-09"), hasAmount("EUR", 20.00), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-13"), hasAmount("EUR", 289.00), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2017-11-14"), hasAmount("EUR", 149.95), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2017-11-14"), hasAmount("EUR", 113.57), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2017-11-14"), hasAmount("EUR", 98.73), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-14"), hasAmount("EUR", 5.99), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-14"), hasAmount("EUR", 10.01), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-14"), hasAmount("EUR", 110.00), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-14"), hasAmount("EUR", 16.00), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-16"), hasAmount("EUR", 16.67), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-16"), hasAmount("EUR", 50.00), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2017-11-17"), hasAmount("EUR", 24.99), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-17"), hasAmount("EUR", 5.01), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2017-11-20"), hasAmount("EUR", 165.00), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2017-11-20"), hasAmount("EUR", 16.49), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-21"), hasAmount("EUR", 6.50), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-21"), hasAmount("EUR", 15.00), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-21"), hasAmount("EUR", 25.00), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2017-11-22"), hasAmount("EUR", 990.18), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-23"), hasAmount("EUR", 50.00), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2017-11-24"), hasAmount("EUR", 11.00), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2017-11-27"), hasAmount("EUR", 23.09), //
                        hasSource("GiroKontoauszug38.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2017-11-30"), //
                        hasSource("GiroKontoauszug38.txt"), //
                        hasNote("Entgelte vom 31.10.2017 bis 30.11.2017"), //
                        hasAmount("EUR", 8.50), hasGrossValue("EUR", 8.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug39()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug39.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(14L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(1L));
        assertThat(results.size(), is(15));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-12-02"), hasAmount("EUR", 260.00), //
                        hasSource("GiroKontoauszug39.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-12-02"), hasAmount("EUR", 34.50), //
                        hasSource("GiroKontoauszug39.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-12-05"), hasAmount("EUR", 2000.00), //
                        hasSource("GiroKontoauszug39.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-12-05"), hasAmount("EUR", 5.60), //
                        hasSource("GiroKontoauszug39.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-12-10"), hasAmount("EUR", 33.99), //
                        hasSource("GiroKontoauszug39.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-12-10"), hasAmount("EUR", 22.95), //
                        hasSource("GiroKontoauszug39.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-12-12"), hasAmount("EUR", 5.60), //
                        hasSource("GiroKontoauszug39.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2019-12-12"), hasAmount("EUR", 33.99), //
                        hasSource("GiroKontoauszug39.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-12-13"), hasAmount("EUR", 29.99), //
                        hasSource("GiroKontoauszug39.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-12-18"), hasAmount("EUR", 30.00), //
                        hasSource("GiroKontoauszug39.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-12-20"), hasAmount("EUR", 6.60), //
                        hasSource("GiroKontoauszug39.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-12-27"), hasAmount("EUR", 6.60), //
                        hasSource("GiroKontoauszug39.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2019-12-27"), hasAmount("EUR", 291.48), //
                        hasSource("GiroKontoauszug39.txt"), hasNote("Lohn, Gehalt, Rente"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2019-12-30"), //
                        hasSource("GiroKontoauszug39.txt"), //
                        hasNote("Entgelte vom 30.11.2019 bis 30.12.2019"), //
                        hasAmount("EUR", 6.20), hasGrossValue("EUR", 6.20), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check skipped item
        assertThat(results, hasItem(skippedItem( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        interest( //
                                        hasDate("2019-12-31"), hasShares(0.00), //
                                        hasSource("GiroKontoauszug39.txt"), //
                                        hasNote("Abrechnungszeitraum vom 01.10.2019 bis 31.12.2019"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testGiroKontoauszug40()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug40.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(30L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(1L));
        assertThat(results.size(), is(31));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-01"), hasAmount("EUR", 200.00), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-01"), hasAmount("EUR", 25.00), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-02"), hasAmount("EUR", 8.49), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-06-02"), hasAmount("EUR", 10.00), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-05"), hasAmount("EUR", 1194.77), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-05"), hasAmount("EUR", 80.00), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-08"), hasAmount("EUR", 64.00), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-08"), hasAmount("EUR", 48.27), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-08"), hasAmount("EUR", 25.00), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-06-08"), hasAmount("EUR", 15.00), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-09"), hasAmount("EUR", 140.00), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-09"), hasAmount("EUR", 4.34), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-06-09"), hasAmount("EUR", 652.56), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-10"), hasAmount("EUR", 42.00), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-06-10"), hasAmount("EUR", 620.57), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-06-15"), hasAmount("EUR", 50.00), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-16"), hasAmount("EUR", 19.99), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-06-17"), hasAmount("EUR", 96.27), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-06-18"), hasAmount("EUR", 10.00), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-06-18"), hasAmount("EUR", 12.00), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-06-22"), hasAmount("EUR", 22.49), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-24"), hasAmount("EUR", 37.24), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-25"), hasAmount("EUR", 5.59), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-26"), hasAmount("EUR", 811.19), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-26"), hasAmount("EUR", 34.98), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-06-26"), hasAmount("EUR", 5.85), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-29"), hasAmount("EUR", 351.26), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-06-30"), hasAmount("EUR", 3000.00), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-06-30"), hasAmount("EUR", 990.00), //
                        hasSource("GiroKontoauszug40.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2020-06-30"), //
                        hasSource("GiroKontoauszug40.txt"), //
                        hasNote("Entgelte vom 30.05.2020 bis 30.06.2020"), //
                        hasAmount("EUR", 8.50), hasGrossValue("EUR", 8.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // check skipped item
        assertThat(results, hasItem(skippedItem( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        interest( //
                                        hasDate("2020-06-30"), hasShares(0.00), //
                                        hasSource("GiroKontoauszug40.txt"), //
                                        hasNote("Abrechnungszeitraum vom 01.04.2020 bis 30.06.2020"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testGiroKontoauszug42()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug42.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(43L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(1L));
        assertThat(results.size(), is(44));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-01"), hasAmount("EUR", 1950.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-01"), hasAmount("EUR", 800.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-01"), hasAmount("EUR", 19.99), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-06-01"), hasAmount("EUR", 3890.58), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-02"), hasAmount("EUR", 95.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-06-02"), hasAmount("EUR", 220.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-03"), hasAmount("EUR", 46.11), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-03"), hasAmount("EUR", 22.71), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-03"), hasAmount("EUR", 91.10), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-06"), hasAmount("EUR", 89.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-06"), hasAmount("EUR", 54.15), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-07"), hasAmount("EUR", 42.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-07"), hasAmount("EUR", 7.99), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-06-07"), hasAmount("EUR", 20.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-08"), hasAmount("EUR", 16.49), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-09"), hasAmount("EUR", 64.02), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-06-09"), hasAmount("EUR", 100.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-10"), hasAmount("EUR", 165.32), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-10"), hasAmount("EUR", 48.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-13"), hasAmount("EUR", 161.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-13"), hasAmount("EUR", 20.52), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-14"), hasAmount("EUR", 21.78), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-15"), hasAmount("EUR", 83.10), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-16"), hasAmount("EUR", 50.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-17"), hasAmount("EUR", 12.95), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-20"), hasAmount("EUR", 113.09), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-06-20"), hasAmount("EUR", 374.92), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-21"), hasAmount("EUR", 300.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-21"), hasAmount("EUR", 18.81), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-06-21"), hasAmount("EUR", 796.47), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-22"), hasAmount("EUR", 3.61), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-23"), hasAmount("EUR", 450.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Geldautomat"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-23"), hasAmount("EUR", 235.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-06-26"), hasAmount("EUR", 800.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Barumsatz"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-27"), hasAmount("EUR", 901.72), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-27"), hasAmount("EUR", 400.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-27"), hasAmount("EUR", 300.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-06-27"), hasAmount("EUR", 1140.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-29"), hasAmount("EUR", 4.22), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-06-30"), hasAmount("EUR", 116.12), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2016-05-31"), //
                        hasSource("GiroKontoauszug42.txt"), //
                        hasNote("Entgelte vom 30.04.2016 bis 31.05.2016"), //
                        hasAmount("EUR", 0.50), hasGrossValue("EUR", 0.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2016-06-30"), //
                        hasSource("GiroKontoauszug42.txt"), //
                        hasNote("Entgelte vom 01.06.2016 bis 30.06.2016"), //
                        hasAmount("EUR", 8.50), hasGrossValue("EUR", 8.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-06-30"), hasAmount("EUR", 240.00), //
                        hasSource("GiroKontoauszug42.txt"), hasNote("Barumsatz"))));

        // check skipped item
        assertThat(results, hasItem(skippedItem( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        interest( //
                                        hasDate("2016-06-30"), hasShares(0.00), //
                                        hasSource("GiroKontoauszug42.txt"), //
                                        hasNote("Abrechnungszeitraum vom 01.04.2016 bis 30.06.2016"), //
                                        hasAmount("EUR", 0.00), hasGrossValue("EUR", 0.00), //
                                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00)))));
    }

    @Test
    public void testGiroKontoauszug43()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug43.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(24L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(24));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-01-02"), hasAmount("EUR", 200.00), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-01-02"), hasAmount("EUR", 144.47), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-01-02"), hasAmount("EUR", 25.00), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-01-02"), hasAmount("EUR", 4.60), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-01-03"), hasAmount("EUR", 12.00), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-01-03"), hasAmount("EUR", 5.00), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-01-07"), hasAmount("EUR", 260.78), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-01-07"), hasAmount("EUR", 10.50), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-01-08"), hasAmount("EUR", 64.53), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-01-10"), hasAmount("EUR", 15.00), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-01-10"), hasAmount("EUR", 1641.18), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-01-13"), hasAmount("EUR", 10.00), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-01-13"), hasAmount("EUR", 48.00), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-01-14"), hasAmount("EUR", 5000.00), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-01-15"), hasAmount("EUR", 110.88), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-01-16"), hasAmount("EUR", 19.99), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-01-20"), hasAmount("EUR", 22.00), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-01-20"), hasAmount("EUR", 10.00), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-01-20"), hasAmount("EUR", 22.49), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-01-20"), hasAmount("EUR", 12.00), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-01-21"), hasAmount("EUR", 2.01), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-01-27"), hasAmount("EUR", 34.98), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-01-30"), hasAmount("EUR", 1442.17), //
                        hasSource("GiroKontoauszug43.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2020-01-31"), //
                        hasSource("GiroKontoauszug43.txt"), //
                        hasNote("Entgelte vom 31.12.2019 bis 31.01.2020"), //
                        hasAmount("EUR", 8.50), hasGrossValue("EUR", 8.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug44()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug44.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(34L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(34));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-01"), hasAmount("EUR", 1013.71), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-01"), hasAmount("EUR", 1000.00), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-01"), hasAmount("EUR", 200.00), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-01"), hasAmount("EUR", 25.00), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-07-02"), hasAmount("EUR", 612.50), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-03"), hasAmount("EUR", 55.25), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-06"), hasAmount("EUR", 1024.57), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-07-06"), hasAmount("EUR", 57.06), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-07-06"), hasAmount("EUR", 65.00), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-07-06"), hasAmount("EUR", 393.50), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-08"), hasAmount("EUR", 24.41), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-07-08"), hasAmount("EUR", 1652.56), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-10"), hasAmount("EUR", 42.00), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Dauerauftrag"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-13"), hasAmount("EUR", 181.53), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-13"), hasAmount("EUR", 7.52), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-07-14"), hasAmount("EUR", 181.36), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-07-14"), hasAmount("EUR", 1560.00), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-07-14"), hasAmount("EUR", 14.41), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-15"), hasAmount("EUR", 19.49), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-15"), hasAmount("EUR", 4.98), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-16"), hasAmount("EUR", 100.00), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-20"), hasAmount("EUR", 7.95), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-07-20"), hasAmount("EUR", 4.80), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-07-20"), hasAmount("EUR", 22.49), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-07-20"), hasAmount("EUR", 229.00), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2020-07-21"), hasAmount("EUR", 120.00), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-24"), hasAmount("EUR", 176.20), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-27"), hasAmount("EUR", 34.10), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-27"), hasAmount("EUR", 7.80), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-28"), hasAmount("EUR", 40.00), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-28"), hasAmount("EUR", 5.46), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-30"), hasAmount("EUR", 34.12), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-07-31"), hasAmount("EUR", 17.60), //
                        hasSource("GiroKontoauszug44.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2020-07-31"), //
                        hasSource("GiroKontoauszug44.txt"), //
                        hasNote("Entgelte vom 01.07.2020 bis 31.07.2020"), //
                        hasAmount("EUR", 8.50), hasGrossValue("EUR", 8.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testGiroKontoauszug45()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug45.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(38L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(38));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-02"), hasAmount("EUR", 350.00), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-02"), hasAmount("EUR", 19.99), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-02"), hasAmount("EUR", 13.45), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-02"), hasAmount("EUR", 13.45), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-03"), hasAmount("EUR", 12.00), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-03"), hasAmount("EUR", 13.08), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-03"), hasAmount("EUR", 13.45), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-03"), hasAmount("EUR", 130.00), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-04"), hasAmount("EUR", 83.36), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-04"), hasAmount("EUR", 13.45), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-06"), hasAmount("EUR", 1.60), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-09"), hasAmount("EUR", 55.00), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Kartenzahlung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-10"), hasAmount("EUR", 24.80), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-10"), hasAmount("EUR", 6.00), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-11"), hasAmount("EUR", 58.31), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-11"), hasAmount("EUR", 5.99), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-17"), hasAmount("EUR", 89.98), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Überweisung"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-17"), hasAmount("EUR", 83.10), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-20"), hasAmount("EUR", 50.00), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Geldautomat"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-20"), hasAmount("EUR", 5.99), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-23"), hasAmount("EUR", 13.45), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-23"), hasAmount("EUR", 70.00), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-24"), hasAmount("EUR", 4.99), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-24"), hasAmount("EUR", 12.00), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-25"), hasAmount("EUR", 12.00), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-25"), hasAmount("EUR", 30.48), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-25"), hasAmount("EUR", 5.99), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-25"), hasAmount("EUR", 82.50), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-27"), hasAmount("EUR", 99.00), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-26"), hasAmount("EUR", 12.00), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-30"), hasAmount("EUR", 51.89), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-30"), hasAmount("EUR", 2.79), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-30"), hasAmount("EUR", 26.78), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-30"), hasAmount("EUR", 64.82), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2016-05-31"), hasAmount("EUR", 75.68), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Basis-Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-31"), hasAmount("EUR", 28.01), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-06-01"), hasAmount("EUR", 81.78), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Scheckeinzug"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2016-05-31"), hasAmount("EUR", 106.00), //
                        hasSource("GiroKontoauszug45.txt"), hasNote("Zahlungseingang"))));
    }

    @Test
    public void testKreditKontoauszug01()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "KreditKontoauszug01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(23L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(23));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2022-09-03"), hasAmount("EUR", 1345.61), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-05"), hasAmount("EUR", 3.00), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *LUKASMATHY, 38888899999"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-05"), hasAmount("EUR", 7.62), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *AUTOTEILEGI, 38888899999"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-05"), hasAmount("EUR", 6.54), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("MGP*Vinted 40530371895, L-1125"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-06"), hasAmount("EUR", 12.90), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *ANNA.JAEGER97"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-08"), hasAmount("EUR", 1.99), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *NETFLIX.COM, 38888899999"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-12"), hasAmount("EUR", 5.00), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *BEYMARVIN2001"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-12"), hasAmount("EUR", 0.75), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *F_KLUGE, 38888899999"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-12"), hasAmount("EUR", 1.50), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *POSTCODELOT, 38888899999"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-12"), hasAmount("EUR", 2.40), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("Gutmann am Dutzendteich, Nuernberg"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-12"), hasAmount("EUR", 1.08), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("HEM Tankstelle, Ebersdorf"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-16"), hasAmount("EUR", 5.50), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *MEDPEXVERSA, 38888899999"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-16"), hasAmount("EUR", 15.00), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *LWA24, 38888899999"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-19"), hasAmount("EUR", 9.59), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *EBAY DE, 38888899999"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2022-09-03"), hasAmount("EUR", 20.29), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *EBAY DE, 38888899999"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-21"), hasAmount("EUR", 39.98), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *EBAY DE, 38888899999"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-22"), hasAmount("EUR", 4.00), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *LWA24, 38888899999"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-23"), hasAmount("EUR", 10.00), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *BRITTAWENDLAND"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-26"), hasAmount("EUR", 95.21), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *AUTOTEILEGI, 38888899999"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-27"), hasAmount("EUR", 7.99), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *EBAY DE, 38888899999"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-27"), hasAmount("EUR", 5.89), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *EBAY DE, 38888899999"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-28"), hasAmount("EUR", 5.49), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *DHL OL, 38888899999"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2022-09-29"), hasAmount("EUR", 6.35), //
                        hasSource("KreditKontoauszug01.txt"), hasNote("PAYPAL *EBAY DE, 38888899999"))));
    }

    @Test
    public void testKreditKontoauszug02()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "KreditKontoauszug02.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(23L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(23));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-01-06"), hasAmount("EUR", 862.96), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-01-06"), hasAmount("EUR", 6.99), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("PAYPAL *JESSICAWILDE, 35314369001"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-01-06"), hasAmount("EUR", 19.42), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("PAYPAL *BATTERIUM BATT"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-01-08"), hasAmount("EUR", 1.99), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("PAYPAL *NETFLIX.COM, 35314369001"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-01-06"), hasAmount("EUR", 3.89), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("AMZN Mktp US, Amzn.com/bill"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-01-12"), hasAmount("EUR", 2.90), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("PAYPAL *EBAY DE, 35314369001"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-01-12"), hasAmount("EUR", 60.80), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("WWW.ALIEXPRESS.COM"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-01-12"), hasAmount("EUR", 40.22), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("SHELL 1708, LICHTENFELS"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-01-14"), hasAmount("EUR", 1.40), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("PAYPAL *ATU EBAY ATU, 35314369001"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-01-14"), hasAmount("EUR", 1.28), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("PAYPAL *Q PARTS24 EBAY"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-01-18"), hasAmount("EUR", 6.99), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("PAYPAL *MMSECOMMERC EB"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-01-18"), hasAmount("EUR", 43.52), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("ALIEXPRESS.COM, Luxembourg"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-01-21"), hasAmount("EUR", 9.68), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("WWW.ALIEXPRESS.COM"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-01-22"), hasAmount("EUR", 1.00), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("PAYPAL *EBAY DE, 35314369001"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-01-25"), hasAmount("EUR", 7.95), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("PAYPAL *UVISION EBAY U"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-01-25"), hasAmount("EUR", 1.29), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("PAYPAL *ZHANGSHAZHI EB"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-01-25"), hasAmount("EUR", 148.46), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("EVERDRIVE.ME, KRAKOW"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-01-25"), hasAmount("EUR", 1.96), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("PAYPAL *HAIBEILIKEJ EB, 4029357733"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-01-06"), hasAmount("EUR", 5.40), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("PAYPAL *ATU EBAY ATU, 35314369001"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-02-01"), hasAmount("EUR", 24.71), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("PAYPAL *AUTOTEILEGI AU"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2021-01-06"), hasAmount("EUR", 6.99), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("PAYPAL *MMSECOMMERC EB"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2021-02-01"), hasAmount("EUR", 1.99), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("PAYPAL *FHUAUTOWALD EB"))));

        // assert transaction
        assertThat(results, hasItem(fee(hasDate("2021-01-25"), hasAmount("EUR", 2.97), //
                        hasSource("KreditKontoauszug02.txt"), hasNote("2% für Währungsumrechnung"))));
    }

    @Test
    public void testKreditKontoauszug03()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "KreditKontoauszug03.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(2L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(2));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2020-02-24"), hasAmount("EUR", 33.10), //
                        hasSource("KreditKontoauszug03.txt"), hasNote("ALIEXPRESS.COM, Luxembourg"))));

        // assert transaction
        assertThat(results, hasItem(fee( //
                        hasDate("2020-02-24"), //
                        hasSource("KreditKontoauszug03.txt"), //
                        hasNote("1,75% für Einsatz der Karte im Ausland"), //
                        hasAmount("EUR", 0.58), hasGrossValue("EUR", 0.58), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));
    }

    @Test
    public void testKreditKontoauszug04()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "KreditKontoauszug04.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(5L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(5));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-11-13"), hasAmount("EUR", 25.28), //
                        hasSource("KreditKontoauszug04.txt"), hasNote("ALIEXPRESS.COM, London"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2019-11-19"), hasAmount("EUR", 94.90), //
                        hasSource("KreditKontoauszug04.txt"), hasNote("PAYPAL *GERDMARQUAR, 35314369001"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2019-11-05"), hasAmount("EUR", 28.55), //
                        hasSource("KreditKontoauszug04.txt"), hasNote("WWW.ALIEXPRESS.COM, LONDON"))));

        // assert transaction
        assertThat(results, hasItem(feeRefund( //
                        hasDate("2019-11-05"), //
                        hasSource("KreditKontoauszug04.txt"), //
                        hasNote("1,75% für Einsatz der Karte im Ausland"), //
                        hasAmount("EUR", 0.50), hasGrossValue("EUR", 0.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2019-11-05"), hasAmount("EUR", 302.93), //
                        hasSource("KreditKontoauszug04.txt"), hasNote("PAYPAL *OTTO GMBH, 35314369001"))));

    }

    @Test
    public void testGiroKontoauszug46()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "GiroKontoauszug46.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(6L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(6));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2025-04-01"), hasAmount("EUR", 50.00), //
                        hasSource("GiroKontoauszug46.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2025-04-01"), hasAmount("EUR", 25.00), //
                        hasSource("GiroKontoauszug46.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2025-04-01"), hasAmount("EUR", 50.00), //
                        hasSource("GiroKontoauszug46.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2025-04-23"), hasAmount("EUR", 30.00), //
                        hasSource("GiroKontoauszug46.txt"), hasNote("Gutschrift (Überweisung)"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2025-04-24"), hasAmount("EUR", 8.80), //
                        hasSource("GiroKontoauszug46.txt"), hasNote("Überweisung online"))));

        // assert transaction
        assertThat(results, hasItem(interest( //
                        hasDate("2025-03-31"), //
                        hasSource("GiroKontoauszug46.txt"), //
                        hasNote("Abrechnungszeitraum vom 01.01.2025 bis 31.03.2025"), //
                        hasAmount("EUR", 0.19), hasGrossValue("EUR", 0.26), //
                        hasTaxes("EUR", 0.07), hasFees("EUR", 0.00))));
    }

    @Test
    public void testKreditKontoauszug05()
    {
        var extractor = new SBrokerPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "KreditKontoauszug05.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(0L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(6L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(6));
        new AssertImportActions().check(results, "EUR");

        // assert transaction
        assertThat(results, hasItem(deposit(hasDate("2026-07-03"), hasAmount("EUR", 183.21), //
                        hasSource("KreditKontoauszug05.txt"), hasNote("Lastschrift"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2026-07-17"), hasAmount("EUR", 6.19), //
                        hasSource("KreditKontoauszug05.txt"), hasNote("DHL*XNU63V52QKQR, BONN"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2026-07-22"), hasAmount("EUR", 7.69), //
                        hasSource("KreditKontoauszug05.txt"), hasNote("DHL*28MQNWECKZ6Q, BONN"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2026-07-27"), hasAmount("EUR", 491.64), //
                        hasSource("KreditKontoauszug05.txt"), hasNote("visunext SE, Emsdetten"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2026-07-30"), hasAmount("EUR", 572.20), //
                        hasSource("KreditKontoauszug05.txt"), hasNote("WWW.LEGOLANDHOLIDAYS.D"))));

        // assert transaction
        assertThat(results, hasItem(removal(hasDate("2026-08-04"), hasAmount("EUR", 37.56), //
                        hasSource("KreditKontoauszug05.txt"), hasNote("ALIEXPRESSCOM, Luxembourg"))));
    }
}
