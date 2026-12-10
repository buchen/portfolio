package name.abuchen.portfolio.snapshot;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import name.abuchen.portfolio.junit.AccountBuilder;
import name.abuchen.portfolio.junit.PortfolioBuilder;
import name.abuchen.portfolio.junit.SecurityBuilder;
import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.BuySellEntry;
import name.abuchen.portfolio.model.Classification;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.PortfolioTransferEntry;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.SecurityEvent.DividendEvent;
import name.abuchen.portfolio.money.CurrencyUnit;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.snapshot.filter.PortfolioClientFilter;

@SuppressWarnings("nls")
public class FutureDividendsCollectorTest
{
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 30);

    private Client client;
    private Security security;
    private Account account;

    @Before
    public void setup()
    {
        client = new Client();
        security = new SecurityBuilder().addTo(client);
        security.setName("Security");
        account = new AccountBuilder().addTo(client);
    }

    private static long shares(double shares)
    {
        return Values.Share.factorize(shares);
    }

    private static Money eur(double amount)
    {
        return Money.of(CurrencyUnit.EUR, Values.Amount.factorize(amount));
    }

    private DividendEvent addEvent(Security target, String exDate, String payDate, Money amountPerShare)
    {
        var event = new DividendEvent(LocalDate.parse(exDate), payDate != null ? LocalDate.parse(payDate) : null,
                        amountPerShare, "test");
        target.addEvent(event);
        return event;
    }

    private Portfolio buy(String date, double numberOfShares)
    {
        return new PortfolioBuilder(account).buy(security, date, shares(numberOfShares), Values.Amount.factorize(100))
                        .addTo(client);
    }

    private void bookDividend(String date, LocalDate exDate)
    {
        bookDividend(account, date, exDate);
    }

    private void bookDividend(Account target, String date, LocalDate exDate)
    {
        bookDividend(target, date, exDate, 0);
    }

    private void bookDividend(Account target, String date, LocalDate exDate, double numberOfShares)
    {
        var t = new AccountTransaction(LocalDateTime.parse(date + "T00:00"), target.getCurrencyCode(),
                        Values.Amount.factorize(5), security, AccountTransaction.Type.DIVIDENDS);
        if (exDate != null)
            t.setExDate(exDate.atStartOfDay());
        t.setShares(shares(numberOfShares));
        target.addTransaction(t);
    }

    private List<ExpectedDividend> collect()
    {
        return new FutureDividendsCollector(client).collect(TODAY);
    }

    @Test
    public void testExDateInFutureUsesCurrentHoldings()
    {
        var portfolio = buy("2026-01-10", 10);
        var event = addEvent(security, "2026-12-15", "2026-12-20", eur(0.50));

        var result = collect();

        assertThat(result, hasSize(1));
        var expected = result.get(0);
        assertThat(expected.security(), is(security));
        assertThat(expected.portfolio(), is(portfolio));
        assertThat(expected.account(), is(account));
        assertThat(expected.event(), is(event));
        assertThat(expected.shares(), is(shares(10)));
        assertThat(expected.amount(), is(eur(5.00)));
    }

    @Test
    public void testExDatePassedAndPaymentPendingIsExpected()
    {
        buy("2026-01-10", 10);
        addEvent(security, "2026-11-25", "2026-12-05", eur(0.50));

        assertThat(collect(), hasSize(1));
    }

    @Test
    public void testDividendBookedWithExDateIsNotExpected()
    {
        buy("2026-01-10", 10);
        addEvent(security, "2026-11-25", "2026-12-05", eur(0.50));
        bookDividend("2026-11-27", LocalDate.of(2026, 11, 25));

        assertThat(collect(), is(empty()));
    }

    @Test
    public void testDividendBookedWithoutExDateIsMatchedByPaymentDate()
    {
        buy("2026-01-10", 10);
        addEvent(security, "2026-11-20", "2026-11-25", eur(0.50));
        bookDividend("2026-11-26", null);

        assertThat(collect(), is(empty()));
    }

    /**
     * A booking without ex-date is matched to the event with the closest
     * payment date, even if that event has no amount.
     */
    @Test
    public void testBookingIsNotMatchedToNeighborOfEventWithoutAmount()
    {
        buy("2026-01-10", 10);
        addEvent(security, "2026-11-20", "2026-11-25", null);
        addEvent(security, "2026-11-23", "2026-11-28", eur(0.50));
        bookDividend("2026-11-25", null);

        var result = collect();

        assertThat(result, hasSize(1));
        assertThat(result.get(0).event().getDate(), is(LocalDate.of(2026, 11, 23)));
    }

    @Test
    public void testBookingOfAnotherDividendDoesNotCount()
    {
        buy("2026-01-10", 10);
        addEvent(security, "2026-08-20", "2026-08-25", eur(0.50));
        addEvent(security, "2026-11-20", "2026-11-25", eur(0.50));
        bookDividend("2026-08-25", null);
        bookDividend("2026-08-25", LocalDate.of(2026, 8, 20));

        var result = collect();

        assertThat(result, hasSize(1));
        assertThat(result.get(0).event().getDate(), is(LocalDate.of(2026, 11, 20)));
    }

    @Test
    public void testForgottenDividendWithinLookBackPeriodIsExpected()
    {
        buy("2026-01-10", 10);
        addEvent(security, "2026-11-15", "2026-11-20", eur(0.50)); // 10 days ago

        assertThat(collect(), hasSize(1));
    }

    @Test
    public void testDividendOlderThanLookBackPeriodIsIgnored()
    {
        buy("2026-01-10", 10);
        addEvent(security, "2026-11-14", "2026-11-19", eur(0.50)); // 11 days ago

        assertThat(collect(), is(empty()));
        assertThat(new FutureDividendsCollector(client, 11).collect(TODAY), hasSize(1));
    }

    @Test
    public void testExDateIsUsedWithoutPaymentDate()
    {
        buy("2026-01-10", 10);
        addEvent(security, "2026-11-19", null, eur(0.50)); // 11 days ago
        addEvent(security, "2026-12-10", null, eur(0.50));

        var result = collect();

        assertThat(result, hasSize(1));
        assertThat(result.get(0).event().getDate(), is(LocalDate.of(2026, 12, 10)));
    }

    @Test
    public void testPurchaseOnExDateDoesNotCount()
    {
        buy("2026-12-15", 10);
        addEvent(security, "2026-12-15", "2026-12-20", eur(0.50));

        assertThat(collect(), is(empty()));
    }

    @Test
    public void testPurchaseOnDayBeforeExDateCounts()
    {
        buy("2026-12-14", 10);
        addEvent(security, "2026-12-15", "2026-12-20", eur(0.50));

        assertThat(collect(), hasSize(1));
    }

    @Test
    public void testSaleBeforeExDateReducesShares()
    {
        var portfolio = buy("2026-01-10", 10);
        var sell = new BuySellEntry(portfolio, account);
        sell.setType(PortfolioTransaction.Type.SELL);
        sell.setDate(LocalDateTime.parse("2026-12-01T00:00"));
        sell.setSecurity(security);
        sell.setShares(shares(4));
        sell.setCurrencyCode(CurrencyUnit.EUR);
        sell.setAmount(Values.Amount.factorize(40));
        sell.insert();

        addEvent(security, "2026-12-15", "2026-12-20", eur(0.50));

        var result = collect();

        assertThat(result, hasSize(1));
        assertThat(result.get(0).shares(), is(shares(6)));
        assertThat(result.get(0).amount(), is(eur(3.00)));
    }

    @Test
    public void testNoSharesNoDividend()
    {
        addEvent(security, "2026-12-15", "2026-12-20", eur(0.50));

        assertThat(collect(), is(empty()));
    }

    @Test
    public void testOneEntryPerPortfolio()
    {
        var first = buy("2026-01-10", 10);
        var otherAccount = new AccountBuilder().addTo(client);
        var second = new PortfolioBuilder(otherAccount)
                        .buy(security, "2026-02-10", shares(5), Values.Amount.factorize(50)).addTo(client);
        addEvent(security, "2026-12-15", "2026-12-20", eur(0.50));

        var result = collect();

        assertThat(result, hasSize(2));
        var a = result.stream().filter(d -> d.portfolio() == first).findFirst().orElseThrow();
        var b = result.stream().filter(d -> d.portfolio() == second).findFirst().orElseThrow();
        assertThat(a.account(), is(account));
        assertThat(a.amount(), is(eur(5.00)));
        assertThat(b.account(), is(otherAccount));
        assertThat(b.amount(), is(eur(2.50)));
    }

    @Test
    public void testTransferBetweenPortfoliosBeforeExDate()
    {
        var source = buy("2026-01-10", 10);
        var target = new PortfolioBuilder(account).addTo(client);

        var transfer = new PortfolioTransferEntry(source, target);
        transfer.setDate(LocalDateTime.parse("2026-12-01T00:00"));
        transfer.setSecurity(security);
        transfer.setShares(shares(10));
        transfer.setAmount(Values.Amount.factorize(100));
        transfer.setCurrencyCode(CurrencyUnit.EUR);
        transfer.insert();

        addEvent(security, "2026-12-15", "2026-12-20", eur(0.50));

        var result = collect();

        assertThat(result, hasSize(1));
        assertThat(result.get(0).portfolio(), is(target));
        assertThat(result.get(0).shares(), is(shares(10)));
    }

    @Test
    public void testAmountStaysInCurrencyOfTheEvent()
    {
        buy("2026-01-10", 10);
        addEvent(security, "2026-12-15", "2026-12-20", Money.of(CurrencyUnit.USD, Values.Amount.factorize(0.25)));

        var result = collect();

        assertThat(result, hasSize(1));
        assertThat(result.get(0).amount(), is(Money.of(CurrencyUnit.USD, Values.Amount.factorize(2.50))));
    }

    @Test
    public void testFractionalSharesAreRoundedHalfUp()
    {
        buy("2026-01-10", 2.5);
        addEvent(security, "2026-12-15", "2026-12-20", eur(0.33)); // 0.825 EUR

        var result = collect();

        assertThat(result, hasSize(1));
        assertThat(result.get(0).amount(), is(eur(0.83)));
    }

    @Test
    public void testResultIsSortedByPaymentDate()
    {
        buy("2026-01-10", 10);
        var other = new SecurityBuilder().addTo(client);
        other.setName("Other");
        new PortfolioBuilder(account).buy(other, "2026-01-10", shares(10), Values.Amount.factorize(100))
                        .addTo(client);

        addEvent(security, "2026-12-15", "2027-01-20", eur(0.50));
        addEvent(other, "2026-12-10", "2026-12-12", eur(0.50));

        var result = collect();

        assertThat(result, hasSize(2));
        assertThat(result.get(0).security(), is(other));
        assertThat(result.get(1).security(), is(security));
    }

    @Test
    public void testOnlyThePortfolioWithoutBookingIsExpected()
    {
        var first = buy("2026-01-10", 10);
        var otherAccount = new AccountBuilder().addTo(client);
        var second = new PortfolioBuilder(otherAccount)
                        .buy(security, "2026-02-10", shares(5), Values.Amount.factorize(50)).addTo(client);
        addEvent(security, "2026-11-20", "2026-11-25", eur(0.50));
        bookDividend(account, "2026-11-25", LocalDate.of(2026, 11, 20));

        var result = collect();

        assertThat(result, hasSize(1));
        assertThat(result.get(0).portfolio(), is(second));
        assertThat(result.get(0).account(), is(otherAccount));
        assertThat(first.getReferenceAccount(), is(account));
    }

    @Test
    public void testBookingOnReferenceAccountCoversItsOwnPortfolio()
    {
        var first = buy("2026-01-10", 10);
        var otherAccount = new AccountBuilder().addTo(client);
        new PortfolioBuilder(otherAccount).buy(security, "2026-02-10", shares(5), Values.Amount.factorize(50))
                        .addTo(client);
        addEvent(security, "2026-11-20", "2026-11-25", eur(0.50));
        // the dividend of the second portfolio is booked, the first is open
        bookDividend(otherAccount, "2026-11-25", LocalDate.of(2026, 11, 20));

        var result = collect();

        assertThat(result, hasSize(1));
        assertThat(result.get(0).portfolio(), is(first));
        assertThat(result.get(0).amount(), is(eur(5.00)));
    }

    @Test
    public void testBookingWithoutExDateCoversOnlyOnePortfolio()
    {
        buy("2026-01-10", 10);
        var otherAccount = new AccountBuilder().addTo(client);
        var second = new PortfolioBuilder(otherAccount)
                        .buy(security, "2026-02-10", shares(5), Values.Amount.factorize(50)).addTo(client);
        addEvent(security, "2026-11-20", "2026-11-25", eur(0.50));
        bookDividend(account, "2026-11-26", null);

        var result = collect();

        assertThat(result, hasSize(1));
        assertThat(result.get(0).portfolio(), is(second));
    }

    @Test
    public void testBookingOnAnotherAccountCoversThePortfolio()
    {
        buy("2026-01-10", 10);
        var otherAccount = new AccountBuilder().addTo(client);
        addEvent(security, "2026-11-20", "2026-11-25", eur(0.50));
        bookDividend(otherAccount, "2026-11-25", LocalDate.of(2026, 11, 20));

        assertThat(collect(), is(empty()));
    }

    @Test
    public void testSurplusBookingOnReferenceAccountCoversOtherPortfolio()
    {
        buy("2026-01-10", 10);
        var otherAccount = new AccountBuilder().addTo(client);
        new PortfolioBuilder(otherAccount).buy(security, "2026-02-10", shares(5), Values.Amount.factorize(50))
                        .addTo(client);
        addEvent(security, "2026-11-20", "2026-11-25", eur(0.50));
        // both dividends booked on the account of the first portfolio
        bookDividend(account, "2026-11-25", LocalDate.of(2026, 11, 20));
        bookDividend(account, "2026-11-25", LocalDate.of(2026, 11, 20));

        assertThat(collect(), is(empty()));
    }

    /**
     * Two portfolios book the dividends of a US security on the same USD
     * account. The number of shares tells which portfolio is booked.
     */
    @Test
    public void testBookingOnCurrencyAccountIsMatchedByShares()
    {
        var first = buy("2026-01-10", 10);
        var otherAccount = new AccountBuilder().addTo(client);
        var second = new PortfolioBuilder(otherAccount)
                        .buy(security, "2026-02-10", shares(5), Values.Amount.factorize(50)).addTo(client);
        var usd = new AccountBuilder(CurrencyUnit.USD).addTo(client);
        addEvent(security, "2026-11-20", "2026-11-25", Money.of(CurrencyUnit.USD, Values.Amount.factorize(0.50)));

        bookDividend(usd, "2026-11-25", LocalDate.of(2026, 11, 20), 5);

        var result = collect();
        assertThat(result, hasSize(1));
        assertThat(result.get(0).portfolio(), is(first));

        bookDividend(usd, "2026-11-25", LocalDate.of(2026, 11, 20), 10);
        assertThat(collect(), is(empty()));
        assertThat(second.getReferenceAccount(), is(otherAccount));
    }

    @Test
    public void testBookingOnCurrencyAccountIsMatchedBySharesOtherWayRound()
    {
        buy("2026-01-10", 10);
        var otherAccount = new AccountBuilder().addTo(client);
        var second = new PortfolioBuilder(otherAccount)
                        .buy(security, "2026-02-10", shares(5), Values.Amount.factorize(50)).addTo(client);
        var usd = new AccountBuilder(CurrencyUnit.USD).addTo(client);
        addEvent(security, "2026-11-20", "2026-11-25", Money.of(CurrencyUnit.USD, Values.Amount.factorize(0.50)));

        bookDividend(usd, "2026-11-25", LocalDate.of(2026, 11, 20), 10);

        var result = collect();
        assertThat(result, hasSize(1));
        assertThat(result.get(0).portfolio(), is(second));
        assertThat(result.get(0).amount(), is(Money.of(CurrencyUnit.USD, Values.Amount.factorize(2.50))));
    }

    /**
     * A booking with matching shares on another account takes precedence over
     * a booking on the reference account with different shares.
     */
    @Test
    public void testMatchingSharesTakePrecedenceOverReferenceAccount()
    {
        var first = buy("2026-01-10", 10);
        var otherAccount = new AccountBuilder().addTo(client);
        new PortfolioBuilder(otherAccount).buy(security, "2026-02-10", shares(5), Values.Amount.factorize(50))
                        .addTo(client);
        addEvent(security, "2026-11-20", "2026-11-25", eur(0.50));

        // the dividend of the second portfolio is booked on the account of
        // the first portfolio
        bookDividend(account, "2026-11-25", LocalDate.of(2026, 11, 20), 5);

        var result = collect();
        assertThat(result, hasSize(1));
        assertThat(result.get(0).portfolio(), is(first));
    }

    /**
     * With the same number of shares in both portfolios, the reference
     * account decides.
     */
    @Test
    public void testSameSharesAreMatchedByReferenceAccount()
    {
        var first = buy("2026-01-10", 5);
        var otherAccount = new AccountBuilder().addTo(client);
        new PortfolioBuilder(otherAccount).buy(security, "2026-02-10", shares(5), Values.Amount.factorize(50))
                        .addTo(client);
        addEvent(security, "2026-11-20", "2026-11-25", eur(0.50));

        bookDividend(otherAccount, "2026-11-25", LocalDate.of(2026, 11, 20), 5);

        var result = collect();
        assertThat(result, hasSize(1));
        assertThat(result.get(0).portfolio(), is(first));
        assertThat(result.get(0).account(), is(account));
    }

    /**
     * Two bookings with the same number of shares: the one on the reference
     * account of another portfolio is left for that portfolio.
     */
    @Test
    public void testBookingOnReferenceAccountOfAnotherPortfolioIsLeftForIt()
    {
        buy("2026-01-10", 100);
        var accountB = new AccountBuilder().addTo(client);
        var second = new PortfolioBuilder(accountB)
                        .buy(security, "2026-01-10", shares(200), Values.Amount.factorize(200)).addTo(client);
        var accountC = new AccountBuilder().addTo(client);
        new PortfolioBuilder(accountC).buy(security, "2026-01-10", shares(300), Values.Amount.factorize(300))
                        .addTo(client);
        var other = new AccountBuilder().addTo(client);
        addEvent(security, "2026-11-20", "2026-11-25", eur(0.50));

        bookDividend(accountC, "2026-11-25", LocalDate.of(2026, 11, 20), 100);
        bookDividend(other, "2026-11-25", LocalDate.of(2026, 11, 20), 100);

        var result = collect();
        assertThat(result, hasSize(1));
        assertThat(result.get(0).portfolio(), is(second));
    }

    @Test
    public void testSharedReferenceAccountIsMatchedByShares()
    {
        var first = buy("2026-01-10", 10);
        buy("2026-02-10", 5);
        addEvent(security, "2026-11-20", "2026-11-25", eur(0.50));

        bookDividend(account, "2026-11-25", LocalDate.of(2026, 11, 20), 5);

        var result = collect();
        assertThat(result, hasSize(1));
        assertThat(result.get(0).portfolio(), is(first));
    }

    @Test
    public void testSharedReferenceAccountCountsBookings()
    {
        buy("2026-01-10", 10);
        buy("2026-02-10", 5);
        addEvent(security, "2026-11-20", "2026-11-25", eur(0.50));

        assertThat(collect(), hasSize(2));

        bookDividend(account, "2026-11-25", LocalDate.of(2026, 11, 20));
        assertThat(collect(), hasSize(1));

        bookDividend(account, "2026-11-25", LocalDate.of(2026, 11, 20));
        assertThat(collect(), is(empty()));
    }

    @Test
    public void testEventsWithSameExDateShareTheBookings()
    {
        buy("2026-01-10", 10);
        addEvent(security, "2026-11-20", "2026-11-25", eur(0.50)); // regular
        addEvent(security, "2026-11-20", "2026-11-25", eur(2.00)); // special

        assertThat(collect(), hasSize(2));

        bookDividend(account, "2026-11-25", LocalDate.of(2026, 11, 20));
        assertThat(collect(), hasSize(1));
    }

    @Test
    public void testLookBackPeriodOfZeroDays()
    {
        buy("2026-11-29", 10);
        addEvent(security, "2026-11-30", "2026-11-30", eur(0.50));
        addEvent(security, "2026-11-28", "2026-11-29", eur(0.50));

        var result = new FutureDividendsCollector(client, 0).collect(TODAY);

        assertThat(result, hasSize(1));
        assertThat(result.get(0).event().getDate(), is(TODAY));
    }

    @Test
    public void testPurchaseOnExDateTodayDoesNotCountWithZeroDays()
    {
        buy("2026-11-30", 10);
        addEvent(security, "2026-11-30", "2026-11-30", eur(0.50));

        assertThat(new FutureDividendsCollector(client, 0).collect(TODAY), is(empty()));
    }

    /**
     * Two portfolios share the reference account; only the dividend of the
     * second portfolio is booked. Filtered to the first portfolio, its
     * dividend is still expected: the booking is matched against the whole
     * client, not against the filtered one.
     */
    @Test
    public void testFilterKeepsMatchingAgainstWholeClient()
    {
        var first = buy("2026-01-10", 10);
        var second = buy("2026-02-10", 5);
        addEvent(security, "2026-11-20", "2026-11-25", eur(0.50));
        bookDividend(account, "2026-11-25", LocalDate.of(2026, 11, 20), 5);

        var collector = new FutureDividendsCollector(client);

        var result = collector.collect(TODAY, new PortfolioClientFilter(first).filter(client));
        assertThat(result, hasSize(1));
        assertThat(result.get(0).portfolio(), is(first));
        assertThat(result.get(0).amount(), is(eur(5.00)));

        assertThat(collector.collect(TODAY, new PortfolioClientFilter(second).filter(client)), is(empty()));
    }

    /**
     * A weighted filter scales the shares; the booking of a dividend keeps
     * its ex-date because it is matched against the whole client.
     */
    @Test
    public void testWeightedFilterScalesSharesAndKeepsBookings()
    {
        var portfolio = buy("2026-01-10", 10);
        addEvent(security, "2026-11-01", "2026-11-10", eur(0.50)); // booked late
        addEvent(security, "2026-12-15", "2026-12-20", eur(0.50));
        bookDividend(account, "2026-11-20", LocalDate.of(2026, 11, 1), 10);

        var half = Classification.ONE_HUNDRED_PERCENT / 2;
        var filtered = new PortfolioClientFilter(List.of(portfolio), List.of(account),
                        Map.of(portfolio, half, account, half)).filter(client);

        var result = new FutureDividendsCollector(client, 30).collect(TODAY, filtered);

        assertThat(result, hasSize(1));
        assertThat(result.get(0).event().getDate(), is(LocalDate.of(2026, 12, 15)));
        assertThat(result.get(0).portfolio(), is(portfolio));
        assertThat(result.get(0).shares(), is(shares(5)));
        assertThat(result.get(0).amount(), is(eur(2.50)));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testNegativeLookBackPeriodIsRejected()
    {
        new FutureDividendsCollector(client, -1);
    }
}
