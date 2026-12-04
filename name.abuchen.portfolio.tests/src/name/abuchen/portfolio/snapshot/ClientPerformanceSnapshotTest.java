package name.abuchen.portfolio.snapshot;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.util.List;

import org.junit.Test;

import name.abuchen.portfolio.junit.AccountBuilder;
import name.abuchen.portfolio.junit.PortfolioBuilder;
import name.abuchen.portfolio.junit.SecurityBuilder;
import name.abuchen.portfolio.junit.TestCurrencyConverter;
import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.AccountTransferEntry;
import name.abuchen.portfolio.model.BuySellEntry;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.SecurityPrice;
import name.abuchen.portfolio.model.Transaction;
import name.abuchen.portfolio.model.Transaction.Unit;
import name.abuchen.portfolio.money.CurrencyConverter;
import name.abuchen.portfolio.money.CurrencyUnit;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.MutableMoney;
import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.snapshot.ClientPerformanceSnapshot.Category;
import name.abuchen.portfolio.snapshot.ClientPerformanceSnapshot.CategoryType;

@SuppressWarnings("nls")
public class ClientPerformanceSnapshotTest
{
    private final LocalDate startDate = LocalDate.of(2010, Month.DECEMBER, 31);
    private final LocalDate endDate = LocalDate.of(2011, Month.DECEMBER, 31);

    @Test
    public void testDepositPlusInterest()
    {
        Client client = new Client();

        Account account = new Account();
        account.addTransaction(new AccountTransaction(LocalDateTime.of(2010, Month.JANUARY, 1, 0, 0), CurrencyUnit.EUR,
                        1000_00, null, AccountTransaction.Type.DEPOSIT));
        account.addTransaction(new AccountTransaction(LocalDateTime.of(2011, Month.JUNE, 1, 0, 0), CurrencyUnit.EUR,
                        50_00, null, AccountTransaction.Type.INTEREST));
        client.addAccount(account);

        CurrencyConverter converter = new TestCurrencyConverter();
        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter, startDate, endDate);
        assertNotNull(snapshot);

        assertNotNull(snapshot.getStartClientSnapshot());
        assertEquals(startDate, snapshot.getStartClientSnapshot().getTime());

        assertNotNull(snapshot.getEndClientSnapshot());
        assertEquals(endDate, snapshot.getEndClientSnapshot().getTime());

        List<Category> categories = snapshot.getCategories();
        assertNotNull(categories);
        assertThat(categories.size(), is(ClientPerformanceSnapshot.CategoryType.values().length));

        assertThat(snapshot.getValue(CategoryType.INITIAL_VALUE), is(Money.of(CurrencyUnit.EUR, 1000_00)));
        assertThat(snapshot.getValue(CategoryType.EARNINGS), is(Money.of(CurrencyUnit.EUR, 50_00)));
        assertThat(snapshot.getValue(CategoryType.FINAL_VALUE), is(Money.of(CurrencyUnit.EUR, 1050_00)));

        assertThat(snapshot.getAbsoluteDelta(),
                        is(snapshot.getValue(CategoryType.FINAL_VALUE)
                                        .subtract(snapshot.getValue(CategoryType.TRANSFERS))
                                        .subtract(snapshot.getValue(CategoryType.INITIAL_VALUE))));
    }

    @Test
    public void testDepositPlusInterestFirstDay()
    {
        Client client = new Client();

        Account account = new Account();
        account.addTransaction(new AccountTransaction(LocalDateTime.of(2010, Month.JANUARY, 1, 0, 0), CurrencyUnit.EUR,
                        1000_00, null, AccountTransaction.Type.DEPOSIT));
        account.addTransaction(new AccountTransaction(LocalDateTime.of(2010, Month.DECEMBER, 31, 0, 0),
                        CurrencyUnit.EUR, 50_00, null, AccountTransaction.Type.INTEREST));
        client.addAccount(account);

        CurrencyConverter converter = new TestCurrencyConverter();
        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter, startDate, endDate);

        assertThat(snapshot.getValue(CategoryType.INITIAL_VALUE), is(Money.of(CurrencyUnit.EUR, 1050_00)));
        assertThat(snapshot.getValue(CategoryType.EARNINGS), is(Money.of(CurrencyUnit.EUR, 0)));
        assertThat(snapshot.getValue(CategoryType.FINAL_VALUE), is(Money.of(CurrencyUnit.EUR, 1050_00)));

        assertThat(snapshot.getAbsoluteDelta(),
                        is(snapshot.getValue(CategoryType.FINAL_VALUE)
                                        .subtract(snapshot.getValue(CategoryType.TRANSFERS))
                                        .subtract(snapshot.getValue(CategoryType.INITIAL_VALUE))));
    }

    @Test
    public void testDepositPlusInterestLastDay()
    {
        Client client = new Client();

        Account account = new Account();
        account.addTransaction(new AccountTransaction(LocalDateTime.of(2010, Month.JANUARY, 1, 0, 0), CurrencyUnit.EUR,
                        1000_00, null, AccountTransaction.Type.DEPOSIT));
        account.addTransaction(new AccountTransaction(LocalDateTime.of(2011, Month.DECEMBER, 31, 0, 0),
                        CurrencyUnit.EUR, 50_00, null, AccountTransaction.Type.INTEREST));
        client.addAccount(account);

        CurrencyConverter converter = new TestCurrencyConverter();
        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter, startDate, endDate);

        assertThat(snapshot.getValue(CategoryType.INITIAL_VALUE), is(Money.of(CurrencyUnit.EUR, 1000_00)));
        assertThat(snapshot.getValue(CategoryType.EARNINGS), is(Money.of(CurrencyUnit.EUR, 50_00)));
        assertThat(snapshot.getValue(CategoryType.CAPITAL_GAINS), is(Money.of(CurrencyUnit.EUR, 0)));
        assertThat(snapshot.getValue(CategoryType.FINAL_VALUE), is(Money.of(CurrencyUnit.EUR, 1050_00)));

        assertThat(snapshot.getAbsoluteDelta(),
                        is(snapshot.getValue(CategoryType.FINAL_VALUE)
                                        .subtract(snapshot.getValue(CategoryType.TRANSFERS))
                                        .subtract(snapshot.getValue(CategoryType.INITIAL_VALUE))));
    }

    @Test
    public void testEarningsFromSecurity()
    {
        Client client = new Client();

        Security security = new Security();
        client.addSecurity(security);

        Account account = new Account();
        client.addAccount(account);

        Portfolio portfolio = new Portfolio();
        portfolio.setReferenceAccount(account);
        client.addPortfolio(portfolio);

        BuySellEntry purchase = new BuySellEntry(portfolio, account);
        purchase.setType(PortfolioTransaction.Type.BUY);
        purchase.setDate(LocalDateTime.of(2010, Month.JANUARY, 1, 0, 0));
        purchase.setSecurity(security);
        purchase.setMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1.00)));
        purchase.setShares(Values.Share.factorize(10));
        purchase.insert();

        account.addTransaction(new AccountTransaction(LocalDateTime.of(2011, Month.JANUARY, 31, 0, 0), CurrencyUnit.EUR,
                        50_00, security, AccountTransaction.Type.DIVIDENDS));

        CurrencyConverter converter = new TestCurrencyConverter();
        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter, startDate, endDate);

        assertThat(snapshot.getValue(CategoryType.EARNINGS), is(Money.of(CurrencyUnit.EUR, 50_00)));
        assertThat(snapshot.getCategoryByType(CategoryType.EARNINGS).getPositions().size(), is(1));

        assertThat(snapshot.getAbsoluteDelta(),
                        is(snapshot.getValue(CategoryType.FINAL_VALUE)
                                        .subtract(snapshot.getValue(CategoryType.TRANSFERS))
                                        .subtract(snapshot.getValue(CategoryType.INITIAL_VALUE))));
    }

    @Test
    public void testCapitalGains()
    {
        Client client = new Client();

        Security security = new Security();
        security.addPrice(new SecurityPrice(LocalDate.of(2010, Month.JANUARY, 1), Values.Quote.factorize(100)));
        security.addPrice(new SecurityPrice(LocalDate.of(2011, Month.JUNE, 1), Values.Quote.factorize(110)));
        client.addSecurity(security);

        Portfolio portfolio = new Portfolio();
        portfolio.setReferenceAccount(new Account());
        portfolio.addTransaction(
                        new PortfolioTransaction(LocalDateTime.of(2010, Month.JANUARY, 1, 0, 0), CurrencyUnit.EUR, 1_00,
                                        security, Values.Share.factorize(10), PortfolioTransaction.Type.BUY, 0, 0));
        client.addPortfolio(portfolio);

        CurrencyConverter converter = new TestCurrencyConverter();
        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter, startDate, endDate);

        assertThat(snapshot.getValue(CategoryType.INITIAL_VALUE), is(Money.of(CurrencyUnit.EUR, 1000_00)));
        assertThat(snapshot.getValue(CategoryType.EARNINGS), is(Money.of(CurrencyUnit.EUR, 0)));
        assertThat(snapshot.getValue(CategoryType.CAPITAL_GAINS), is(Money.of(CurrencyUnit.EUR, 100_00)));
        assertThat(snapshot.getValue(CategoryType.FINAL_VALUE), is(Money.of(CurrencyUnit.EUR, 1100_00)));

        assertThat(snapshot.getAbsoluteDelta(),
                        is(snapshot.getValue(CategoryType.FINAL_VALUE)
                                        .subtract(snapshot.getValue(CategoryType.TRANSFERS))
                                        .subtract(snapshot.getValue(CategoryType.INITIAL_VALUE))));
    }

    @Test
    public void testCapitalGainsWithBuyDuringReportPeriod()
    {
        Client client = new Client();

        Security security = new Security();
        security.addPrice(new SecurityPrice(LocalDate.of(2010, Month.JANUARY, 1), Values.Quote.factorize(100)));
        security.addPrice(new SecurityPrice(LocalDate.of(2011, Month.JUNE, 1), Values.Quote.factorize(110)));
        client.addSecurity(security);

        Portfolio portfolio = new Portfolio();
        portfolio.setReferenceAccount(new Account());
        portfolio.addTransaction(
                        new PortfolioTransaction(LocalDateTime.of(2010, Month.JANUARY, 1, 0, 0), CurrencyUnit.EUR, 1_00,
                                        security, Values.Share.factorize(10), PortfolioTransaction.Type.BUY, 0, 0));
        portfolio.addTransaction(new PortfolioTransaction(LocalDateTime.of(2011, Month.JANUARY, 15, 0, 0),
                        CurrencyUnit.EUR, 99_00, security, Values.Share.factorize(1),
                        PortfolioTransaction.Type.DELIVERY_INBOUND, 0, 0));
        client.addPortfolio(portfolio);

        CurrencyConverter converter = new TestCurrencyConverter();
        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter, startDate, endDate);

        assertThat(snapshot.getValue(CategoryType.INITIAL_VALUE), is(Money.of(CurrencyUnit.EUR, 1000_00)));
        assertThat(snapshot.getValue(CategoryType.EARNINGS), is(Money.of(CurrencyUnit.EUR, 0)));
        assertThat(snapshot.getValue(CategoryType.CAPITAL_GAINS),
                        is(Money.of(CurrencyUnit.EUR, 100_00 + (110_00 - 99_00))));
        assertThat(snapshot.getValue(CategoryType.FINAL_VALUE), is(Money.of(CurrencyUnit.EUR, 1210_00)));

        assertThat(snapshot.getAbsoluteDelta(),
                        is(snapshot.getValue(CategoryType.FINAL_VALUE)
                                        .subtract(snapshot.getValue(CategoryType.TRANSFERS))
                                        .subtract(snapshot.getValue(CategoryType.INITIAL_VALUE))));
    }

    @Test
    public void testCapitalGainsWithPartialSellDuringReportPeriod()
    {
        Client client = new Client();

        Security security = new SecurityBuilder() //
                        .addPrice("2010-01-01", Values.Quote.factorize(100)) //
                        .addPrice("2011-06-01", Values.Quote.factorize(110)) //
                        .addTo(client);

        Account account = new AccountBuilder() //
                        .deposit_("2010-01-01", 1_00) //
                        .withdraw("2011-01-15", 99_00) //
                        .addTo(client);

        new PortfolioBuilder(account) //
                        .buy(security, "2010-01-01", Values.Share.factorize(10), 1_00) //
                        .sell(security, "2011-01-15", Values.Share.factorize(1), 99_00) //
                        .addTo(client);

        CurrencyConverter converter = new TestCurrencyConverter();
        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter, startDate, endDate);

        assertThat(snapshot.getValue(CategoryType.INITIAL_VALUE), is(Money.of(CurrencyUnit.EUR, 1000_00)));
        assertThat(snapshot.getValue(CategoryType.EARNINGS), is(Money.of(CurrencyUnit.EUR, 0)));

        assertThat(snapshot.getValue(CategoryType.CAPITAL_GAINS),
                        is(Money.of(CurrencyUnit.EUR, Values.Money.factorize(110.0 * 9 - 100.0 * 9))));

        assertThat(snapshot.getValue(CategoryType.REALIZED_CAPITAL_GAINS),
                        is(Money.of(CurrencyUnit.EUR, Values.Money.factorize(99.0 - 100.0))));

        assertThat(snapshot.getValue(CategoryType.FINAL_VALUE),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(110.0 * 9))));

        assertThat(snapshot.getAbsoluteDelta(),
                        is(snapshot.getValue(CategoryType.FINAL_VALUE)
                                        .subtract(snapshot.getValue(CategoryType.TRANSFERS))
                                        .subtract(snapshot.getValue(CategoryType.INITIAL_VALUE))));
    }

    @Test
    public void testCapitalGainsWithPartialSellDuringReportPeriodWithFees()
    {
        Client client = new Client();

        Security security = new SecurityBuilder() //
                        .addPrice("2010-01-01", Values.Quote.factorize(100)) //
                        .addPrice("2011-06-01", Values.Quote.factorize(110)) //
                        .addTo(client);

        Account account = new AccountBuilder() //
                        .deposit_("2010-01-01", 1_00) //
                        .withdraw("2011-01-15", 99_00) //
                        .addTo(client);

        new PortfolioBuilder(account) //
                        .buy(security, "2010-01-01", Values.Share.factorize(10), 1_00) //
                        .sell(security, "2011-01-15", Values.Share.factorize(1), 99_00, 1) //
                        .addTo(client);

        CurrencyConverter converter = new TestCurrencyConverter();
        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter, startDate, endDate);

        assertThat(snapshot.getValue(CategoryType.CAPITAL_GAINS),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize((110.0 * 9) - (100.0 * 9)))));

        assertThat(snapshot.getValue(CategoryType.REALIZED_CAPITAL_GAINS),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(99.0 + 0.01 - 100))));

        assertThat(snapshot.getValue(CategoryType.FEES), is(Money.of(CurrencyUnit.EUR, 1)));

        assertThat(snapshot.getAbsoluteDelta(),
                        is(snapshot.getValue(CategoryType.FINAL_VALUE)
                                        .subtract(snapshot.getValue(CategoryType.TRANSFERS))
                                        .subtract(snapshot.getValue(CategoryType.INITIAL_VALUE))));
    }

    @Test
    public void testCurrencyGainsWithIntermediateTransactions()
    {
        Client client = new Client();

        new AccountBuilder("USD") //
                        .deposit_("2015-01-01", 1000_00) //
                        .deposit_("2015-01-05", 200_00) //
                        .withdraw("2015-01-10", 500_00) //
                        .fees____("2015-01-12", 20_00) //
                        .addTo(client);

        CurrencyConverter converter = new TestCurrencyConverter();
        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter, //
                        LocalDate.parse("2015-01-02"), LocalDate.parse("2015-01-15"));

        assertThat(snapshot.getValue(CategoryType.INITIAL_VALUE),
                        is(Money.of(CurrencyUnit.EUR, Math.round(1000_00 * (1 / 1.2043)))));

        assertThat(snapshot.getValue(CategoryType.FINAL_VALUE),
                        is(Money.of(CurrencyUnit.EUR, Math.round(680_00 * (1 / 1.1708)))));

        assertThat(snapshot.getAbsoluteDelta(),
                        is(snapshot.getValue(CategoryType.FINAL_VALUE)
                                        .subtract(snapshot.getValue(CategoryType.TRANSFERS))
                                        .subtract(snapshot.getValue(CategoryType.INITIAL_VALUE))));
    }

    @Test
    public void testCurrencyGainsWithTransferalInOtherCurrencies()
    {
        Client client = new Client();

        Account usd = new AccountBuilder("USD") //
                        .deposit_("2015-01-01", 1000_00) //
                        .addTo(client);

        Account cad = new AccountBuilder("CAD") //
                        .deposit_("2015-01-01", 1000_00) //
                        .addTo(client);

        // insert account transfer

        AccountTransferEntry entry = new AccountTransferEntry(usd, cad);
        entry.setDate(LocalDateTime.parse("2015-01-10T00:00"));

        AccountTransaction source = entry.getSourceTransaction();
        AccountTransaction target = entry.getTargetTransaction();

        source.setMonetaryAmount(Money.of("USD", 500_00));
        target.setMonetaryAmount(Money.of("CAD", 1000_00));

        source.addUnit(new Unit(Unit.Type.GROSS_VALUE, source.getMonetaryAmount(), target.getMonetaryAmount(),
                        BigDecimal.valueOf(.5)));

        entry.insert();

        // check currency gain calculation of client performance snapshot

        CurrencyConverter converter = new TestCurrencyConverter();
        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter, //
                        LocalDate.parse("2015-01-01"), LocalDate.parse("2015-01-15"));

        MutableMoney currencyGains = MutableMoney.of(converter.getTermCurrency());
        currencyGains.subtract(snapshot.getValue(CategoryType.INITIAL_VALUE));
        currencyGains.subtract(snapshot.getValue(CategoryType.CAPITAL_GAINS));
        currencyGains.subtract(snapshot.getValue(CategoryType.REALIZED_CAPITAL_GAINS));
        currencyGains.subtract(snapshot.getValue(CategoryType.EARNINGS));
        currencyGains.add(snapshot.getValue(CategoryType.FEES));
        currencyGains.add(snapshot.getValue(CategoryType.TAXES));
        currencyGains.add(snapshot.getValue(CategoryType.TRANSFERS));
        currencyGains.add(snapshot.getValue(CategoryType.FINAL_VALUE));

        assertThat(snapshot.getCategoryByType(CategoryType.CURRENCY_GAINS).getValuation(), is(currencyGains.toMoney()));
    }

    /**
     * A transfer between two accounts of the client is not a cash flow into
     * or out of the client. If the transfer exchanges currencies at a rate
     * different from the daily rate, the difference is a currency gain and
     * must be part of the IRR (like for the TTWROR) instead of a cash flow.
     */
    @Test
    public void testIRRWithTransferBetweenAccountsInOtherCurrency()
    {
        Client client = new Client();

        Account eur = new AccountBuilder() //
                        .deposit_("2015-01-01", Values.Amount.factorize(1000)) //
                        .addTo(client);
        Account usd = new AccountBuilder("USD").addTo(client);

        // exchange 1,000 EUR into 1,300 USD (daily rate is 1.2043)
        AccountTransferEntry entry = new AccountTransferEntry(eur, usd);
        entry.setDate(LocalDateTime.parse("2015-01-02T00:00"));
        entry.getSourceTransaction().setMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1000)));
        entry.getTargetTransaction().setMonetaryAmount(Money.of("USD", Values.Amount.factorize(1300)));
        entry.insert();

        CurrencyConverter converter = new TestCurrencyConverter();
        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter, //
                        LocalDate.parse("2015-01-01"), LocalDate.parse("2015-01-16"));

        double initial = snapshot.getValue(CategoryType.INITIAL_VALUE).getAmount();
        double fin = snapshot.getValue(CategoryType.FINAL_VALUE).getAmount();

        assertThat(snapshot.getValue(CategoryType.TRANSFERS), is(Money.of(CurrencyUnit.EUR, 0)));
        assertEquals(Math.pow(fin / initial, 365d / 15) - 1, snapshot.getPerformanceIRR(), 0.0001);
    }

    @Test
    public void testDividendTransactionWithTaxes()
    {
        Client client = new Client();

        Security security = new SecurityBuilder().addTo(client);
        Account account = new AccountBuilder().addTo(client);

        AccountTransaction dividend = new AccountTransaction();
        dividend.setDateTime(LocalDateTime.parse("2011-03-01T00:00"));
        dividend.setType(AccountTransaction.Type.DIVIDENDS);
        dividend.setSecurity(security);
        dividend.setMonetaryAmount(Money.of(CurrencyUnit.EUR, 100_00));
        dividend.addUnit(new Transaction.Unit(Transaction.Unit.Type.TAX, Money.of(CurrencyUnit.EUR, 10_00)));

        assertThat(dividend.getGrossValue(), is(Money.of(CurrencyUnit.EUR, 110_00)));

        account.addTransaction(dividend);

        CurrencyConverter converter = new TestCurrencyConverter();
        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter, startDate, endDate);

        assertThat(snapshot.getValue(CategoryType.EARNINGS), is(Money.of(CurrencyUnit.EUR, 110_00)));
        assertThat(snapshot.getValue(CategoryType.TAXES), is(Money.of(CurrencyUnit.EUR, 10_00)));

        assertThat(snapshot.getEarnings().size(), is(1));
        assertThat(snapshot.getCategoryByType(CategoryType.EARNINGS).getPositions().get(0).getValue(),
                        is(Money.of(CurrencyUnit.EUR, 110_00)));

        GroupEarningsByAccount.Item item = new GroupEarningsByAccount(snapshot).getItems().get(0);
        assertThat(item.getSum(), is(Money.of(CurrencyUnit.EUR, 110_00)));

        assertThatCalculationWorksOut(snapshot, converter);
    }

    @Test
    public void testInboundDeliveryWithFees()
    {
        Client client = new Client();

        Security security = new SecurityBuilder().addTo(client);
        Account account = new AccountBuilder().addTo(client);
        Portfolio portfolio = new PortfolioBuilder(account).addTo(client);

        PortfolioTransaction delivery = new PortfolioTransaction();
        delivery.setDateTime(LocalDateTime.parse("2011-03-01T00:00"));
        delivery.setType(PortfolioTransaction.Type.DELIVERY_INBOUND);
        delivery.setSecurity(security);
        delivery.setShares(Values.Share.factorize(1));
        delivery.setMonetaryAmount(Money.of(CurrencyUnit.EUR, 100_00));
        delivery.addUnit(new Transaction.Unit(Transaction.Unit.Type.TAX, Money.of(CurrencyUnit.EUR, 10_00)));
        delivery.addUnit(new Transaction.Unit(Transaction.Unit.Type.FEE, Money.of(CurrencyUnit.EUR, 10_00)));

        assertThat(delivery.getGrossValue(), is(Money.of(CurrencyUnit.EUR, 80_00)));

        portfolio.addTransaction(delivery);

        CurrencyConverter converter = new TestCurrencyConverter();
        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter, startDate, endDate);

        assertThat(snapshot.getValue(CategoryType.EARNINGS), is(Money.of(CurrencyUnit.EUR, 0)));
        assertThat(snapshot.getValue(CategoryType.FEES), is(Money.of(CurrencyUnit.EUR, 10_00)));
        assertThat(snapshot.getValue(CategoryType.TAXES), is(Money.of(CurrencyUnit.EUR, 10_00)));
        assertThat(snapshot.getValue(CategoryType.TRANSFERS), is(Money.of(CurrencyUnit.EUR, 100_00)));

        assertThatCalculationWorksOut(snapshot, converter);
    }

    @Test
    public void testInterestCharge()
    {
        Client client = new Client();

        Account account = new AccountBuilder() //
                        .interest_charge("2011-01-01", Values.Amount.factorize(100)) //
                        .addTo(client);

        CurrencyConverter converter = new TestCurrencyConverter();
        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter, startDate, endDate);

        assertThat(snapshot.getValue(CategoryType.EARNINGS),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(-100))));
        assertThat(snapshot.getCategoryByType(CategoryType.EARNINGS).getPositions().size(), is(1));
        assertThat(snapshot.getCategoryByType(CategoryType.EARNINGS).getPositions().get(0).getValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(-100))));

        assertThat(snapshot.getEarnings().size(), is(1));
        assertThat(snapshot.getEarnings().get(0).getTransaction().getMonetaryAmount(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(100))));

        GroupEarningsByAccount grouping = new GroupEarningsByAccount(snapshot);
        assertThat(grouping.getItems().size(), is(1));
        assertThat(grouping.getItems().get(0).getAccount(), is(account));
        assertThat(grouping.getItems().get(0).getSum(), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(-100))));

        assertThatCalculationWorksOut(snapshot, converter);
    }

    @Test
    public void testFeesRefund()
    {
        Client client = new Client();

        new AccountBuilder() //
                        .fees_refund("2011-01-01", Values.Amount.factorize(100)) //
                        .addTo(client);

        CurrencyConverter converter = new TestCurrencyConverter();
        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter, startDate, endDate);

        assertThat(snapshot.getValue(CategoryType.FEES), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(-100))));

        assertThat(snapshot.getFees().size(), is(1));
        assertThat(snapshot.getFees().get(0).getTransaction().getMonetaryAmount(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(100))));

        assertThatCalculationWorksOut(snapshot, converter);
    }

    @Test
    public void testRealizedAndUnrealizedForexCapitalGains()
    {
        CurrencyConverter converter = new TestCurrencyConverter();

        Client client = buildClientWithSaleAndPurchaseInForex(converter, 10, 5);

        // code under test

        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter,
                        LocalDate.parse("2015-01-05"), LocalDate.parse("2016-01-01"));

        // assertions - unrealized gains

        assertThat(snapshot.getValue(CategoryType.CAPITAL_GAINS), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(
                        // price at end * exchange rate at end
                        (120.0 * 5 / 1.1588)
                                        // price at start * exchange rate at
                                        // start period
                                        - (100.0 * 5 / 1.1915)))));

        assertThat(snapshot.getCategoryByType(CategoryType.CAPITAL_GAINS).getPositions().get(0).getForexGain(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(
                                        // price at start w/
                                        // exchange rate at end
                                        (100.0 * 5 / 1.1588)
                                                        // price at start w/
                                                        // exchange rate at
                                                        // start
                                                        - (100.0 * 5 / 1.1915)))));

        // assertions - realized gains

        assertThat(snapshot.getValue(CategoryType.REALIZED_CAPITAL_GAINS),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(
                                        // EUR transaction value at sale (is
                                        // realized!)
                                        (100.0 * 5)
                                                        // price at start *
                                                        // exchange rate at
                                                        // start of period
                                                        - (100.0 * 5 / 1.1915)))));

        assertThat(snapshot.getCategoryByType(CategoryType.REALIZED_CAPITAL_GAINS).getPositions().get(0).getForexGain(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(
                                        // price at start USD w/
                                        // exchange rate at end
                                        (100.0 * 5 / 1.1813)
                                                        // price at start USD w/
                                                        // exchange rate at
                                                        // start
                                                        - (100.0 * 5 / 1.1915)))));

        assertThat(snapshot.getAbsoluteDelta(),
                        is(snapshot.getValue(CategoryType.FINAL_VALUE)
                                        .subtract(snapshot.getValue(CategoryType.TRANSFERS))
                                        .subtract(snapshot.getValue(CategoryType.INITIAL_VALUE))));

        assertThatCalculationWorksOut(snapshot, converter);
    }

    @Test
    public void testRealizedAndUnrealizedForexCapitalGainsWithMultiplePortfolios()
    {
        CurrencyConverter converter = new TestCurrencyConverter();

        Client client = buildClientWithSaleAndPurchaseInForex(converter, 10, 5);

        // add a new portfolio + a new purchase *before* purchase. Because the
        // new purchase is in a different securities account, the realized
        // capital gains must not change compared to test method
        // #testRealizedAndUnrealizedForexCapitalGains (see above)

        Security security = client.getSecurities().get(0);
        Account account = client.getAccounts().get(0);
        Portfolio secondPortfolio = new PortfolioBuilder(account).addTo(client);

        LocalDate purchaseDate = LocalDate.parse("2015-01-01");
        Money purchaseAmount = Money.of(CurrencyUnit.EUR, Values.Amount.factorize(80.0 * 10));
        BuySellEntry purchase = new BuySellEntry(secondPortfolio, account);
        purchase.setType(PortfolioTransaction.Type.BUY);
        purchase.setSecurity(security);
        purchase.setDate(purchaseDate.atStartOfDay());
        purchase.setShares(Values.Share.factorize(10));
        purchase.setMonetaryAmount(purchaseAmount);
        purchase.getPortfolioTransaction()
                        .addUnit(new Unit(Unit.Type.GROSS_VALUE, purchaseAmount,
                                        purchaseAmount.with(converter.with(CurrencyUnit.USD).at(purchaseDate)),
                                        converter.getRate(purchaseDate, CurrencyUnit.USD).getValue()));
        purchase.insert();

        // code under test

        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter,
                        LocalDate.parse("2014-12-31"), LocalDate.parse("2016-01-01"));

        // assertions - unrealized gains

        assertThat(snapshot.getValue(CategoryType.CAPITAL_GAINS), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(
                        // price at end * exchange rate at end
                        (120.0 * (5 + 10) / 1.1588)
                                        // purchase price
                                        - (90.0 * 5) //
                                        - (80.0 * 10)))));

        // assertions - realized gains

        assertThat(snapshot.getValue(CategoryType.REALIZED_CAPITAL_GAINS),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(
                                        // EUR transaction value at sale (is
                                        // realized!)
                                        (100.0 * 5)
                                                        // price at start *
                                                        // exchange rate at
                                                        // start of period
                                                        - (90.0 * 5)))));

        // exchange rate purchase
        var ratePurchase = client.getPortfolios().stream().flatMap(p -> p.getTransactions().stream())
                        .filter(p -> p.getDateTime().equals(LocalDateTime.parse("2015-01-02T00:00"))).findFirst().get()
                        .getUnit(Transaction.Unit.Type.GROSS_VALUE).get().getExchangeRate();

        var rateSale = client.getPortfolios().stream().flatMap(p -> p.getTransactions().stream())
                        .filter(p -> p.getDateTime().equals(LocalDateTime.parse("2015-01-09T00:00"))).findFirst().get()
                        .getUnit(Transaction.Unit.Type.GROSS_VALUE).get().getExchangeRate();

        // relieved USD cost basis in minor units, matching
        // CapitalGainsCalculation#startForex (Math.round == HALF_UP)
        var relievedForexBasis = Math.round(90.0 * 5 / ratePurchase.doubleValue() * 100);

        // that basis valued at the sale's exchange rate, rounded like the
        // production code (CapitalGainsCalculation#relievedForexInTerm), which
        // uses RoundingMode.HALF_DOWN rather than Math.round's HALF_UP
        var relievedForexBasisInTerm = BigDecimal.valueOf(relievedForexBasis)
                        .multiply(BigDecimal.valueOf(rateSale.doubleValue()))
                        .setScale(0, RoundingMode.HALF_DOWN).longValue();

        assertThat(snapshot.getCategoryByType(CategoryType.REALIZED_CAPITAL_GAINS).getPositions().get(0).getForexGain(),
                        is(Money.of(CurrencyUnit.EUR,
                                        // currency gains now use the exchange
                                        // rate recorded on the transaction
                                        // (matching the moving-average method):
                                        // the relieved USD cost basis valued at
                                        // the sale's exchange rate, less the
                                        // relieved EUR cost basis. Because the
                                        // USD basis is carried in minor units
                                        // it differs from the historic
                                        // round-trip (EUR 8.76) by one cent of
                                        // rounding.
                                        relievedForexBasisInTerm - Values.Amount.factorize(90.0 * 5))));

        // with the explicit monetary amount
        assertThat(snapshot.getCategoryByType(CategoryType.REALIZED_CAPITAL_GAINS).getPositions().get(0).getForexGain(),
                        is(Money.of(CurrencyUnit.EUR, 877L)));

        assertThat(snapshot.getAbsoluteDelta(),
                        is(snapshot.getValue(CategoryType.FINAL_VALUE)
                                        .subtract(snapshot.getValue(CategoryType.TRANSFERS))
                                        .subtract(snapshot.getValue(CategoryType.INITIAL_VALUE))));

        assertThatCalculationWorksOut(snapshot, converter);
    }

    private Client buildClientWithSaleAndPurchaseInForex(CurrencyConverter converter, int noToPurchase, int noToSale)
    {
        Client client = new Client();

        Security security = new SecurityBuilder(CurrencyUnit.USD) //
                        .addPrice("2015-01-02", Values.Quote.factorize(100)) //
                        .addPrice("2015-01-08", Values.Quote.factorize(110)) //
                        .addPrice("2015-12-01", Values.Quote.factorize(120)) //
                        .addTo(client);

        Account account = new AccountBuilder() //
                        .deposit_("2014-01-01", Values.Quote.factorize(1000)) //
                        .addTo(client);

        Portfolio portfolio = new PortfolioBuilder(account).addTo(client);

        // create purchase with forex (outside reporting period)

        LocalDate purchaseDate = LocalDate.parse("2015-01-02");
        Money purchaseAmount = Money.of(CurrencyUnit.EUR, Values.Amount.factorize(90.0 * noToPurchase));
        BuySellEntry purchase = new BuySellEntry(portfolio, account);
        purchase.setType(PortfolioTransaction.Type.BUY);
        purchase.setSecurity(security);
        purchase.setDate(purchaseDate.atStartOfDay());
        purchase.setShares(Values.Share.factorize(noToPurchase));
        purchase.setMonetaryAmount(purchaseAmount);
        purchase.getPortfolioTransaction()
                        .addUnit(new Unit(Unit.Type.GROSS_VALUE, purchaseAmount,
                                        purchaseAmount.with(converter.with(CurrencyUnit.USD).at(purchaseDate)),
                                        converter.getRate(purchaseDate, CurrencyUnit.USD).getValue()));
        purchase.insert();

        // create a partial sell (inside the reporting period)

        LocalDate saleDate = LocalDate.parse("2015-01-09");
        Money saleAmount = Money.of(CurrencyUnit.EUR, Values.Amount.factorize(100.0 * noToSale));
        BuySellEntry sale = new BuySellEntry(portfolio, account);
        sale.setType(PortfolioTransaction.Type.SELL);
        sale.setSecurity(security);
        sale.setDate(saleDate.atStartOfDay());
        sale.setShares(Values.Share.factorize(noToSale));
        sale.setMonetaryAmount(saleAmount);
        sale.getPortfolioTransaction()
                        .addUnit(new Unit(Unit.Type.GROSS_VALUE, saleAmount,
                                        saleAmount.with(converter.with(CurrencyUnit.USD).at(saleDate)),
                                        converter.getRate(saleDate, CurrencyUnit.USD).getValue()));
        sale.insert();
        return client;
    }

    @Test
    public void testForexCapitalGainsWithShortSale()
    {
        CurrencyConverter converter = new TestCurrencyConverter();
        Client client = buildClientWithSaleAndPurchaseInForex(converter, 10, 11);

        // code under test

        ClientPerformanceSnapshot snapshot = new ClientPerformanceSnapshot(client, converter,
                        LocalDate.parse("2015-01-05"), LocalDate.parse("2016-01-01"));

        // calculation does not work out b/c of the short sale!

        assertThat(snapshot.getEndClientSnapshot().getPositionsByVehicle().get(client.getSecurities().get(0))
                        .getPosition().getShares(), is(Values.Share.factorize(-1)));
    }

    public static void assertThatCalculationWorksOut(ClientPerformanceSnapshot snapshot, CurrencyConverter converter)
    {
        MutableMoney valueAtEndOfPeriod = MutableMoney.of(converter.getTermCurrency());
        valueAtEndOfPeriod.add(snapshot.getValue(CategoryType.INITIAL_VALUE));
        valueAtEndOfPeriod.add(snapshot.getValue(CategoryType.CAPITAL_GAINS));
        valueAtEndOfPeriod.add(snapshot.getValue(CategoryType.REALIZED_CAPITAL_GAINS));
        valueAtEndOfPeriod.add(snapshot.getValue(CategoryType.EARNINGS));
        valueAtEndOfPeriod.subtract(snapshot.getValue(CategoryType.FEES));
        valueAtEndOfPeriod.subtract(snapshot.getValue(CategoryType.TAXES));
        valueAtEndOfPeriod.add(snapshot.getValue(CategoryType.CURRENCY_GAINS));
        valueAtEndOfPeriod.add(snapshot.getValue(CategoryType.TRANSFERS));

        assertThat(valueAtEndOfPeriod.toMoney(), is(snapshot.getValue(CategoryType.FINAL_VALUE)));
    }

    @Test
    public void testAccruedInterestIsPartOfEarnings()
    {
        var scenario = new AccruedInterestScenario();

        var snapshot = new ClientPerformanceSnapshot(scenario.client, new TestCurrencyConverter(),
                        LocalDate.parse("2023-12-31"), LocalDate.parse("2024-12-31"));

        assertThat(snapshot.getValue(CategoryType.INITIAL_VALUE), is(AccruedInterestScenario.eur(0)));
        assertThat(snapshot.getValue(CategoryType.TRANSFERS), is(AccruedInterestScenario.eur(2000)));
        assertThat(snapshot.getValue(CategoryType.CAPITAL_GAINS), is(AccruedInterestScenario.eur(0)));
        assertThat(snapshot.getValue(CategoryType.REALIZED_CAPITAL_GAINS), is(AccruedInterestScenario.eur(10)));
        assertThat(snapshot.getValue(CategoryType.EARNINGS), is(AccruedInterestScenario.eur(25)));
        assertThat(snapshot.getValue(CategoryType.FEES), is(AccruedInterestScenario.eur(10)));
        assertThat(snapshot.getValue(CategoryType.TAXES), is(AccruedInterestScenario.eur(0)));
        assertThat(snapshot.getValue(CategoryType.FINAL_VALUE), is(AccruedInterestScenario.eur(2025)));

        // the categories add up to the final value
        assertThat(snapshot.getValue(CategoryType.INITIAL_VALUE, CategoryType.TRANSFERS, CategoryType.CAPITAL_GAINS,
                        CategoryType.REALIZED_CAPITAL_GAINS, CategoryType.EARNINGS, CategoryType.CURRENCY_GAINS)
                        .subtract(snapshot.getValue(CategoryType.FEES, CategoryType.TAXES)),
                        is(snapshot.getValue(CategoryType.FINAL_VALUE)));

        var byAccount = new GroupEarningsByAccount(snapshot).getItems();
        assertThat(byAccount.size(), is(1));
        // the accrued interest is offset against the coupon (booked as
        // dividend): 30.00 - 10.00 + 5.00
        assertThat(byAccount.get(0).getDividends(), is(AccruedInterestScenario.eur(25)));
        assertThat(byAccount.get(0).getInterest(), is(AccruedInterestScenario.eur(0)));
        assertThat(byAccount.get(0).getSum(), is(AccruedInterestScenario.eur(25)));
    }
}
