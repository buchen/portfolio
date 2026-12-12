package name.abuchen.portfolio.model;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import name.abuchen.portfolio.junit.PortfolioBuilder;
import name.abuchen.portfolio.junit.SecurityBuilder;
import name.abuchen.portfolio.money.CurrencyUnit;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.Values;

@SuppressWarnings("nls")
public class FundTransferLotBuilderTest
{
    @Test
    public void testBuildsFifoCarriedLotsAndAdjustsLastLotRounding()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(5),
                                        Values.Amount.factorize(500)) //
                        .buy(sourceFund, "2020-03-01", Values.Share.factorize(5),
                                        Values.Amount.factorize(601)) //
                        .addTo(client);

        PortfolioTransaction firstBuy = sourcePortfolio.getTransactions().get(0);
        PortfolioTransaction secondBuy = sourcePortfolio.getTransactions().get(1);

        List<FundTransferEntry.CarriedLot> lots = FundTransferLotBuilder.build(client, sourcePortfolio, sourceFund,
                        LocalDateTime.parse("2020-06-01T00:00"), Values.Share.factorize(7),
                        Values.Share.factorize(10), CurrencyUnit.EUR);

        assertThat(lots.size(), is(2));

        assertThat(lots.get(0).getAcquisitionDate(), is(LocalDate.parse("2020-01-01")));
        assertThat(lots.get(0).getSourceShares(), is(Values.Share.factorize(5)));
        assertThat(lots.get(0).getTargetShares(), is(Math.round(Values.Share.factorize(5) / 7d * 10d)));
        assertThat(lots.get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(500))));
        assertThat(lots.get(0).getSourceTransactionUUID(), is(firstBuy.getUUID()));

        assertThat(lots.get(1).getAcquisitionDate(), is(LocalDate.parse("2020-03-01")));
        assertThat(lots.get(1).getSourceShares(), is(Values.Share.factorize(2)));
        assertThat(lots.get(1).getTargetShares(), is(Values.Share.factorize(10) - lots.get(0).getTargetShares()));
        assertThat(lots.get(1).getAcquisitionValue(), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(240.4))));
        assertThat(lots.get(1).getSourceTransactionUUID(), is(secondBuy.getUUID()));

        assertThat(lots.stream().mapToLong(FundTransferEntry.CarriedLot::getTargetShares).sum(),
                        is(Values.Share.factorize(10)));
        assertThat(lots.stream().map(FundTransferEntry.CarriedLot::getAcquisitionValue)
                        .reduce(Money.of(CurrencyUnit.EUR, 0), Money::add),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(740.4))));
    }

    @Test
    public void testBuildConsumesPriorLiquidationsBeforeTransfer()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(10),
                                        Values.Amount.factorize(1000)) //
                        .sell(sourceFund, "2020-03-01", Values.Share.factorize(4),
                                        Values.Amount.factorize(600)) //
                        .addTo(client);

        PortfolioTransaction firstBuy = sourcePortfolio.getTransactions().get(0);

        List<FundTransferEntry.CarriedLot> lots = FundTransferLotBuilder.build(client, sourcePortfolio, sourceFund,
                        LocalDateTime.parse("2020-06-01T00:00"), Values.Share.factorize(3),
                        Values.Share.factorize(6), CurrencyUnit.EUR);

        assertThat(lots.size(), is(1));
        assertThat(lots.get(0).getAcquisitionDate(), is(LocalDate.parse("2020-01-01")));
        assertThat(lots.get(0).getSourceShares(), is(Values.Share.factorize(3)));
        assertThat(lots.get(0).getTargetShares(), is(Values.Share.factorize(6)));
        assertThat(lots.get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(300))));
        assertThat(lots.get(0).getSourceTransactionUUID(), is(firstBuy.getUUID()));
    }

    @Test
    public void testBuildIncludesInboundDeliveryWithoutCrossEntry()
    {
        var client = new Client();
        var sourceFund = new SecurityBuilder().addTo(client);
        var sourcePortfolio = new PortfolioBuilder().addTo(client);

        var delivery = new PortfolioTransaction();
        delivery.setType(PortfolioTransaction.Type.DELIVERY_INBOUND);
        delivery.setSecurity(sourceFund);
        delivery.setDateTime(LocalDateTime.parse("2020-01-01T00:00"));
        delivery.setShares(Values.Share.factorize(10));
        delivery.setMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1000)));
        sourcePortfolio.addTransaction(delivery);

        var lots = FundTransferLotBuilder.build(client, sourcePortfolio, sourceFund,
                        LocalDateTime.parse("2020-06-01T00:00"), Values.Share.factorize(5),
                        Values.Share.factorize(8), CurrencyUnit.EUR);

        assertThat(lots.size(), is(1));
        assertThat(lots.getFirst().getSourceTransactionUUID(), is(delivery.getUUID()));
        assertThat(lots.getFirst().getAcquisitionValue(), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(500))));
    }

    @Test
    public void testBuildIncludesLotsRecordedOnTransferDate()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-06-01", Values.Share.factorize(10),
                                        Values.Amount.factorize(1000)) //
                        .addTo(client);

        PortfolioTransaction firstBuy = sourcePortfolio.getTransactions().get(0);

        List<FundTransferEntry.CarriedLot> lots = FundTransferLotBuilder.build(client, sourcePortfolio, sourceFund,
                        LocalDateTime.parse("2020-06-01T00:00"), Values.Share.factorize(7),
                        Values.Share.factorize(11), CurrencyUnit.EUR);

        assertThat(lots.size(), is(1));
        assertThat(lots.get(0).getAcquisitionDate(), is(LocalDate.parse("2020-06-01")));
        assertThat(lots.get(0).getSourceShares(), is(Values.Share.factorize(7)));
        assertThat(lots.get(0).getTargetShares(), is(Values.Share.factorize(11)));
        assertThat(lots.get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(700))));
        assertThat(lots.get(0).getSourceTransactionUUID(), is(firstBuy.getUUID()));
    }

    @Test
    public void testBuildIncludesTransferredLotsRecordedOnTransferDate()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);

        Portfolio originalPortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-06-01", Values.Share.factorize(10),
                                        Values.Amount.factorize(1000)) //
                        .addTo(client);
        Portfolio sourcePortfolio = new PortfolioBuilder().addTo(client);

        PortfolioTransaction originalBuy = originalPortfolio.getTransactions().get(0);

        PortfolioTransferEntry transfer = new PortfolioTransferEntry(originalPortfolio, sourcePortfolio);
        transfer.setDate(LocalDateTime.parse("2020-06-01T00:00"));
        transfer.setSecurity(sourceFund);
        transfer.setShares(Values.Share.factorize(10));
        transfer.setAmount(Values.Amount.factorize(1000));
        transfer.setCurrencyCode(CurrencyUnit.EUR);
        transfer.insert();

        List<FundTransferEntry.CarriedLot> lots = FundTransferLotBuilder.build(client, sourcePortfolio, sourceFund,
                        LocalDateTime.parse("2020-06-01T00:00"), Values.Share.factorize(7),
                        Values.Share.factorize(11), CurrencyUnit.EUR);

        assertThat(lots.size(), is(1));
        assertThat(lots.get(0).getAcquisitionDate(), is(LocalDate.parse("2020-06-01")));
        assertThat(lots.get(0).getSourceShares(), is(Values.Share.factorize(7)));
        assertThat(lots.get(0).getTargetShares(), is(Values.Share.factorize(11)));
        assertThat(lots.get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(700))));
        assertThat(lots.get(0).getSourceTransactionUUID(), is(originalBuy.getUUID()));
    }

    @Test
    public void testBuildPreservesOriginalLotsAfterPreviousFundTransfer()
    {
        Client client = new Client();
        Security originalFund = new SecurityBuilder().addTo(client);
        Security sourceFund = new SecurityBuilder().addTo(client);

        Portfolio originalPortfolio = new PortfolioBuilder() //
                        .buy(originalFund, "2020-01-01", Values.Share.factorize(10),
                                        Values.Amount.factorize(1000)) //
                        .addTo(client);
        Portfolio sourcePortfolio = new PortfolioBuilder().addTo(client);

        PortfolioTransaction originalBuy = originalPortfolio.getTransactions().get(0);

        FundTransferEntry previousTransfer = new FundTransferEntry(originalPortfolio, sourcePortfolio);
        previousTransfer.setDate(LocalDateTime.parse("2020-06-01T00:00"));
        previousTransfer.setSourceSecurity(originalFund);
        previousTransfer.setTargetSecurity(sourceFund);
        previousTransfer.setSourceShares(Values.Share.factorize(8));
        previousTransfer.setTargetShares(Values.Share.factorize(8));
        previousTransfer.setSourceMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1200)));
        previousTransfer.setTargetMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1200)));
        previousTransfer.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-01-01"),
                        Values.Share.factorize(8), Values.Share.factorize(8),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(800)), originalBuy.getUUID()));
        previousTransfer.insert();

        List<FundTransferEntry.CarriedLot> lots = FundTransferLotBuilder.build(client, sourcePortfolio, sourceFund,
                        LocalDateTime.parse("2021-01-01T00:00"), Values.Share.factorize(4),
                        Values.Share.factorize(6), CurrencyUnit.EUR);

        assertThat(lots.size(), is(1));
        assertThat(lots.get(0).getAcquisitionDate(), is(LocalDate.parse("2020-01-01")));
        assertThat(lots.get(0).getSourceShares(), is(Values.Share.factorize(4)));
        assertThat(lots.get(0).getTargetShares(), is(Values.Share.factorize(6)));
        assertThat(lots.get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(400))));
        assertThat(lots.get(0).getSourceTransactionUUID(), is(originalBuy.getUUID()));
    }

    @Test
    public void testBuildProcessesSameDayPurchasesBeforeLiquidations()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-06-01", Values.Share.factorize(10), Values.Amount.factorize(1000)) //
                        .sell(sourceFund, "2020-06-01", Values.Share.factorize(4), Values.Amount.factorize(100)) //
                        .addTo(client);

        PortfolioTransaction sourceBuy = sourcePortfolio.getTransactions().get(0);

        List<FundTransferEntry.CarriedLot> lots = FundTransferLotBuilder.build(client, sourcePortfolio, sourceFund,
                        LocalDateTime.parse("2020-06-01T00:00"), Values.Share.factorize(3),
                        Values.Share.factorize(6), CurrencyUnit.EUR);

        assertThat(lots.size(), is(1));
        assertThat(lots.get(0).getSourceTransactionUUID(), is(sourceBuy.getUUID()));
        assertThat(lots.get(0).getSourceShares(), is(Values.Share.factorize(3)));
        assertThat(lots.get(0).getTargetShares(), is(Values.Share.factorize(6)));
        assertThat(lots.get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(300))));
    }

    @Test
    public void testSameDayComparatorIsStrictlyTransitiveForMixedTimedAndDateOnlyTransactions()
    {
        var security = new SecurityBuilder().addTo(new Client());
        var day = LocalDate.parse("2020-06-01");
        var times = List.of("00:00", "09:00", "12:00", "15:00");

        List<PortfolioTransaction> transactions = new ArrayList<>();
        for (var type : PortfolioTransaction.Type.values())
        {
            for (var time : times)
            {
                var tx = new PortfolioTransaction();
                tx.setType(type);
                tx.setSecurity(security);
                tx.setDateTime(LocalDateTime.parse(day + "T" + time));
                tx.setShares(Values.Share.factorize(1));
                tx.setMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(100)));
                transactions.add(tx);
            }
        }

        var comparator = FundTransferLotBuilder.BY_DATE_AND_HOLDINGS_ORDER;

        for (var a : transactions)
        {
            assertThat(comparator.compare(a, a), is(0));
            for (var b : transactions)
            {
                int ab = Integer.signum(comparator.compare(a, b));
                int ba = Integer.signum(comparator.compare(b, a));
                assertThat(ab, is(-ba));

                for (var c : transactions)
                {
                    int bc = Integer.signum(comparator.compare(b, c));
                    int ac = Integer.signum(comparator.compare(a, c));
                    if (ab > 0 && bc > 0)
                        assertTrue(ac > 0);
                    if (ab == 0)
                        assertThat(ac, is(bc));
                }
            }
        }

        // Verify date-only holdings-before-liquidation order is preserved
        var dateOnlyBuy = new PortfolioTransaction();
        dateOnlyBuy.setType(PortfolioTransaction.Type.BUY);
        dateOnlyBuy.setDateTime(LocalDateTime.parse("2020-06-01T00:00"));

        var dateOnlyTransferIn = new PortfolioTransaction();
        dateOnlyTransferIn.setType(PortfolioTransaction.Type.TRANSFER_IN);
        dateOnlyTransferIn.setDateTime(LocalDateTime.parse("2020-06-01T00:00"));

        var timedSell = new PortfolioTransaction();
        timedSell.setType(PortfolioTransaction.Type.SELL);
        timedSell.setDateTime(LocalDateTime.parse("2020-06-01T09:00"));

        var timedBuy = new PortfolioTransaction();
        timedBuy.setType(PortfolioTransaction.Type.BUY);
        timedBuy.setDateTime(LocalDateTime.parse("2020-06-01T15:00"));

        var dateOnlyTransferOut = new PortfolioTransaction();
        dateOnlyTransferOut.setType(PortfolioTransaction.Type.TRANSFER_OUT);
        dateOnlyTransferOut.setDateTime(LocalDateTime.parse("2020-06-01T00:00"));

        var dateOnlySell = new PortfolioTransaction();
        dateOnlySell.setType(PortfolioTransaction.Type.SELL);
        dateOnlySell.setDateTime(LocalDateTime.parse("2020-06-01T00:00"));

        assertTrue(comparator.compare(dateOnlyBuy, dateOnlyTransferIn) < 0);
        assertTrue(comparator.compare(dateOnlyTransferIn, timedSell) < 0);
        assertTrue(comparator.compare(timedSell, timedBuy) < 0);
        assertTrue(comparator.compare(timedBuy, dateOnlyTransferOut) < 0);
        assertTrue(comparator.compare(dateOnlyTransferOut, dateOnlySell) < 0);
    }

    @Test
    public void testBoundedTargetShareAllocationPreventsNonPositiveLots()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", 5L, Values.Amount.factorize(50)) //
                        .buy(sourceFund, "2020-02-01", 5L, Values.Amount.factorize(60)) //
                        .buy(sourceFund, "2020-03-01", 29L, Values.Amount.factorize(290)) //
                        .buy(sourceFund, "2020-04-01", 1L, Values.Amount.factorize(10)) //
                        .addTo(client);

        List<FundTransferEntry.CarriedLot> lots = FundTransferLotBuilder.build(client, sourcePortfolio, sourceFund,
                        LocalDateTime.parse("2020-06-01T00:00"), 40L, 4L, CurrencyUnit.EUR);

        assertThat(lots.size(), is(4));
        for (FundTransferEntry.CarriedLot lot : lots)
            assertTrue(lot.getTargetShares() > 0);
        assertThat(lots.stream().mapToLong(FundTransferEntry.CarriedLot::getTargetShares).sum(), is(4L));
        assertThat(lots.stream().mapToLong(FundTransferEntry.CarriedLot::getSourceShares).sum(), is(40L));

        assertThrows(IllegalArgumentException.class, () -> FundTransferLotBuilder.build(client, sourcePortfolio,
                        sourceFund, LocalDateTime.parse("2020-06-01T00:00"), 40L, 3L, CurrencyUnit.EUR));
    }

    @Test
    public void testBoundedTargetShareAllocationReservesAtLeastOneUnitForSmallLeadingLots()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", 1L, Values.Amount.factorize(10)) //
                        .buy(sourceFund, "2020-02-01", 1L, Values.Amount.factorize(10)) //
                        .buy(sourceFund, "2020-03-01", 98L, Values.Amount.factorize(980)) //
                        .addTo(client);

        List<FundTransferEntry.CarriedLot> lots = FundTransferLotBuilder.build(client, sourcePortfolio, sourceFund,
                        LocalDateTime.parse("2020-06-01T00:00"), 100L, 10L, CurrencyUnit.EUR);

        assertThat(lots.size(), is(3));
        assertThat(lots.get(0).getTargetShares(), is(1L));
        assertThat(lots.get(1).getTargetShares(), is(1L));
        assertThat(lots.get(2).getTargetShares(), is(8L));
    }

    @Test
    public void testSourceReplayConsumesRecordedNonFifoCarriedLots()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(10), Values.Amount.factorize(1000)) //
                        .buy(sourceFund, "2020-02-01", Values.Share.factorize(10), Values.Amount.factorize(2000)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);

        PortfolioTransaction janBuy = sourcePortfolio.getTransactions().get(0);
        PortfolioTransaction febBuy = sourcePortfolio.getTransactions().get(1);

        // Non-FIFO transfer: explicitly consumes 5 shares from the February lot
        FundTransferEntry nonFifoTransfer = new FundTransferEntry(sourcePortfolio, targetPortfolio);
        nonFifoTransfer.setDate(LocalDateTime.parse("2020-03-01T00:00"));
        nonFifoTransfer.setSourceSecurity(sourceFund);
        nonFifoTransfer.setTargetSecurity(targetFund);
        nonFifoTransfer.setSourceShares(Values.Share.factorize(5));
        nonFifoTransfer.setTargetShares(Values.Share.factorize(5));
        nonFifoTransfer.setSourceMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1100)));
        nonFifoTransfer.setTargetMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1100)));
        nonFifoTransfer.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-02-01"),
                        Values.Share.factorize(5), Values.Share.factorize(5),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1000)), febBuy.getUUID()));
        nonFifoTransfer.insert();

        List<FundTransferLotBuilder.AvailableLot> available = FundTransferLotBuilder.getAvailableLots(client,
                        sourcePortfolio, sourceFund, LocalDateTime.parse("2020-04-01T00:00"));
        assertThat(available.size(), is(2));
        assertThat(available.get(0).sourceTransactionUUID(), is(janBuy.getUUID()));
        assertThat(available.get(0).shares(), is(Values.Share.factorize(10)));
        assertThat(available.get(0).acquisitionValue(), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1000))));
        assertThat(available.get(1).sourceTransactionUUID(), is(febBuy.getUUID()));
        assertThat(available.get(1).shares(), is(Values.Share.factorize(5)));
        assertThat(available.get(1).acquisitionValue(), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1000))));

        List<FundTransferEntry.CarriedLot> nextLots = FundTransferLotBuilder.build(client, sourcePortfolio, sourceFund,
                        LocalDateTime.parse("2020-04-01T00:00"), Values.Share.factorize(12), Values.Share.factorize(12),
                        CurrencyUnit.EUR);
        assertThat(nextLots.size(), is(2));
        assertThat(nextLots.get(0).getSourceTransactionUUID(), is(janBuy.getUUID()));
        assertThat(nextLots.get(0).getSourceShares(), is(Values.Share.factorize(10)));
        assertThat(nextLots.get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1000))));
        assertThat(nextLots.get(1).getSourceTransactionUUID(), is(febBuy.getUUID()));
        assertThat(nextLots.get(1).getSourceShares(), is(Values.Share.factorize(2)));
        assertThat(nextLots.get(1).getAcquisitionValue(), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(400))));
    }

    @Test
    public void testChainedCrossCurrencyTransferPreservesInheritedCurrency()
    {
        Client client = new Client();
        Security eurFund = new SecurityBuilder(CurrencyUnit.EUR).addTo(client);
        Security usdFund = new SecurityBuilder(CurrencyUnit.USD).addTo(client);

        Portfolio portfolio = new PortfolioBuilder() //
                        .buy(eurFund, "2020-01-01", Values.Share.factorize(10), Values.Amount.factorize(1000)) //
                        .addTo(client);
        PortfolioTransaction eurBuy = portfolio.getTransactions().get(0);

        // First transfer: EUR fund -> USD fund carrying EUR acquisition basis
        FundTransferEntry eurToUsd = new FundTransferEntry(portfolio, portfolio);
        eurToUsd.setDate(LocalDateTime.parse("2020-06-01T00:00"));
        eurToUsd.setSourceSecurity(eurFund);
        eurToUsd.setTargetSecurity(usdFund);
        eurToUsd.setSourceShares(Values.Share.factorize(10));
        eurToUsd.setTargetShares(Values.Share.factorize(10));
        eurToUsd.setSourceMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1200)));
        eurToUsd.setTargetMonetaryAmount(Money.of(CurrencyUnit.USD, Values.Amount.factorize(1300)));
        eurToUsd.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-01-01"),
                        Values.Share.factorize(10), Values.Share.factorize(10),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1000)), eurBuy.getUUID()));
        eurToUsd.insert();

        // Additional direct USD purchase of the USD fund
        PortfolioTransaction usdBuy = new PortfolioTransaction();
        usdBuy.setType(PortfolioTransaction.Type.DELIVERY_INBOUND);
        usdBuy.setSecurity(usdFund);
        usdBuy.setDateTime(LocalDateTime.parse("2020-09-01T00:00"));
        usdBuy.setShares(Values.Share.factorize(5));
        usdBuy.setMonetaryAmount(Money.of(CurrencyUnit.USD, Values.Amount.factorize(600)));
        portfolio.addTransaction(usdBuy);

        // Second transfer out of USD fund into a third fund
        List<FundTransferEntry.CarriedLot> lots = FundTransferLotBuilder.build(client, portfolio, usdFund,
                        LocalDateTime.parse("2021-01-01T00:00"), Values.Share.factorize(12), Values.Share.factorize(12),
                        CurrencyUnit.USD);

        assertThat(lots.size(), is(2));
        assertThat(lots.get(0).getAcquisitionDate(), is(LocalDate.parse("2020-01-01")));
        assertThat(lots.get(0).getSourceShares(), is(Values.Share.factorize(10)));
        assertThat(lots.get(0).getAcquisitionValue(), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1000))));
        assertThat(lots.get(0).getSourceTransactionUUID(), is(eurBuy.getUUID()));

        assertThat(lots.get(1).getAcquisitionDate(), is(LocalDate.parse("2020-09-01")));
        assertThat(lots.get(1).getSourceShares(), is(Values.Share.factorize(2)));
        assertThat(lots.get(1).getAcquisitionValue(), is(Money.of(CurrencyUnit.USD, Values.Amount.factorize(240))));
        assertThat(lots.get(1).getSourceTransactionUUID(), is(usdBuy.getUUID()));
    }

    @Test
    public void testPortfolioTransferReconstructedBeforeLaterSameDaySale()
    {
        Client client = new Client();
        Security fund = new SecurityBuilder().addTo(client);

        Portfolio originalPortfolio = new PortfolioBuilder() //
                        .buy(fund, "2020-01-01", Values.Share.factorize(10), Values.Amount.factorize(100)) //
                        .buy(fund, "2020-02-01", Values.Share.factorize(10), Values.Amount.factorize(200)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);

        PortfolioTransaction firstBuy = originalPortfolio.getTransactions().get(0);

        PortfolioTransferEntry transfer = new PortfolioTransferEntry(originalPortfolio, targetPortfolio);
        transfer.setDate(LocalDateTime.parse("2020-06-01T10:00"));
        transfer.setSecurity(fund);
        transfer.setShares(Values.Share.factorize(10));
        transfer.setAmount(Values.Amount.factorize(150));
        transfer.setCurrencyCode(CurrencyUnit.EUR);
        transfer.insert();

        // Later same-day sale on the original portfolio must not steal Lot 1
        PortfolioTransaction laterSale = new PortfolioTransaction();
        laterSale.setType(PortfolioTransaction.Type.SELL);
        laterSale.setSecurity(fund);
        laterSale.setDateTime(LocalDateTime.parse("2020-06-01T12:00"));
        laterSale.setShares(Values.Share.factorize(10));
        laterSale.setMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(150)));
        originalPortfolio.addTransaction(laterSale);

        List<FundTransferEntry.CarriedLot> lots = FundTransferLotBuilder.build(client, targetPortfolio, fund,
                        LocalDateTime.parse("2020-07-01T00:00"), Values.Share.factorize(10), Values.Share.factorize(10),
                        CurrencyUnit.EUR);

        assertThat(lots.size(), is(1));
        assertThat(lots.get(0).getAcquisitionDate(), is(LocalDate.parse("2020-01-01")));
        assertThat(lots.get(0).getAcquisitionValue(), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(100))));
        assertThat(lots.get(0).getSourceTransactionUUID(), is(firstBuy.getUUID()));
    }

    @Test
    public void testIncomingCarriedLotsInsertedInAcquisitionDateOrder()
    {
        Client client = new Client();
        Security oldFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(oldFund, "2019-01-01", Values.Share.factorize(5), Values.Amount.factorize(500)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder() //
                        .buy(targetFund, "2021-01-01", Values.Share.factorize(10), Values.Amount.factorize(2000)) //
                        .addTo(client);

        PortfolioTransaction buy2019 = sourcePortfolio.getTransactions().get(0);
        PortfolioTransaction buy2021 = targetPortfolio.getTransactions().get(0);

        FundTransferEntry inboundTransfer = new FundTransferEntry(sourcePortfolio, targetPortfolio);
        inboundTransfer.setDate(LocalDateTime.parse("2022-01-01T00:00"));
        inboundTransfer.setSourceSecurity(oldFund);
        inboundTransfer.setTargetSecurity(targetFund);
        inboundTransfer.setSourceShares(Values.Share.factorize(5));
        inboundTransfer.setTargetShares(Values.Share.factorize(5));
        inboundTransfer.setSourceMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(750)));
        inboundTransfer.setTargetMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(750)));
        inboundTransfer.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2019-01-01"),
                        Values.Share.factorize(5), Values.Share.factorize(5),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(500)), buy2019.getUUID()));
        inboundTransfer.insert();

        // Before 2022-01-01, only the 2021 direct purchase is available
        List<FundTransferLotBuilder.AvailableLot> beforeTransfer = FundTransferLotBuilder.getAvailableLots(client,
                        targetPortfolio, targetFund, LocalDateTime.parse("2021-06-01T00:00"));
        assertThat(beforeTransfer.size(), is(1));
        assertThat(beforeTransfer.get(0).sourceTransactionUUID(), is(buy2021.getUUID()));

        // After 2022-01-01, the carried 2019 lot is consumed before the 2021 lot
        List<FundTransferEntry.CarriedLot> lots = FundTransferLotBuilder.build(client, targetPortfolio, targetFund,
                        LocalDateTime.parse("2022-06-01T00:00"), Values.Share.factorize(6), Values.Share.factorize(6),
                        CurrencyUnit.EUR);

        assertThat(lots.size(), is(2));
        assertThat(lots.get(0).getAcquisitionDate(), is(LocalDate.parse("2019-01-01")));
        assertThat(lots.get(0).getSourceShares(), is(Values.Share.factorize(5)));
        assertThat(lots.get(0).getAcquisitionValue(), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(500))));
        assertThat(lots.get(0).getSourceTransactionUUID(), is(buy2019.getUUID()));

        assertThat(lots.get(1).getAcquisitionDate(), is(LocalDate.parse("2021-01-01")));
        assertThat(lots.get(1).getSourceShares(), is(Values.Share.factorize(1)));
        assertThat(lots.get(1).getAcquisitionValue(), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(200))));
        assertThat(lots.get(1).getSourceTransactionUUID(), is(buy2021.getUUID()));
    }

    @Test
    public void testProportionalMonetaryValueUsesExactHalfUpRounding()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", 100L, 50L) //
                        .addTo(client);

        List<FundTransferEntry.CarriedLot> lots = FundTransferLotBuilder.build(client, sourcePortfolio, sourceFund,
                        LocalDateTime.parse("2020-06-01T00:00"), 29L, 29L, CurrencyUnit.EUR);

        assertThat(lots.size(), is(1));
        assertThat(lots.get(0).getAcquisitionValue(), is(Money.of(CurrencyUnit.EUR, 15L)));
    }

    @Test
    public void testSourceReplayFallsBackToAcquisitionDateAndFifoWhenUuidUnmatched()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(10), Values.Amount.factorize(1000)) //
                        .buy(sourceFund, "2020-02-01", Values.Share.factorize(10), Values.Amount.factorize(2000)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);

        PortfolioTransaction janBuy = sourcePortfolio.getTransactions().get(0);
        PortfolioTransaction febBuy = sourcePortfolio.getTransactions().get(1);

        // Lot 1 has null UUID (should match Feb lot by acquisitionDate),
        // Lot 2 has unmatched UUID and date (should fall back to oldest-first Jan lot)
        FundTransferEntry transfer = new FundTransferEntry(sourcePortfolio, targetPortfolio);
        transfer.setDate(LocalDateTime.parse("2020-03-01T00:00"));
        transfer.setSourceSecurity(sourceFund);
        transfer.setTargetSecurity(targetFund);
        transfer.setSourceShares(Values.Share.factorize(7));
        transfer.setTargetShares(Values.Share.factorize(7));
        transfer.setSourceMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1100)));
        transfer.setTargetMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1100)));
        transfer.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-02-01"),
                        Values.Share.factorize(4), Values.Share.factorize(4),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(800)), null));
        transfer.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2018-01-01"),
                        Values.Share.factorize(3), Values.Share.factorize(3),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(300)), "unmatched-uuid"));
        transfer.insert();

        List<FundTransferLotBuilder.AvailableLot> available = FundTransferLotBuilder.getAvailableLots(client,
                        sourcePortfolio, sourceFund, LocalDateTime.parse("2020-04-01T00:00"));
        assertThat(available.size(), is(2));
        assertThat(available.get(0).sourceTransactionUUID(), is(janBuy.getUUID()));
        assertThat(available.get(0).shares(), is(Values.Share.factorize(7)));
        assertThat(available.get(0).acquisitionValue(), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(700))));
        assertThat(available.get(1).sourceTransactionUUID(), is(febBuy.getUUID()));
        assertThat(available.get(1).shares(), is(Values.Share.factorize(6)));
        assertThat(available.get(1).acquisitionValue(), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1200))));

        // Ignoring the transfer restores both full original lots
        List<FundTransferLotBuilder.AvailableLot> ignoringTransfer = FundTransferLotBuilder.getAvailableLots(client,
                        sourcePortfolio, sourceFund, LocalDateTime.parse("2020-04-01T00:00"), transfer);
        assertThat(ignoringTransfer.size(), is(2));
        assertThat(ignoringTransfer.get(0).shares(), is(Values.Share.factorize(10)));
        assertThat(ignoringTransfer.get(1).shares(), is(Values.Share.factorize(10)));
    }

    @Test
    public void testDateOnlyPortfolioTransferReconstructedBeforeSameDayDateOnlySale()
    {
        Client client = new Client();
        Security fund = new SecurityBuilder().addTo(client);

        Portfolio originalPortfolio = new PortfolioBuilder() //
                        .buy(fund, "2020-01-01", Values.Share.factorize(10), Values.Amount.factorize(100)) //
                        .buy(fund, "2020-02-01", Values.Share.factorize(10), Values.Amount.factorize(200)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);

        PortfolioTransaction firstBuy = originalPortfolio.getTransactions().get(0);

        PortfolioTransferEntry transfer = new PortfolioTransferEntry(originalPortfolio, targetPortfolio);
        transfer.setDate(LocalDateTime.parse("2020-06-01T00:00"));
        transfer.setSecurity(fund);
        transfer.setShares(Values.Share.factorize(10));
        transfer.setAmount(Values.Amount.factorize(150));
        transfer.setCurrencyCode(CurrencyUnit.EUR);
        transfer.insert();

        PortfolioTransaction sameDaySale = new PortfolioTransaction();
        sameDaySale.setType(PortfolioTransaction.Type.SELL);
        sameDaySale.setSecurity(fund);
        sameDaySale.setDateTime(LocalDateTime.parse("2020-06-01T00:00"));
        sameDaySale.setShares(Values.Share.factorize(10));
        sameDaySale.setMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(150)));
        originalPortfolio.addTransaction(sameDaySale);

        List<FundTransferEntry.CarriedLot> lots = FundTransferLotBuilder.build(client, targetPortfolio, fund,
                        LocalDateTime.parse("2020-07-01T00:00"), Values.Share.factorize(10), Values.Share.factorize(10),
                        CurrencyUnit.EUR);

        assertThat(lots.size(), is(1));
        assertThat(lots.get(0).getAcquisitionDate(), is(LocalDate.parse("2020-01-01")));
        assertThat(lots.get(0).getAcquisitionValue(), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(100))));
        assertThat(lots.get(0).getSourceTransactionUUID(), is(firstBuy.getUUID()));
    }

    @Test
    public void testTimedPreviewIgnoresSameDayDateOnlySale()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(10), Values.Amount.factorize(1000)) //
                        .buy(sourceFund, "2020-06-01T15:00", Values.Share.factorize(10), Values.Amount.factorize(1200)) //
                        .sell(sourceFund, "2020-06-01", Values.Share.factorize(15), Values.Amount.factorize(1800)) //
                        .addTo(client);

        PortfolioTransaction janBuy = sourcePortfolio.getTransactions().get(0);

        List<FundTransferEntry.CarriedLot> lots = FundTransferLotBuilder.build(client, sourcePortfolio, sourceFund,
                        LocalDateTime.parse("2020-06-01T10:00"), Values.Share.factorize(5), Values.Share.factorize(5),
                        CurrencyUnit.EUR);

        assertThat(lots.size(), is(1));
        assertThat(lots.get(0).getAcquisitionDate(), is(LocalDate.parse("2020-01-01")));
        assertThat(lots.get(0).getAcquisitionValue(), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(500))));
        assertThat(lots.get(0).getSourceTransactionUUID(), is(janBuy.getUUID()));
    }
}
