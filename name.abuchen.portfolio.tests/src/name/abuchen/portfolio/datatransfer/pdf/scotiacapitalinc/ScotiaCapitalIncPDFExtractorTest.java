package name.abuchen.portfolio.datatransfer.pdf.scotiacapitalinc;

import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.deposit;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.dividend;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.fee;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasAmount;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasCurrencyCode;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasDate;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasExDate;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasFees;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasGrossValue;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasIsin;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasName;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasNote;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasSecurity;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasShares;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasSource;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasTaxes;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasTicker;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasWkn;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.inboundDelivery;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.outboundDelivery;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.purchase;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.removal;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.sale;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.security;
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
import name.abuchen.portfolio.datatransfer.pdf.ScotiaCapitalIncPDFExtractor;
import name.abuchen.portfolio.model.Client;

@SuppressWarnings("nls")
public class ScotiaCapitalIncPDFExtractorTest
{
    @Test
    public void testAccountStatement01()
    {
        var extractor = new ScotiaCapitalIncPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "AccountStatement01.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(7L));
        assertThat(countBuySell(results), is(5L));
        assertThat(countAccountTransactions(results), is(6L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(18));
        new AssertImportActions().check(results, "CAD", "USD");

        // check securities
        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("RICHARDS PACKAGING INCOME FUND TRUST UTS"), //
                        hasCurrencyCode("CAD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("CHORUS AVIATION INC VTG & VARIABLE VTG SHS"), //
                        hasCurrencyCode("CAD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("BROOKFIELD INFRASTRUCTURE PARTNERS L P UNITS"), //
                        hasCurrencyCode("CAD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("TWILIO INC CL A"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("MARKEL CORP HOLDING CO"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("TRADE DESK INC (THE) CLASS A COMMON STOCK"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("UNION PACIFIC CORP"), //
                        hasCurrencyCode("USD"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2019-03-14"), hasExDate(null), hasShares(150.00), //
                        hasSource("AccountStatement01.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 16.50), hasGrossValue("CAD", 16.50), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00))));

        assertThat(results, hasItem(dividend( //
                        hasDate("2019-03-18"), hasExDate(null), hasShares(380.00), //
                        hasSource("AccountStatement01.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 15.20), hasGrossValue("CAD", 15.20), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00))));

        assertThat(results, hasItem(dividend( //
                        hasDate("2019-03-29"), hasExDate(null), hasShares(88.00), //
                        hasSource("AccountStatement01.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 58.23), hasGrossValue("CAD", 58.23), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00))));

        assertThat(results, hasItem(dividend( //
                        hasDate("2019-03-29"), hasExDate(null), hasShares(50.00), //
                        hasSource("AccountStatement01.txt"), //
                        hasNote(null), //
                        hasAmount("USD", 44.00), hasGrossValue("USD", 44.00), //
                        hasTaxes("USD", 0.00), hasFees("USD", 0.00))));

        // check buy sell transaction (dividend reinvestment)
        assertThat(results, hasItem(purchase( //
                        hasDate("2019-03-20"), hasShares(2.00), //
                        hasSource("AccountStatement01.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 13.90), hasGrossValue("CAD", 13.90), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00))));

        assertThat(results, hasItem(purchase( //
                        hasDate("2019-03-29"), hasShares(1.00), //
                        hasSource("AccountStatement01.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 55.29), hasGrossValue("CAD", 55.29), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2019-03-14"), hasShares(31.00), //
                        hasSource("AccountStatement01.txt"), //
                        hasNote(null), //
                        hasAmount("USD", 3832.29), hasGrossValue("USD", 3822.30), //
                        hasTaxes("USD", 0.00), hasFees("USD", 9.99))));

        assertThat(results, hasItem(purchase( //
                        hasDate("2019-03-19"), hasShares(4.00), //
                        hasSource("AccountStatement01.txt"), //
                        hasNote(null), //
                        hasAmount("USD", 4086.19), hasGrossValue("USD", 4076.20), //
                        hasTaxes("USD", 0.00), hasFees("USD", 9.99))));

        assertThat(results, hasItem(purchase( //
                        hasDate("2019-03-19"), hasShares(25.00), //
                        hasSource("AccountStatement01.txt"), //
                        hasNote(null), //
                        hasAmount("USD", 5265.99), hasGrossValue("USD", 5256.00), //
                        hasTaxes("USD", 0.00), hasFees("USD", 9.99))));

        // check currency conversion (removal CAD / deposit USD)
        assertThat(results, hasItem(removal(hasDate("2019-03-15"), hasAmount("CAD", 13505.00), //
                        hasSource("AccountStatement01.txt"), hasNote("conf#34Q7K | C$ - U$ @ 1.3505"))));

        assertThat(results, hasItem(deposit(hasDate("2019-03-15"), hasAmount("USD", 10000.00), //
                        hasSource("AccountStatement01.txt"), hasNote("conf#34Q7K | C$ - U$ @ 1.3505"))));
    }

    @Test
    public void testAccountStatement02()
    {
        var extractor = new ScotiaCapitalIncPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "AccountStatement02.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(8L));
        assertThat(countBuySell(results), is(3L));
        assertThat(countAccountTransactions(results), is(8L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(19));
        new AssertImportActions().check(results, "CAD");

        // check securities
        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("AMENTUM HOLDINGS INC COMMON STOCK"), //
                        hasCurrencyCode("CAD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("TRADE DESK INC (THE) CLASS A COMMON STOCK"), //
                        hasCurrencyCode("CAD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("CROWDSTRIKE HLDGS INC CDR CIBC CDN DEPOSITARY RCPTS (CAD HEDGED) REG S"), //
                        hasCurrencyCode("CAD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("BMO EQUAL WEIGHT BANKS INDX ETF CAD UNITS"), //
                        hasCurrencyCode("CAD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("BMO COVERED CALL US BKS ETF CAD UNITS"), //
                        hasCurrencyCode("CAD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("DOLLARAMA INC"), //
                        hasCurrencyCode("CAD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("APPLE INC"), //
                        hasCurrencyCode("CAD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("MASTERCARD CDR CAD HEDGED CIBC DEPOSITARY RECEIPTS REG S"), //
                        hasCurrencyCode("CAD"))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2026-08-05"), hasExDate(null), hasShares(40.00), //
                        hasSource("AccountStatement02.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 5.92), hasGrossValue("CAD", 5.92), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00), //
                        hasSecurity(hasName("BMO EQUAL WEIGHT BANKS INDX ETF CAD UNITS")))));

        assertThat(results, hasItem(dividend( //
                        hasDate("2026-08-05"), hasExDate(null), hasShares(40.00), //
                        hasSource("AccountStatement02.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 6.40), hasGrossValue("CAD", 6.40), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00), //
                        hasSecurity(hasName("BMO COVERED CALL US BKS ETF CAD UNITS")))));

        assertThat(results, hasItem(dividend( //
                        hasDate("2026-08-07"), hasExDate(null), hasShares(5.00), //
                        hasSource("AccountStatement02.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 0.60), hasGrossValue("CAD", 0.60), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00))));

        assertThat(results, hasItem(dividend( //
                        hasDate("2026-08-13"), hasExDate(null), hasShares(5.00), //
                        hasSource("AccountStatement02.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 1.59), hasGrossValue("CAD", 1.87), //
                        hasTaxes("CAD", 0.28), hasFees("CAD", 0.00))));

        assertThat(results, hasItem(dividend( //
                        hasDate("2026-08-14"), hasExDate(null), hasShares(25.00), //
                        hasSource("AccountStatement02.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 1.10), hasGrossValue("CAD", 1.29), //
                        hasTaxes("CAD", 0.19), hasFees("CAD", 0.00))));

        // check buy sell transaction (exchange rate 1.4075 and 1.3675)
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-08-19"), hasShares(18.00), //
                        hasSource("AccountStatement02.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 536.69), hasGrossValue("CAD", 522.63), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 14.06))));

        assertThat(results, hasItem(sale( //
                        hasDate("2026-08-19"), hasShares(30.00), //
                        hasSource("AccountStatement02.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 536.47), hasGrossValue("CAD", 550.15), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 13.68))));

        // check buy sell transaction
        assertThat(results, hasItem(sale( //
                        hasDate("2026-08-28"), hasShares(4.00), //
                        hasSource("AccountStatement02.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 265.65), hasGrossValue("CAD", 275.64), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 9.99))));

        // check deposits (RESP contributions and grant)
        assertThat(results, hasItem(deposit(hasDate("2026-08-04"), hasAmount("CAD", 50.00), //
                        hasSource("AccountStatement02.txt"), hasNote("RESP CONTRIBUTION"))));

        assertThat(results, hasItem(deposit(hasDate("2026-08-14"), hasAmount("CAD", 50.00), //
                        hasSource("AccountStatement02.txt"), hasNote("RESP CONTRIBUTION"))));

        assertThat(results, hasItem(deposit(hasDate("2026-08-31"), hasAmount("CAD", 20.00), //
                        hasSource("AccountStatement02.txt"), hasNote("GRANT RECEIVED FOR YEAR:2026"))));
    }

    @Test
    public void testAccountStatement03()
    {
        var extractor = new ScotiaCapitalIncPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "AccountStatement03.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(14L));
        assertThat(countBuySell(results), is(9L));
        assertThat(countAccountTransactions(results), is(17L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(1L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(40));
        new AssertImportActions().check(results, "CAD", "USD");

        // check securities
        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("NATIONAL BANK OF CANADA"), //
                        hasCurrencyCode("CAD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("SHOPIFY INC CL A"), //
                        hasCurrencyCode("CAD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("RICHARDS GROUP INC COM"), //
                        hasCurrencyCode("CAD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("ALPHABET INC CLASS A COMMON STOCK"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("CELESTICA INC COM"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("KINIKSA PHARMACEUTICALS INTERNATIONAL PLC CLASS A ORDINARY SHARES"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("MODERNA INC COMMON STOCK"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("SYMBOTIC INC CLASS A COMMON STOCK"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("NVIDIA CORP"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("BWX TECHNOLOGIES INC COM"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("INVESCO QQQ TR UNIT SER 1"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("NINTENDO CO LTD-ADR NEW"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("EMCOR GROUP INC"), //
                        hasCurrencyCode("USD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("CROWDSTRIKE HOLDINGS INC CLASS A COMMON STOCK"), //
                        hasCurrencyCode("USD"))));

        // check buy sell transaction (CAD)
        assertThat(results, hasItem(sale( //
                        hasDate("2026-07-08"), hasShares(42.00), //
                        hasSource("AccountStatement03.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 9472.35), hasGrossValue("CAD", 9482.34), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 9.99))));

        assertThat(results, hasItem(sale( //
                        hasDate("2026-07-08"), hasShares(20.00), //
                        hasSource("AccountStatement03.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 3480.81), hasGrossValue("CAD", 3490.80), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 9.99))));

        // check buy sell transaction (USD)
        assertThat(results, hasItem(sale( //
                        hasDate("2026-07-13"), hasShares(10.00), //
                        hasSource("AccountStatement03.txt"), //
                        hasNote(null), //
                        hasAmount("USD", 3555.20), hasGrossValue("USD", 3565.27), //
                        hasTaxes("USD", 0.00), hasFees("USD", 10.07))));

        assertThat(results, hasItem(sale( //
                        hasDate("2026-07-13"), hasShares(10.00), //
                        hasSource("AccountStatement03.txt"), //
                        hasNote(null), //
                        hasAmount("USD", 3558.98), hasGrossValue("USD", 3569.05), //
                        hasTaxes("USD", 0.00), hasFees("USD", 10.07))));

        assertThat(results, hasItem(purchase( //
                        hasDate("2026-07-13"), hasShares(16.00), //
                        hasSource("AccountStatement03.txt"), //
                        hasNote(null), //
                        hasAmount("USD", 1024.48), hasGrossValue("USD", 1014.49), //
                        hasTaxes("USD", 0.00), hasFees("USD", 9.99))));

        assertThat(results, hasItem(purchase( //
                        hasDate("2026-07-13"), hasShares(66.00), //
                        hasSource("AccountStatement03.txt"), //
                        hasNote(null), //
                        hasAmount("USD", 4536.27), hasGrossValue("USD", 4526.28), //
                        hasTaxes("USD", 0.00), hasFees("USD", 9.99))));

        assertThat(results, hasItem(purchase( //
                        hasDate("2026-07-13"), hasShares(23.00), //
                        hasSource("AccountStatement03.txt"), //
                        hasNote(null), //
                        hasAmount("USD", 1013.48), hasGrossValue("USD", 1003.49), //
                        hasTaxes("USD", 0.00), hasFees("USD", 9.99))));

        assertThat(results, hasItem(sale( //
                        hasDate("2026-07-28"), hasShares(26.00), //
                        hasSource("AccountStatement03.txt"), //
                        hasNote(null), //
                        hasAmount("USD", 5101.11), hasGrossValue("USD", 5111.21), //
                        hasTaxes("USD", 0.00), hasFees("USD", 10.10))));

        assertThat(results, hasItem(purchase( //
                        hasDate("2026-07-29"), hasShares(15.00), //
                        hasSource("AccountStatement03.txt"), //
                        hasNote(null), //
                        hasAmount("USD", 2553.09), hasGrossValue("USD", 2543.10), //
                        hasTaxes("USD", 0.00), hasFees("USD", 9.99))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2026-07-14"), hasExDate(null), hasShares(154.00), //
                        hasSource("AccountStatement03.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 16.94), hasGrossValue("CAD", 16.94), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00))));

        assertThat(results, hasItem(dividend( //
                        hasDate("2026-07-10"), hasExDate(null), hasShares(16.00), //
                        hasSource("AccountStatement03.txt"), //
                        hasNote(null), //
                        hasAmount("USD", 13.02), hasGrossValue("USD", 13.02), //
                        hasTaxes("USD", 0.00), hasFees("USD", 0.00))));

        assertThat(results, hasItem(dividend( //
                        hasDate("2026-07-20"), hasExDate(null), hasShares(175.00), //
                        hasSource("AccountStatement03.txt"), //
                        hasNote(null), //
                        hasAmount("USD", 29.92), hasGrossValue("USD", 35.33), //
                        hasTaxes("USD", 5.41), hasFees("USD", 0.00))));

        assertThat(results, hasItem(dividend( //
                        hasDate("2026-07-31"), hasExDate(null), hasShares(15.00), //
                        hasSource("AccountStatement03.txt"), //
                        hasNote(null), //
                        hasAmount("USD", 6.00), hasGrossValue("USD", 6.00), //
                        hasTaxes("USD", 0.00), hasFees("USD", 0.00))));

        // check Norbert's gambit (removal USD / deposit CAD)
        assertThat(results, hasItem(removal(hasDate("2026-07-08"), hasAmount("USD", 5504.39), //
                        hasSource("AccountStatement03.txt"), hasNote("Norbert's gambit: GLOBAL X US DLR CURRENCY ETF UNIT CL A"))));

        assertThat(results, hasItem(deposit(hasDate("2026-07-08"), hasAmount("CAD", 7785.53), //
                        hasSource("AccountStatement03.txt"), hasNote("Norbert's gambit: GLOBAL X US DLR CURRENCY ETF UNIT CL A"))));

        assertThat(results, hasItem(removal(hasDate("2026-07-29"), hasAmount("USD", 4057.99), //
                        hasSource("AccountStatement03.txt"), hasNote("Norbert's gambit: GLOBAL X US DLR CURRENCY ETF UNIT CL A"))));

        assertThat(results, hasItem(deposit(hasDate("2026-07-29"), hasAmount("CAD", 5694.01), //
                        hasSource("AccountStatement03.txt"), hasNote("Norbert's gambit: GLOBAL X US DLR CURRENCY ETF UNIT CL A"))));

        // check withdrawals with fees and withheld tax
        assertThat(results, hasItem(removal(hasDate("2026-07-09"), hasAmount("CAD", 14520.45), //
                        hasSource("AccountStatement03.txt"), hasNote("conf#30933370 | WITHDRAWAL"))));

        assertThat(results, hasItem(fee( //
                        hasDate("2026-07-09"), //
                        hasSource("AccountStatement03.txt"), //
                        hasNote("conf#30933370 | FEE CHARGE"), //
                        hasAmount("CAD", 50.00), hasGrossValue("CAD", 50.00), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00))));

        assertThat(results, hasItem(fee( //
                        hasDate("2026-07-09"), //
                        hasSource("AccountStatement03.txt"), //
                        hasNote("conf#30933370 | HST# R104752415"), //
                        hasAmount("CAD", 6.50), hasGrossValue("CAD", 6.50), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00))));

        assertThat(results, hasItem(removal(hasDate("2026-07-09"), hasAmount("CAD", 6223.05), //
                        hasSource("AccountStatement03.txt"), hasNote("conf#30933370 | FEDERAL TAX"))));

        assertThat(results, hasItem(removal(hasDate("2026-07-30"), hasAmount("CAD", 3950.45), //
                        hasSource("AccountStatement03.txt"), hasNote("conf#83689984 | WITHDRAWAL"))));

        assertThat(results, hasItem(fee( //
                        hasDate("2026-07-30"), //
                        hasSource("AccountStatement03.txt"), //
                        hasNote("conf#83689984 | FEE CHARGE"), //
                        hasAmount("CAD", 50.00), hasGrossValue("CAD", 50.00), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00))));

        assertThat(results, hasItem(fee( //
                        hasDate("2026-07-30"), //
                        hasSource("AccountStatement03.txt"), //
                        hasNote("conf#83689984 | HST# R104752415"), //
                        hasAmount("CAD", 6.50), hasGrossValue("CAD", 6.50), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00))));

        assertThat(results, hasItem(removal(hasDate("2026-07-30"), hasAmount("CAD", 1693.05), //
                        hasSource("AccountStatement03.txt"), hasNote("conf#83689984 | FEDERAL TAX"))));

        // check failure message (stock split)
        assertThat(results, hasItem(withFailureMessage( //
                        Messages.MsgErrorTransactionSplitUnsupported, //
                        inboundDelivery( //
                                        hasDate("2026-07-03"), hasShares(30.00), //
                                        hasSource("AccountStatement03.txt"), //
                                        hasNote(null), //
                                        hasAmount("USD", 0.00), hasGrossValue("USD", 0.00), //
                                        hasTaxes("USD", 0.00), hasFees("USD", 0.00)))));
    }

    @Test
    public void testAccountStatement04()
    {
        var extractor = new ScotiaCapitalIncPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "AccountStatement04.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(1L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(3));
        new AssertImportActions().check(results, "CAD");

        // check security (GIC, quoted in percent)
        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("BANK OF NOVA SCOTIA (THE) ANNUAL INTEREST GIC DUE 12/19/2023 5.050%"), //
                        hasCurrencyCode("CAD"))));

        // check buy sell transaction
        assertThat(results, hasItem(purchase( //
                        hasDate("2022-12-19"), hasShares(815.00), //
                        hasSource("AccountStatement04.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 81500.00), hasGrossValue("CAD", 81500.00), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00))));

        // check deposit transaction
        assertThat(results, hasItem(deposit(hasDate("2022-12-15"), hasAmount("CAD", 81500.00), //
                        hasSource("AccountStatement04.txt"), hasNote("conf#99634801"))));
    }

    @Test
    public void testAccountStatement05()
    {
        var extractor = new ScotiaCapitalIncPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "AccountStatement05.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(5L));
        assertThat(countBuySell(results), is(5L));
        assertThat(countAccountTransactions(results), is(4L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(0L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(14));
        new AssertImportActions().check(results, "CAD");

        // check securities
        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("HAMILTON CDN FINANCIALS YLD MAXIMIZER ETF UNITS CL E"), //
                        hasCurrencyCode("CAD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("HAMILTON UTILS YIELD MAXIMIZER ETF UNIT CL E"), //
                        hasCurrencyCode("CAD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("PIMCO TACTICAL INCOME OPPORTUNITIES FUND CL A UNITS"), //
                        hasCurrencyCode("CAD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("BANK OF NOVA SCOTIA (THE) ANNUAL INTEREST GIC DUE 12/19/2023 5.050%"), //
                        hasCurrencyCode("CAD"))));

        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("ROYAL BANK OF CANADA ANNUAL INTEREST GIC DUE 12/30/2024 5.000%"), //
                        hasCurrencyCode("CAD"))));

        // check buy sell transaction (DPP and DRIP purchases, GIC quoted in percent)
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-12-07"), hasShares(2.00), //
                        hasSource("AccountStatement05.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 26.96), hasGrossValue("CAD", 26.96), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00), //
                        hasSecurity(hasName("HAMILTON CDN FINANCIALS YLD MAXIMIZER ETF UNITS CL E")))));

        assertThat(results, hasItem(purchase( //
                        hasDate("2023-12-07"), hasShares(1.00), //
                        hasSource("AccountStatement05.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 15.05), hasGrossValue("CAD", 15.05), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00), //
                        hasSecurity(hasName("HAMILTON UTILS YIELD MAXIMIZER ETF UNIT CL E")))));

        assertThat(results, hasItem(purchase( //
                        hasDate("2023-12-18"), hasShares(1.00), //
                        hasSource("AccountStatement05.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 6.88), hasGrossValue("CAD", 6.88), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00))));

        assertThat(results, hasItem(sale( //
                        hasDate("2023-12-19"), hasShares(815.00), //
                        hasSource("AccountStatement05.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 81500.00), hasGrossValue("CAD", 81500.00), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00))));

        assertThat(results, hasItem(purchase( //
                        hasDate("2023-12-29"), hasShares(460.00), //
                        hasSource("AccountStatement05.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 46000.00), hasGrossValue("CAD", 46000.00), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00))));

        // check dividends transaction
        assertThat(results, hasItem(dividend( //
                        hasDate("2023-12-07"), hasExDate(null), hasShares(184.00), //
                        hasSource("AccountStatement05.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 32.11), hasGrossValue("CAD", 32.11), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00), //
                        hasSecurity(hasName("HAMILTON CDN FINANCIALS YLD MAXIMIZER ETF UNITS CL E")))));

        assertThat(results, hasItem(dividend( //
                        hasDate("2023-12-07"), hasExDate(null), hasShares(144.00), //
                        hasSource("AccountStatement05.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 24.84), hasGrossValue("CAD", 24.84), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00), //
                        hasSecurity(hasName("HAMILTON UTILS YIELD MAXIMIZER ETF UNIT CL E")))));

        assertThat(results, hasItem(dividend( //
                        hasDate("2023-12-14"), hasExDate(null), hasShares(237.00), //
                        hasSource("AccountStatement05.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 13.53), hasGrossValue("CAD", 13.53), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00))));

        assertThat(results, hasItem(dividend( //
                        hasDate("2023-12-19"), hasExDate(null), hasShares(815.00), //
                        hasSource("AccountStatement05.txt"), //
                        hasNote(null), //
                        hasAmount("CAD", 4115.75), hasGrossValue("CAD", 4115.75), //
                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00), //
                        hasSecurity(hasName("BANK OF NOVA SCOTIA (THE) ANNUAL INTEREST GIC DUE 12/19/2023 5.050%")))));
    }

    @Test
    public void testAccountStatement06()
    {
        var extractor = new ScotiaCapitalIncPDFExtractor(new Client());

        List<Exception> errors = new ArrayList<>();

        var results = extractor.extract(PDFInputFile.loadTestCase(getClass(), "AccountStatement06.txt"), errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countBuySell(results), is(0L));
        assertThat(countAccountTransactions(results), is(2L));
        assertThat(countAccountTransfers(results), is(0L));
        assertThat(countItemsWithFailureMessage(results), is(2L));
        assertThat(countSkippedItems(results), is(0L));
        assertThat(results.size(), is(3));
        new AssertImportActions().check(results, "CAD");

        // check security
        assertThat(results, hasItem(security( //
                        hasIsin(null), hasWkn(null), hasTicker(null), //
                        hasName("CORUS ENTERTAINMENT INC CL-B NON-VOTING SHARES"), //
                        hasCurrencyCode("CAD"))));

        // check failure message (stock merger)
        assertThat(results, hasItem(withFailureMessage( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        outboundDelivery( //
                                        hasDate("2026-10-16"), hasShares(277.00), //
                                        hasSource("AccountStatement06.txt"), //
                                        hasNote("STOCK MERGER; 1:500"), //
                                        hasAmount("CAD", 0.00), hasGrossValue("CAD", 0.00), //
                                        hasTaxes("CAD", 0.00), hasFees("CAD", 0.00)))));

        // check failure message (cash in lieu of fractional shares)
        assertThat(results, hasItem(withFailureMessage( //
                        Messages.MsgErrorTransactionTypeNotSupportedOrRequired, //
                        deposit(hasDate("2026-10-30"), hasAmount("CAD", 0.60), //
                                        hasSource("AccountStatement06.txt"), hasNote("CASH IN LIEU OF FRAC SHARES")))));
    }
}
