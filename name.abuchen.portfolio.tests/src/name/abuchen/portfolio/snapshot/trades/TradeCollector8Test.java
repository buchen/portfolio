package name.abuchen.portfolio.snapshot.trades;

import static name.abuchen.portfolio.junit.PortfolioBuilder.amountOf;
import static name.abuchen.portfolio.junit.PortfolioBuilder.sharesOf;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import name.abuchen.portfolio.junit.PortfolioBuilder;
import name.abuchen.portfolio.junit.SecurityBuilder;
import name.abuchen.portfolio.junit.TestCurrencyConverter;
import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.BuySellEntry;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.PortfolioTransferEntry;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.TransactionPair;
import name.abuchen.portfolio.money.CurrencyUnit;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.snapshot.filter.ClientFilter;
import name.abuchen.portfolio.snapshot.filter.PortfolioClientFilter;

/**
 * Tests for {@link SameDayTransferOrder}: a sale out of a portfolio on the day
 * the remaining shares are transferred to another portfolio.
 */
@SuppressWarnings("nls")
public class TradeCollector8Test
{
    private static final class Fixture
    {
        final Client client = new Client();
        final Security security = new SecurityBuilder().addTo(client);
        final Portfolio portfolioA;
        final Portfolio portfolioB;

        /**
         * Three lots with 10 shares each in portfolio A: 1000, 1500 and 2000
         * EUR. On 2019-05-15, 0.5 shares are sold out of A and the remaining
         * 29.5 shares are transferred to B.
         */
        Fixture(String saleDate, String transferDate)
        {
            portfolioA = new PortfolioBuilder(new Account("one")) //
                            .buy(security, "2018-04-01", sharesOf(10), amountOf(1000)) //
                            .buy(security, "2018-09-01", sharesOf(10), amountOf(1500)) //
                            .buy(security, "2019-02-01", sharesOf(10), amountOf(2000)) //
                            .sell(security, saleDate, sharesOf(0.5), amountOf(100)) //
                            .addTo(client);

            portfolioB = new PortfolioBuilder(new Account("two")).addTo(client);

            transfer(portfolioA, portfolioB, transferDate, 29.5);
        }

        void transfer(Portfolio from, Portfolio to, String date, double shares)
        {
            var transfer = new PortfolioTransferEntry(from, to);
            transfer.setSecurity(security);
            transfer.setDate(date.indexOf('T') < 0 ? LocalDateTime.parse(date + "T00:00") : LocalDateTime.parse(date));
            transfer.setShares(sharesOf(shares));
            transfer.setAmount(amountOf(shares * 100));
            transfer.setCurrencyCode(security.getCurrencyCode());
            transfer.insert();
        }

        Trade closedTrade() throws TradeCollectorException
        {
            var trades = new TradeCollector(client, new TestCurrencyConverter()).collect(security);
            var closed = trades.stream().filter(Trade::isClosed).toList();
            assertThat(closed.size(), is(1));
            return closed.get(0);
        }
    }

    private static Money eur(double amount)
    {
        return Money.of(CurrencyUnit.EUR, amountOf(amount));
    }

    @Test
    public void testSaleIsMatchedBeforeTransferOnSameDayWithoutTime() throws TradeCollectorException
    {
        var fixture = new Fixture("2019-05-15", "2019-05-15");

        var closed = fixture.closedTrade();
        assertThat(closed.getPortfolio(), is(fixture.portfolioA));

        // 0.5 shares of the oldest lot: 1000 * 0.5 / 10
        assertThat(closed.getEntryValue(), is(eur(50)));

        var open = new TradeCollector(fixture.client, new TestCurrencyConverter()).collect(fixture.security).stream()
                        .filter(t -> !t.isClosed()).toList();
        assertThat(open.size(), is(1));
        assertThat(open.get(0).getPortfolio(), is(fixture.portfolioB));
        assertThat(open.get(0).getShares(), is(sharesOf(29.5)));
        assertThat(open.get(0).getEntryValue(), is(eur(4450)));
    }

    @Test
    public void testSaleWithoutTimeAndTransferWithTime() throws TradeCollectorException
    {
        var fixture = new Fixture("2019-05-15", "2019-05-15T00:01");

        assertThat(fixture.closedTrade().getEntryValue(), is(eur(50)));
    }

    @Test
    public void testSaleWithTimeAndTransferWithoutTime() throws TradeCollectorException
    {
        var fixture = new Fixture("2019-05-15T16:06", "2019-05-15");

        assertThat(fixture.closedTrade().getEntryValue(), is(eur(50)));
    }

    @Test
    public void testSaleIsMatchedBeforeTransferInFilteredView() throws TradeCollectorException
    {
        // the transfer is entered before the sale, so in the list of the
        // portfolio it comes first
        var client = new Client();
        var security = new SecurityBuilder().addTo(client);

        var portfolioA = new PortfolioBuilder(new Account("one")) //
                        .buy(security, "2018-04-01", sharesOf(10), amountOf(1000)) //
                        .buy(security, "2018-09-01", sharesOf(10), amountOf(1500)) //
                        .buy(security, "2019-02-01", sharesOf(10), amountOf(2000)) //
                        .addTo(client);
        var portfolioB = new PortfolioBuilder(new Account("two")).addTo(client);

        var transfer = new PortfolioTransferEntry(portfolioA, portfolioB);
        transfer.setSecurity(security);
        transfer.setDate(LocalDateTime.parse("2019-05-15T00:00"));
        transfer.setShares(sharesOf(29.5));
        transfer.setAmount(amountOf(2950));
        transfer.setCurrencyCode(security.getCurrencyCode());
        transfer.insert();

        var sale = new BuySellEntry(portfolioA, portfolioA.getReferenceAccount());
        sale.setType(PortfolioTransaction.Type.SELL);
        sale.setSecurity(security);
        sale.setDate(LocalDateTime.parse("2019-05-15T00:00"));
        sale.setShares(sharesOf(0.5));
        sale.setAmount(amountOf(100));
        sale.setCurrencyCode(security.getCurrencyCode());
        sale.insert();

        // unfiltered and with only portfolio A selected (the transfer then
        // becomes an outbound delivery), the sale consumes the oldest lot
        var filters = List.of(ClientFilter.NO_FILTER, new PortfolioClientFilter(portfolioA),
                        new PortfolioClientFilter(portfolioA, portfolioA.getReferenceAccount()));

        for (var filter : filters)
        {
            var filtered = filter.filter(client);
            var trades = new TradeCollector(filtered, new TestCurrencyConverter()).collect(security);

            var closed = trades.stream().filter(Trade::isClosed)
                            .filter(t -> t.getShares() == sharesOf(0.5)).toList();
            assertThat(closed.size(), is(1));
            assertThat(closed.get(0).getEntryValue(), is(eur(50)));
        }
    }

    @Test
    public void testTimeDecidesIfBothHaveTime() throws TradeCollectorException
    {
        // transfer first: the transfer takes the oldest 29.5 shares and the
        // sale consumes the remaining 0.5 shares of the newest lot
        var fixture = new Fixture("2019-05-15T10:00", "2019-05-15T09:00");

        assertThat(fixture.closedTrade().getEntryValue(), is(eur(100)));
    }

    @Test
    public void testSaleOnTargetPortfolioStaysAfterTransfer() throws TradeCollectorException
    {
        var client = new Client();
        var security = new SecurityBuilder().addTo(client);

        var portfolioA = new PortfolioBuilder(new Account("one")) //
                        .buy(security, "2019-05-15", sharesOf(10), amountOf(1000)) //
                        .addTo(client);

        var portfolioB = new PortfolioBuilder(new Account("two")) //
                        .sell(security, "2019-05-15", sharesOf(10), amountOf(1200)) //
                        .addTo(client);

        var transfer = new PortfolioTransferEntry(portfolioA, portfolioB);
        transfer.setSecurity(security);
        transfer.setDate(LocalDateTime.parse("2019-05-15T00:00"));
        transfer.setShares(sharesOf(10));
        transfer.setAmount(amountOf(1000));
        transfer.setCurrencyCode(security.getCurrencyCode());
        transfer.insert();

        var trades = new TradeCollector(client, new TestCurrencyConverter()).collect(security);

        assertThat(trades.size(), is(1));
        assertThat(trades.get(0).getPortfolio(), is(portfolioB));
        assertThat(trades.get(0).getProfitLoss(), is(eur(200)));
    }

    @Test
    public void testSaleIsNotMovedBeforePurchaseThatCoversIt() throws TradeCollectorException
    {
        // transfer and purchase carry a time, the sale does not: the comparator
        // sorts transfer, purchase, sale. Moving the sale in front of the
        // transfer would also move it in front of the purchase that provides
        // the shares.
        var client = new Client();
        var security = new SecurityBuilder().addTo(client);

        var portfolioA = new PortfolioBuilder(new Account("one")) //
                        .buy(security, "2019-05-14", sharesOf(10), amountOf(1000)) //
                        .buy(security, "2019-05-15T16:00", sharesOf(10), amountOf(2000)) //
                        .sell(security, "2019-05-15", sharesOf(5), amountOf(1100)) //
                        .addTo(client);

        var portfolioB = new PortfolioBuilder(new Account("two")).addTo(client);

        var transfer = new PortfolioTransferEntry(portfolioA, portfolioB);
        transfer.setSecurity(security);
        transfer.setDate(LocalDateTime.parse("2019-05-15T10:00"));
        transfer.setShares(sharesOf(10));
        transfer.setAmount(amountOf(1000));
        transfer.setCurrencyCode(security.getCurrencyCode());
        transfer.insert();

        var closed = new TradeCollector(client, new TestCurrencyConverter()).collect(security).stream()
                        .filter(Trade::isClosed).toList();

        assertThat(closed.size(), is(1));
        assertThat(closed.get(0).getPortfolio(), is(portfolioA));
        assertThat(closed.get(0).getEntryValue(), is(eur(1000)));
    }

    @Test
    public void testSaleIsNotMovedBeforeTransferThatHappenedEarlierByTime() throws TradeCollectorException
    {
        // the first transfer has no time, the second one happened at 20:00 and
        // the sale at 22:00: the sale must stay behind the second transfer
        var client = new Client();
        var security = new SecurityBuilder().addTo(client);

        var portfolioA = new PortfolioBuilder(new Account("one")) //
                        .buy(security, "2019-01-01", sharesOf(10), amountOf(1000)) //
                        .buy(security, "2019-02-01", sharesOf(10), amountOf(2000)) //
                        .buy(security, "2019-03-01", sharesOf(10), amountOf(3000)) //
                        .sell(security, "2019-05-15T22:00", sharesOf(1), amountOf(400)) //
                        .addTo(client);

        var portfolioB = new PortfolioBuilder(new Account("two")).addTo(client);

        for (var date : new String[] { "2019-05-15T00:00", "2019-05-15T20:00" })
        {
            var transfer = new PortfolioTransferEntry(portfolioA, portfolioB);
            transfer.setSecurity(security);
            transfer.setDate(LocalDateTime.parse(date));
            transfer.setShares(sharesOf(10));
            transfer.setAmount(amountOf(1000));
            transfer.setCurrencyCode(security.getCurrencyCode());
            transfer.insert();
        }

        var closed = new TradeCollector(client, new TestCurrencyConverter()).collect(security).stream()
                        .filter(Trade::isClosed).toList();

        assertThat(closed.size(), is(1));
        assertThat(closed.get(0).getEntryValue(), is(eur(300)));
    }

    @Test
    public void testOutboundDeliveryIsMatchedBeforeTransferOnSameDay() throws TradeCollectorException
    {
        var client = new Client();
        var security = new SecurityBuilder().addTo(client);

        var portfolioA = new PortfolioBuilder(new Account("one")) //
                        .buy(security, "2018-04-01", sharesOf(10), amountOf(1000)) //
                        .buy(security, "2019-02-01", sharesOf(10), amountOf(2000)) //
                        .outbound_delivery(security, "2019-05-15", sharesOf(1), amountOf(150), 0, 0) //
                        .addTo(client);

        var portfolioB = new PortfolioBuilder(new Account("two")).addTo(client);

        var transfer = new PortfolioTransferEntry(portfolioA, portfolioB);
        transfer.setSecurity(security);
        transfer.setDate(LocalDateTime.parse("2019-05-15T00:00"));
        transfer.setShares(sharesOf(19));
        transfer.setAmount(amountOf(1900));
        transfer.setCurrencyCode(security.getCurrencyCode());
        transfer.insert();

        var closed = new TradeCollector(client, new TestCurrencyConverter()).collect(security).stream()
                        .filter(Trade::isClosed).toList();

        assertThat(closed.size(), is(1));
        assertThat(closed.get(0).getPortfolio(), is(portfolioA));
        assertThat(closed.get(0).getEntryValue(), is(eur(100)));
    }

    @Test
    public void testRoundTripOnSameDayKeepsOrder()
    {
        var fixture = new Fixture("2019-05-15", "2019-05-15");
        fixture.transfer(fixture.portfolioB, fixture.portfolioA, "2019-05-15", 29.5);

        List<TransactionPair<?>> sorted = fixture.security.getTransactions(fixture.client);
        Collections.sort(sorted, TradeCollector.BY_DATE_AND_TYPE);

        var reordered = new ArrayList<>(sorted);
        SameDayTransferOrder.apply(reordered, TransactionPair::getTransaction, TransactionPair::getOwner);

        assertThat(reordered, is(sorted));
    }
}
