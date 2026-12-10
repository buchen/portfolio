package name.abuchen.portfolio.snapshot;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.number.IsCloseTo.closeTo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import name.abuchen.portfolio.junit.AccountBuilder;
import name.abuchen.portfolio.junit.PortfolioBuilder;
import name.abuchen.portfolio.junit.SecurityBuilder;
import name.abuchen.portfolio.junit.TestCurrencyConverter;
import name.abuchen.portfolio.math.IRR;
import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.money.CurrencyConverter;
import name.abuchen.portfolio.money.CurrencyUnit;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.snapshot.ClientPerformanceSnapshot.CategoryType;
import name.abuchen.portfolio.snapshot.security.LazySecurityPerformanceSnapshot;
import name.abuchen.portfolio.util.Interval;

/**
 * A leveraged position (multiplier 5) is opened with a capital of 200 EUR for
 * 10 shares at a quote of 100, partially closed (4 shares) at 110 and fully
 * closed (6 shares) at 120. The sale amounts are the released capital plus the
 * leveraged profit.
 */
@SuppressWarnings("nls")
public class EquityValuationTest
{
    private final CurrencyConverter converter = new TestCurrencyConverter();

    private Client client;
    private Security security;

    @Before
    public void setUp()
    {
        client = new Client();

        security = new SecurityBuilder() //
                        .addPrice("2020-01-01", Values.Quote.factorize(100)) //
                        .addPrice("2020-01-02", Values.Quote.factorize(110)) //
                        .addPrice("2020-01-03", Values.Quote.factorize(110)) //
                        .addPrice("2020-01-04", Values.Quote.factorize(120)) //
                        .addTo(client);
        security.setMultiplier(new BigDecimal("5"));

        Account account = new AccountBuilder() //
                        .deposit_("2020-01-01", Values.Amount.factorize(1000)) //
                        .addTo(client);

        new PortfolioBuilder(account) //
                        .buy(security, "2020-01-01", Values.Share.factorize(10), Values.Amount.factorize(200)) //
                        .sell(security, "2020-01-03", Values.Share.factorize(4), Values.Amount.factorize(280)) //
                        .sell(security, "2020-01-04", Values.Share.factorize(6), Values.Amount.factorize(720)) //
                        .addTo(client);
    }

    private ClientSnapshot snapshot(String date)
    {
        return ClientSnapshot.create(client, converter, LocalDate.parse(date));
    }

    private Money equityOfSecurity(String date)
    {
        return snapshot(date).getJointPortfolio().getPositionsBySecurity().get(security).calculateEquityValue();
    }

    @Test
    public void testOpenPositionIsValuedAtCapital()
    {
        assertThat(equityOfSecurity("2020-01-01"), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(200))));

        // market value is unchanged: 10 x 100
        ClientSnapshot snapshot = snapshot("2020-01-01");
        assertThat(snapshot.getJointPortfolio().getValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1000))));
        assertThat(snapshot.getMonetaryAssets(), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1800))));
        assertThat(snapshot.getMonetaryAssetsAtEquity(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1000))));
    }

    @Test
    public void testPriceMoveIsLeveraged()
    {
        // 200 + 5 x 10 x (110 - 100)
        assertThat(equityOfSecurity("2020-01-02"), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(700))));
        assertThat(snapshot("2020-01-02").getMonetaryAssetsAtEquity(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1500))));
    }

    @Test
    public void testPartialCloseReleasesCapitalOfFirstLot()
    {
        // remaining 6 shares: 120 + 5 x 6 x (110 - 100)
        assertThat(equityOfSecurity("2020-01-03"), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(420))));

        // cash 800 + 280; the realized profit moved into the account
        assertThat(snapshot("2020-01-03").getMonetaryAssetsAtEquity(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1500))));
    }

    @Test
    public void testFullCloseLeavesNoEquity()
    {
        ClientSnapshot snapshot = snapshot("2020-01-04");

        assertThat(snapshot.getJointPortfolio().getPositionsBySecurity().containsKey(security), is(false));
        assertThat(snapshot.getMonetaryAssetsAtEquity(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1800))));
        assertThat(snapshot.getMonetaryAssetsAtEquity(), is(snapshot.getMonetaryAssets()));
    }

    @Test
    public void testFeesAreNotPartOfTheCapital()
    {
        Account account = new AccountBuilder() //
                        .deposit_("2020-01-01", Values.Amount.factorize(1000)) //
                        .addTo(client);

        new PortfolioBuilder(account) //
                        .buy(security, "2020-01-02", Values.Share.factorize(1), Values.Amount.factorize(25),
                                        Values.Amount.factorize(5), 0) //
                        .addTo(client);

        // second lot: capital 20 (25 minus 5 fees) at entry price 110
        // first lot: 200 + 5 x 10 x (110 - 100) = 700
        assertThat(equityOfSecurity("2020-01-02"), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(720))));
    }

    @Test
    public void testTTWRORUsesEquity()
    {
        Interval interval = Interval.of(LocalDate.parse("2019-12-31"), LocalDate.parse("2020-01-04"));
        PerformanceIndex index = PerformanceIndex.forClient(client, converter, interval, new ArrayList<>());

        long[] totals = index.getTotals();
        assertThat(totals[1], is(Values.Amount.factorize(1000)));
        assertThat(totals[2], is(Values.Amount.factorize(1500)));
        assertThat(totals[3], is(Values.Amount.factorize(1500)));
        assertThat(totals[4], is(Values.Amount.factorize(1800)));

        // capital of 1000 grew to 1800
        assertThat(index.getFinalAccumulatedPercentage(), closeTo(0.8, 1e-10));
    }

    @Test
    public void testIRRUsesEquity()
    {
        double irr = ClientIRRYield.create(client, snapshot("2020-01-02"), snapshot("2020-01-04")).getIrr();

        double expected = IRR.calculate(List.of(LocalDate.parse("2020-01-02"), LocalDate.parse("2020-01-04")),
                        List.of(-1500d, 1800d));

        assertThat(irr, closeTo(expected, 1e-10));
    }

    @Test
    public void testSecurityIRRUsesEquity()
    {
        Interval interval = Interval.of(LocalDate.parse("2020-01-02"), LocalDate.parse("2020-01-04"));
        var record = LazySecurityPerformanceSnapshot.create(client, converter, interval).getRecords().stream()
                        .filter(r -> r.getSecurity().equals(security)).findFirst().orElseThrow();

        // equity at start, then the two sales
        double expected = IRR.calculate(
                        List.of(LocalDate.parse("2020-01-02"), LocalDate.parse("2020-01-03"),
                                        LocalDate.parse("2020-01-04")),
                        List.of(-700d, 280d, 720d));

        assertThat(record.getIrr(), closeTo(expected, 1e-10));
    }

    private static Money sumOfBreakdown(ClientPerformanceSnapshot performance)
    {
        return performance.getValue(CategoryType.INITIAL_VALUE) //
                        .add(performance.getValue(CategoryType.CAPITAL_GAINS))
                        .add(performance.getValue(CategoryType.REALIZED_CAPITAL_GAINS))
                        .add(performance.getValue(CategoryType.EARNINGS))
                        .subtract(performance.getValue(CategoryType.FEES))
                        .subtract(performance.getValue(CategoryType.TAXES))
                        .add(performance.getValue(CategoryType.CURRENCY_GAINS))
                        .add(performance.getValue(CategoryType.TRANSFERS));
    }

    @Test
    public void testBreakdownAddsUpFromInitialToFinalEquity()
    {
        Interval interval = Interval.of(LocalDate.parse("2019-12-31"), LocalDate.parse("2020-01-04"));
        ClientPerformanceSnapshot performance = new ClientPerformanceSnapshot(client, converter, interval);

        assertThat(performance.getValue(CategoryType.INITIAL_VALUE), is(Money.of(CurrencyUnit.EUR, 0)));
        assertThat(performance.getValue(CategoryType.TRANSFERS),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1000))));

        // 280 + 720 received for the capital of 200
        assertThat(performance.getValue(CategoryType.REALIZED_CAPITAL_GAINS),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(800))));
        assertThat(performance.getValue(CategoryType.CAPITAL_GAINS), is(Money.of(CurrencyUnit.EUR, 0)));

        assertThat(performance.getValue(CategoryType.FINAL_VALUE),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1800))));
        assertThat(sumOfBreakdown(performance), is(performance.getValue(CategoryType.FINAL_VALUE)));
    }

    @Test
    public void testBreakdownWithOpenPositionAddsUp()
    {
        Interval interval = Interval.of(LocalDate.parse("2020-01-01"), LocalDate.parse("2020-01-03"));
        ClientPerformanceSnapshot performance = new ClientPerformanceSnapshot(client, converter, interval);

        // equity 200 + cash 800
        assertThat(performance.getValue(CategoryType.INITIAL_VALUE),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1000))));

        // 4 sold shares: 280 - 80 capital
        assertThat(performance.getValue(CategoryType.REALIZED_CAPITAL_GAINS),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(200))));

        // 6 open shares: equity 420 - 120 capital
        assertThat(performance.getValue(CategoryType.CAPITAL_GAINS),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(300))));

        // equity 420 + cash 1080
        assertThat(performance.getValue(CategoryType.FINAL_VALUE),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1500))));
        assertThat(sumOfBreakdown(performance), is(performance.getValue(CategoryType.FINAL_VALUE)));
    }

    @Test
    public void testBreakdownWithMultiplierOneIsUnchanged()
    {
        security.setMultiplier(BigDecimal.ONE);

        Interval interval = Interval.of(LocalDate.parse("2020-01-01"), LocalDate.parse("2020-01-03"));
        ClientPerformanceSnapshot performance = new ClientPerformanceSnapshot(client, converter, interval);

        assertThat(performance.getValue(CategoryType.INITIAL_VALUE),
                        is(performance.getStartClientSnapshot().getMonetaryAssets()));
        assertThat(performance.getValue(CategoryType.FINAL_VALUE),
                        is(performance.getEndClientSnapshot().getMonetaryAssets()));

        // market values: 1800 at the start, 1080 + 6 x 110 at the end
        assertThat(performance.getValue(CategoryType.INITIAL_VALUE),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1800))));
        assertThat(performance.getValue(CategoryType.FINAL_VALUE),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1740))));
        assertThat(sumOfBreakdown(performance), is(performance.getValue(CategoryType.FINAL_VALUE)));
    }

    @Test
    public void testMultiplierIsAppliedOnceToTheProfit()
    {
        // 10% price move (100 -> 110) on 10 shares with multiplier 5: profit
        // 5 x 10 x 10 = 500, i.e. 10% of the notional exposure 10 x 100 x 5
        Money equity = equityOfSecurity("2020-01-02");
        Money capital = Money.of(CurrencyUnit.EUR, Values.Amount.factorize(200));
        Money notional = Money.of(CurrencyUnit.EUR, Values.Amount.factorize(5000));

        assertThat(equity.subtract(capital), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(500))));
        assertThat(equity.subtract(capital).getAmount() / (double) notional.getAmount(), closeTo(0.1, 1e-10));

        ClientSnapshot snapshot = snapshot("2020-01-01");
        AssetPosition position = snapshot.getPositionsByVehicle().get(security);
        assertThat(position.getNotionalValuation(), is(notional));
    }

    @Test
    public void testMultiplierOneIsUnchanged()
    {
        security.setMultiplier(BigDecimal.ONE);

        for (String date : List.of("2020-01-01", "2020-01-02", "2020-01-03", "2020-01-04"))
        {
            ClientSnapshot snapshot = snapshot(date);
            assertThat(snapshot.getMonetaryAssetsAtEquity(), is(snapshot.getMonetaryAssets()));

            for (SecurityPosition position : snapshot.getJointPortfolio().getPositions())
                assertThat(position.calculateEquityValue(), is(position.calculateValue()));
        }

        Interval interval = Interval.of(LocalDate.parse("2019-12-31"), LocalDate.parse("2020-01-04"));
        PerformanceIndex index = PerformanceIndex.forClient(client, converter, interval, new ArrayList<>());

        long[] totals = index.getTotals();
        for (int ii = 0; ii < totals.length; ii++)
            assertThat(totals[ii], is(snapshot(index.getDates()[ii].toString()).getMonetaryAssets().getAmount()));
    }
}
