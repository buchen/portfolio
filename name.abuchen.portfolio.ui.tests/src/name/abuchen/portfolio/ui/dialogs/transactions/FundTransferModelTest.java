package name.abuchen.portfolio.ui.dialogs.transactions;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.eclipse.core.runtime.IStatus;
import org.junit.Test;

import name.abuchen.portfolio.junit.PortfolioBuilder;
import name.abuchen.portfolio.junit.SecurityBuilder;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.FundTransferEntry;
import name.abuchen.portfolio.model.FundTransferLotBuilder;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.money.CurrencyUnit;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.ui.Messages;

@SuppressWarnings("nls")
public class FundTransferModelTest
{
    @Test
    public void testApplyCreatesFundTransferEntryWithPreviewLots()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(10),
                                        Values.Amount.factorize(1000)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);

        FundTransferModel model = new FundTransferModel(client);
        model.setSourcePortfolio(sourcePortfolio);
        model.setTargetPortfolio(targetPortfolio);
        model.setSourceSecurity(sourceFund);
        model.setTargetSecurity(targetFund);
        model.setDate(LocalDate.parse("2020-06-01"));
        model.setTime(LocalTime.parse("10:15"));
        model.setSourceShares(Values.Share.factorize(7));
        model.setTargetShares(Values.Share.factorize(11));
        model.setSourceAmount(Values.Amount.factorize(1050));
        model.setTargetAmount(Values.Amount.factorize(1050));
        model.setNote("tax neutral transfer");

        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.OK));
        assertThat(model.getCarriedLots().size(), is(1));

        model.applyChanges();

        assertThat(sourcePortfolio.getTransactions().size(), is(2));
        assertThat(targetPortfolio.getTransactions().size(), is(1));

        PortfolioTransaction sourceTransaction = sourcePortfolio.getTransactions().get(1);
        FundTransferEntry entry = (FundTransferEntry) sourceTransaction.getCrossEntry();

        assertThat(entry.getSourceTransaction().getDateTime().toLocalDate(), is(LocalDate.parse("2020-06-01")));
        assertThat(entry.getSourceTransaction().getDateTime().toLocalTime(), is(LocalTime.parse("10:15")));
        assertThat(entry.getSourceTransaction().getSecurity(), is(sourceFund));
        assertThat(entry.getTargetTransaction().getSecurity(), is(targetFund));
        assertThat(entry.getSourceTransaction().getShares(), is(Values.Share.factorize(7)));
        assertThat(entry.getTargetTransaction().getShares(), is(Values.Share.factorize(11)));
        assertThat(entry.getSourceTransaction().getMonetaryAmount(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1050))));
        assertThat(entry.getTargetTransaction().getMonetaryAmount(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1050))));
        assertThat(entry.getCarriedLots().size(), is(1));
        assertThat(entry.getCarriedLots().get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(700))));
        assertThat(entry.getNote(), is("tax neutral transfer"));
    }

    @Test
    public void testDefaultsTargetPortfolioAndAmountFromSourceFields()
    {
        Client client = new Client();
        Portfolio sourcePortfolio = new PortfolioBuilder().addTo(client);
        Portfolio explicitTargetPortfolio = new PortfolioBuilder().addTo(client);

        FundTransferModel model = new FundTransferModel(client);

        model.setSourcePortfolio(sourcePortfolio);
        assertThat(model.getTargetPortfolio(), is(sourcePortfolio));

        model.setSourceAmount(Values.Amount.factorize(1234));
        assertThat(model.getTargetAmount(), is(Values.Amount.factorize(1234)));

        model.setTargetAmount(Values.Amount.factorize(999));
        model.setSourceAmount(Values.Amount.factorize(2000));
        assertThat(model.getTargetAmount(), is(Values.Amount.factorize(999)));

        model.setTargetPortfolio(explicitTargetPortfolio);
        model.setSourcePortfolio(sourcePortfolio);
        assertThat(model.getTargetPortfolio(), is(explicitTargetPortfolio));
    }

    @Test
    public void testApplyPersistsManualCarriedLotOverrides()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(5),
                                        Values.Amount.factorize(500)) //
                        .buy(sourceFund, "2020-02-01", Values.Share.factorize(10),
                                        Values.Amount.factorize(1000)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);

        FundTransferModel model = new FundTransferModel(client);
        model.setSourcePortfolio(sourcePortfolio);
        model.setTargetPortfolio(targetPortfolio);
        model.setSourceSecurity(sourceFund);
        model.setTargetSecurity(targetFund);
        model.setDate(LocalDate.parse("2020-06-01"));
        model.setSourceShares(Values.Share.factorize(10));
        model.setTargetShares(Values.Share.factorize(20));
        model.setSourceAmount(Values.Amount.factorize(2000));
        model.setTargetAmount(Values.Amount.factorize(2000));

        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.OK));
        assertThat(model.getCarriedLots().size(), is(2));

        FundTransferEntry.CarriedLot firstLot = model.getCarriedLots().get(0);
        FundTransferEntry.CarriedLot secondLot = model.getCarriedLots().get(1);

        model.setCarriedLotSourceShares(firstLot, Values.Share.factorize(4));
        model.setCarriedLotSourceShares(secondLot, Values.Share.factorize(6));
        model.setCarriedLotTargetShares(firstLot, Values.Share.factorize(5));
        model.setCarriedLotTargetShares(secondLot, Values.Share.factorize(15));
        model.setCarriedLotAcquisitionAmount(firstLot, Values.Amount.factorize(320));
        model.setCarriedLotAcquisitionAmount(secondLot, Values.Amount.factorize(680));

        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.OK));

        model.applyChanges();

        FundTransferEntry entry = (FundTransferEntry) targetPortfolio.getTransactions().get(0).getCrossEntry();

        assertThat(entry.getCarriedLots().get(0).getSourceShares(), is(Values.Share.factorize(4)));
        assertThat(entry.getCarriedLots().get(1).getSourceShares(), is(Values.Share.factorize(6)));
        assertThat(entry.getCarriedLots().get(0).getTargetShares(), is(Values.Share.factorize(5)));
        assertThat(entry.getCarriedLots().get(1).getTargetShares(), is(Values.Share.factorize(15)));
        assertThat(entry.getCarriedLots().get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(320))));
        assertThat(entry.getCarriedLots().get(1).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(680))));
    }

    @Test
    public void testManualCarriedLotShareTotalsMustMatchTransferTotals()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(5),
                                        Values.Amount.factorize(500)) //
                        .buy(sourceFund, "2020-02-01", Values.Share.factorize(10),
                                        Values.Amount.factorize(1000)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);

        FundTransferModel model = new FundTransferModel(client);
        model.setSourcePortfolio(sourcePortfolio);
        model.setTargetPortfolio(targetPortfolio);
        model.setSourceSecurity(sourceFund);
        model.setTargetSecurity(targetFund);
        model.setDate(LocalDate.parse("2020-06-01"));
        model.setSourceShares(Values.Share.factorize(10));
        model.setTargetShares(Values.Share.factorize(20));
        model.setSourceAmount(Values.Amount.factorize(2000));
        model.setTargetAmount(Values.Amount.factorize(2000));

        FundTransferEntry.CarriedLot firstLot = model.getCarriedLots().get(0);
        FundTransferEntry.CarriedLot secondLot = model.getCarriedLots().get(1);

        model.setCarriedLotTargetShares(firstLot, Values.Share.factorize(5));
        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.ERROR));

        model.setCarriedLotTargetShares(secondLot, Values.Share.factorize(15));
        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.OK));

        model.setCarriedLotSourceShares(firstLot, Values.Share.factorize(4));
        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.ERROR));

        model.setCarriedLotSourceShares(secondLot, Values.Share.factorize(6));
        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.OK));
    }

    @Test
    public void testValidationRejectsSameSecurityAndInsufficientHoldings()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(2),
                                        Values.Amount.factorize(200)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);

        FundTransferModel model = new FundTransferModel(client);
        model.setSourcePortfolio(sourcePortfolio);
        model.setTargetPortfolio(targetPortfolio);
        model.setSourceSecurity(sourceFund);
        model.setTargetSecurity(sourceFund);
        model.setDate(LocalDate.parse("2020-06-01"));
        model.setSourceShares(Values.Share.factorize(1));
        model.setTargetShares(Values.Share.factorize(1));
        model.setSourceAmount(Values.Amount.factorize(100));
        model.setTargetAmount(Values.Amount.factorize(100));

        assertThat(model.getCalculationStatus().getMessage(), is(Messages.MsgFundTransferSecuritiesMustDiffer));

        model.setTargetSecurity(targetFund);
        model.setSourceShares(Values.Share.factorize(3));

        assertThat(model.getCalculationStatus().getMessage(), is(Messages.MsgFundTransferNotEnoughShares));
    }

    @Test
    public void testEditingExistingTransferDoesNotConsumeItself()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(10),
                                        Values.Amount.factorize(1000)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);

        PortfolioTransaction sourceBuy = sourcePortfolio.getTransactions().get(0);

        FundTransferEntry entry = new FundTransferEntry(sourcePortfolio, targetPortfolio);
        entry.setDate(LocalDate.parse("2020-06-01").atStartOfDay());
        entry.setSourceSecurity(sourceFund);
        entry.setTargetSecurity(targetFund);
        entry.setSourceShares(Values.Share.factorize(7));
        entry.setTargetShares(Values.Share.factorize(11));
        entry.setSourceMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1050)));
        entry.setTargetMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1050)));
        entry.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-01-01"),
                        Values.Share.factorize(7), Values.Share.factorize(11),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(700)), sourceBuy.getUUID()));
        entry.insert();

        FundTransferModel model = new FundTransferModel(client);
        model.setSource(entry);
        model.setDate(LocalDate.parse("2020-07-01"));

        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.OK));
        assertThat(model.getCarriedLots().size(), is(1));
    }

    @Test
    public void testEditingCarriedLotsDoesNotMutateSourceBeforeApply()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(10), Values.Amount.factorize(1000)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);
        PortfolioTransaction sourceBuy = sourcePortfolio.getTransactions().get(0);

        FundTransferEntry entry = new FundTransferEntry(sourcePortfolio, targetPortfolio);
        entry.setDate(LocalDate.parse("2020-06-01").atStartOfDay());
        entry.setSourceSecurity(sourceFund);
        entry.setTargetSecurity(targetFund);
        entry.setSourceShares(Values.Share.factorize(5));
        entry.setTargetShares(Values.Share.factorize(8));
        entry.setSourceMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(750)));
        entry.setTargetMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(750)));
        entry.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-01-01"),
                        Values.Share.factorize(5), Values.Share.factorize(8),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(500)), sourceBuy.getUUID()));
        entry.insert();

        FundTransferModel model = new FundTransferModel(client);
        model.setSource(entry);
        model.setCarriedLotAcquisitionAmount(model.getCarriedLots().get(0), Values.Amount.factorize(600));
        model.setDate(model.getDate());

        assertThat(entry.getCarriedLots().get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(500))));
        assertThat(model.getCarriedLots().get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(600))));
    }

    @Test
    public void testChangingSourceSecurityRebuildsCarriedLots()
    {
        Client client = new Client();
        Security firstSourceFund = new SecurityBuilder().addTo(client);
        Security secondSourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(firstSourceFund, "2020-01-01", Values.Share.factorize(10),
                                        Values.Amount.factorize(1000)) //
                        .buy(secondSourceFund, "2020-02-01", Values.Share.factorize(10),
                                        Values.Amount.factorize(2000)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);
        PortfolioTransaction firstBuy = sourcePortfolio.getTransactions().get(0);
        PortfolioTransaction secondBuy = sourcePortfolio.getTransactions().get(1);

        FundTransferEntry entry = new FundTransferEntry(sourcePortfolio, targetPortfolio);
        entry.setDate(LocalDate.parse("2020-06-01").atStartOfDay());
        entry.setSourceSecurity(firstSourceFund);
        entry.setTargetSecurity(targetFund);
        entry.setSourceShares(Values.Share.factorize(5));
        entry.setTargetShares(Values.Share.factorize(5));
        entry.setSourceMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(750)));
        entry.setTargetMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(750)));
        entry.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-01-01"),
                        Values.Share.factorize(5), Values.Share.factorize(5),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(500)), firstBuy.getUUID()));
        entry.insert();

        FundTransferModel model = new FundTransferModel(client);
        model.setSource(entry);
        model.setSourceSecurity(secondSourceFund);

        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.OK));
        assertThat(model.getCarriedLots().size(), is(1));
        assertThat(model.getCarriedLots().get(0).getSourceTransactionUUID(), is(secondBuy.getUUID()));
        assertThat(model.getCarriedLots().get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1000))));
    }

    @Test
    public void testValidationRejectsNegativeAmounts()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);
        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(10), Values.Amount.factorize(1000)) //
                        .addTo(client);

        FundTransferModel model = new FundTransferModel(client);
        model.setSourcePortfolio(sourcePortfolio);
        model.setTargetSecurity(targetFund);
        model.setSourceSecurity(sourceFund);
        model.setSourceShares(Values.Share.factorize(5));
        model.setTargetShares(Values.Share.factorize(8));
        model.setSourceAmount(-Values.Amount.factorize(750));
        model.setTargetAmount(-Values.Amount.factorize(750));

        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.ERROR));
    }

    @Test
    public void testManualCarriedLotSourceSharesCannotExceedOpenLotAvailability()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(5), Values.Amount.factorize(500)) //
                        .buy(sourceFund, "2020-02-01", Values.Share.factorize(10), Values.Amount.factorize(1200)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);

        FundTransferModel model = new FundTransferModel(client);
        model.setSourcePortfolio(sourcePortfolio);
        model.setTargetPortfolio(targetPortfolio);
        model.setSourceSecurity(sourceFund);
        model.setTargetSecurity(targetFund);
        model.setDate(LocalDate.parse("2020-06-01"));
        model.setSourceShares(Values.Share.factorize(10));
        model.setTargetShares(Values.Share.factorize(10));
        model.setSourceAmount(Values.Amount.factorize(1500));
        model.setTargetAmount(Values.Amount.factorize(1500));

        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.OK));

        FundTransferEntry.CarriedLot firstLot = model.getCarriedLots().get(0);
        FundTransferEntry.CarriedLot secondLot = model.getCarriedLots().get(1);

        // Requesting 8 shares from the 5-share lot and 2 from the 10-share lot
        // matches the transfer total (10) but exceeds the first lot's open quantity.
        model.setCarriedLotSourceShares(firstLot, Values.Share.factorize(8));
        model.setCarriedLotSourceShares(secondLot, Values.Share.factorize(2));

        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.ERROR));
        assertThat(model.getCalculationStatus().getMessage(),
                        is(Messages.MsgFundTransferCarriedLotExceedsAvailableShares));

        // A valid override within each open lot's available quantity is accepted.
        model.setCarriedLotSourceShares(firstLot, Values.Share.factorize(4));
        model.setCarriedLotSourceShares(secondLot, Values.Share.factorize(6));

        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.OK));
    }

    @Test
    public void testCarriedLotShareAccumulationRejectsLongOverflow()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(10), Values.Amount.factorize(1000)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);
        PortfolioTransaction buy = sourcePortfolio.getTransactions().get(0);

        long transferShares = Values.Share.factorize(5);
        // Three positive values whose 64-bit unsigned/two's-complement sum wraps to transferShares:
        // Long.MAX_VALUE + Long.MAX_VALUE + (transferShares + 2) == transferShares (mod 2^64).
        FundTransferEntry sourceOverflowEntry = new FundTransferEntry(sourcePortfolio, targetPortfolio);
        sourceOverflowEntry.setDate(LocalDate.parse("2020-06-01").atStartOfDay());
        sourceOverflowEntry.setSourceSecurity(sourceFund);
        sourceOverflowEntry.setTargetSecurity(targetFund);
        sourceOverflowEntry.setSourceShares(transferShares);
        sourceOverflowEntry.setTargetShares(transferShares);
        sourceOverflowEntry.setSourceMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(500)));
        sourceOverflowEntry.setTargetMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(500)));
        sourceOverflowEntry.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-01-01"),
                        Long.MAX_VALUE, Values.Share.factorize(1),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(100)), buy.getUUID()));
        sourceOverflowEntry.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-01-01"),
                        Long.MAX_VALUE, Values.Share.factorize(1),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(100)), buy.getUUID()));
        sourceOverflowEntry.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-01-01"),
                        transferShares + 2L, Values.Share.factorize(3),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(300)), buy.getUUID()));

        FundTransferModel sourceOverflowModel = new FundTransferModel(client);
        sourceOverflowModel.setSource(sourceOverflowEntry);

        assertThat(sourceOverflowModel.getCalculationStatus().getSeverity(), is(IStatus.ERROR));
        assertThat(sourceOverflowModel.getCalculationStatus().getMessage(),
                        is(Messages.MsgFundTransferCarriedLotSourceSharesMismatch));

        FundTransferEntry targetOverflowEntry = new FundTransferEntry(sourcePortfolio, targetPortfolio);
        targetOverflowEntry.setDate(LocalDate.parse("2020-06-01").atStartOfDay());
        targetOverflowEntry.setSourceSecurity(sourceFund);
        targetOverflowEntry.setTargetSecurity(targetFund);
        targetOverflowEntry.setSourceShares(transferShares);
        targetOverflowEntry.setTargetShares(transferShares);
        targetOverflowEntry.setSourceMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(500)));
        targetOverflowEntry.setTargetMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(500)));
        targetOverflowEntry.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-01-01"),
                        Values.Share.factorize(1), Long.MAX_VALUE,
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(100)), buy.getUUID()));
        targetOverflowEntry.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-01-01"),
                        Values.Share.factorize(1), Long.MAX_VALUE,
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(100)), buy.getUUID()));
        targetOverflowEntry.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-01-01"),
                        Values.Share.factorize(3), transferShares + 2L,
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(300)), buy.getUUID()));

        FundTransferModel targetOverflowModel = new FundTransferModel(client);
        targetOverflowModel.setSource(targetOverflowEntry);

        assertThat(targetOverflowModel.getCalculationStatus().getSeverity(), is(IStatus.ERROR));
        assertThat(targetOverflowModel.getCalculationStatus().getMessage(),
                        is(Messages.MsgFundTransferCarriedLotTargetSharesMismatch));
    }

    @Test
    public void testChangingTimePreservesManualCarriedLots()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(10), Values.Amount.factorize(1000)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);
        PortfolioTransaction buy = sourcePortfolio.getTransactions().get(0);

        FundTransferEntry entry = new FundTransferEntry(sourcePortfolio, targetPortfolio);
        entry.setDate(LocalDate.parse("2020-06-01").atTime(10, 0));
        entry.setSourceSecurity(sourceFund);
        entry.setTargetSecurity(targetFund);
        entry.setSourceShares(Values.Share.factorize(5));
        entry.setTargetShares(Values.Share.factorize(8));
        entry.setSourceMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(750)));
        entry.setTargetMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(750)));
        entry.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-01-01"),
                        Values.Share.factorize(5), Values.Share.factorize(8),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(525)), buy.getUUID()));
        entry.insert();

        FundTransferModel model = new FundTransferModel(client);
        model.setSource(entry);
        model.setTime(LocalTime.of(11, 0));

        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.OK));
        assertThat(model.isCarriedLotsManuallyEdited(), is(true));
        assertThat(model.getCarriedLots().size(), is(1));
        assertThat(model.getCarriedLots().get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(525))));
    }

    @Test
    public void testPresetFromSourceRebuildsCarriedLotsInsteadOfReusingOriginalLots()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(5), Values.Amount.factorize(100)) //
                        .buy(sourceFund, "2020-02-01", Values.Share.factorize(5), Values.Amount.factorize(200)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);
        PortfolioTransaction firstBuy = sourcePortfolio.getTransactions().get(0);
        PortfolioTransaction secondBuy = sourcePortfolio.getTransactions().get(1);

        FundTransferEntry entry = new FundTransferEntry(sourcePortfolio, targetPortfolio);
        entry.setDate(LocalDate.parse("2020-03-01").atStartOfDay());
        entry.setSourceSecurity(sourceFund);
        entry.setTargetSecurity(targetFund);
        entry.setSourceShares(Values.Share.factorize(5));
        entry.setTargetShares(Values.Share.factorize(5));
        entry.setSourceMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(250)));
        entry.setTargetMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(250)));
        entry.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-01-01"),
                        Values.Share.factorize(5), Values.Share.factorize(5),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(100)), firstBuy.getUUID()));
        entry.insert();

        // Duplicating must rebuild carried lots from the remaining holdings (February lot),
        // not reuse the original January lot as manually edited.
        FundTransferModel duplicateModel = new FundTransferModel(client);
        duplicateModel.presetFromSource(entry);

        assertThat(duplicateModel.getCalculationStatus().getSeverity(), is(IStatus.OK));
        assertThat(duplicateModel.isCarriedLotsManuallyEdited(), is(false));
        assertThat(duplicateModel.getCarriedLots().size(), is(1));
        assertThat(duplicateModel.getCarriedLots().get(0).getSourceTransactionUUID(), is(secondBuy.getUUID()));
        assertThat(duplicateModel.getCarriedLots().get(0).getAcquisitionDate(), is(LocalDate.parse("2020-02-01")));
        assertThat(duplicateModel.getCarriedLots().get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(200))));

        // Editing the original entry via setSource must still keep its existing carried lots.
        FundTransferModel editModel = new FundTransferModel(client);
        editModel.setSource(entry);

        assertThat(editModel.getCalculationStatus().getSeverity(), is(IStatus.OK));
        assertThat(editModel.isCarriedLotsManuallyEdited(), is(true));
        assertThat(editModel.getCarriedLots().size(), is(1));
        assertThat(editModel.getCarriedLots().get(0).getSourceTransactionUUID(), is(firstBuy.getUUID()));
        assertThat(editModel.getCarriedLots().get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(100))));
    }

    @Test
    public void testChangingDatePreservesValidManualLotsAndRejectsInvalidManualLots()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(5), Values.Amount.factorize(500)) //
                        .buy(sourceFund, "2020-02-01", Values.Share.factorize(10), Values.Amount.factorize(1200)) //
                        .sell(sourceFund, "2020-05-01", Values.Share.factorize(3), Values.Amount.factorize(360)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);

        FundTransferModel model = new FundTransferModel(client);
        model.setSourcePortfolio(sourcePortfolio);
        model.setTargetPortfolio(targetPortfolio);
        model.setSourceSecurity(sourceFund);
        model.setTargetSecurity(targetFund);
        model.setDate(LocalDate.parse("2020-04-01"));
        model.setSourceShares(Values.Share.factorize(10));
        model.setTargetShares(Values.Share.factorize(10));
        model.setSourceAmount(Values.Amount.factorize(1500));
        model.setTargetAmount(Values.Amount.factorize(1500));

        FundTransferEntry.CarriedLot firstLot = model.getCarriedLots().get(0);
        FundTransferEntry.CarriedLot secondLot = model.getCarriedLots().get(1);

        model.setCarriedLotSourceShares(firstLot, Values.Share.factorize(4));
        model.setCarriedLotSourceShares(secondLot, Values.Share.factorize(6));
        model.setCarriedLotAcquisitionAmount(firstLot, Values.Amount.factorize(410));
        model.setCarriedLotAcquisitionAmount(secondLot, Values.Amount.factorize(710));
        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.OK));

        // Moving to another date where both open lots still cover 4/6 keeps the manual allocation.
        model.setDate(LocalDate.parse("2020-04-15"));
        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.OK));
        assertThat(model.isCarriedLotsManuallyEdited(), is(true));
        assertThat(model.getCarriedLots().get(0).getSourceShares(), is(Values.Share.factorize(4)));
        assertThat(model.getCarriedLots().get(1).getSourceShares(), is(Values.Share.factorize(6)));
        assertThat(model.getCarriedLots().get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(410))));
        assertThat(model.getCarriedLots().get(1).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(710))));

        // Moving before the February lot surfaces a validation error instead of silently overwriting.
        model.setDate(LocalDate.parse("2020-01-15"));
        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.ERROR));
        assertThat(model.getCalculationStatus().getMessage(),
                        is(Messages.MsgFundTransferCarriedLotExceedsAvailableShares));
        assertThat(model.isCarriedLotsManuallyEdited(), is(true));
        assertThat(model.getCarriedLots().get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(410))));

        // Moving after the May sale (which reduces the January lot to 2 shares) also fails validation.
        model.setDate(LocalDate.parse("2020-06-01"));
        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.ERROR));
        assertThat(model.getCalculationStatus().getMessage(),
                        is(Messages.MsgFundTransferCarriedLotExceedsAvailableShares));
        assertThat(model.isCarriedLotsManuallyEdited(), is(true));

        // Explicitly resetting recalculates FIFO lots for the new date (2 from Jan + 8 from Feb).
        model.resetCarriedLots();
        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.OK));
        assertThat(model.isCarriedLotsManuallyEdited(), is(false));
        assertThat(model.getCarriedLots().size(), is(2));
        assertThat(model.getCarriedLots().get(0).getSourceShares(), is(Values.Share.factorize(2)));
        assertThat(model.getCarriedLots().get(1).getSourceShares(), is(Values.Share.factorize(8)));
    }

    @Test
    public void testValidateCarriedLotsAllowsInheritedCrossCurrencyOpenLot()
    {
        Client client = new Client();
        Security eurOriginFund = new SecurityBuilder(CurrencyUnit.EUR).addTo(client);
        Security usdSourceFund = new SecurityBuilder(CurrencyUnit.USD).addTo(client);
        Security usdTargetFund = new SecurityBuilder(CurrencyUnit.USD).addTo(client);
        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(eurOriginFund, "2020-01-01", Values.Share.factorize(10), Values.Amount.factorize(1000)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);
        PortfolioTransaction originBuy = sourcePortfolio.getTransactions().get(0);

        // First transfer carries EUR acquisition basis into the USD fund.
        FundTransferEntry firstTransfer = new FundTransferEntry(sourcePortfolio, sourcePortfolio);
        firstTransfer.setDate(LocalDate.parse("2020-03-01").atStartOfDay());
        firstTransfer.setSourceSecurity(eurOriginFund);
        firstTransfer.setTargetSecurity(usdSourceFund);
        firstTransfer.setSourceShares(Values.Share.factorize(10));
        firstTransfer.setTargetShares(Values.Share.factorize(10));
        firstTransfer.setSourceMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1100)));
        firstTransfer.setTargetMonetaryAmount(Money.of(CurrencyUnit.USD, Values.Amount.factorize(1200)));
        firstTransfer.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-01-01"),
                        Values.Share.factorize(10), Values.Share.factorize(10),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1000)), originBuy.getUUID()));
        firstTransfer.insert();

        // Second transfer out of the USD fund inherits the EUR basis lot and allows manual edits in EUR.
        FundTransferModel model = new FundTransferModel(client);
        model.setSourcePortfolio(sourcePortfolio);
        model.setTargetPortfolio(targetPortfolio);
        model.setSourceSecurity(usdSourceFund);
        model.setTargetSecurity(usdTargetFund);
        model.setDate(LocalDate.parse("2020-06-01"));
        model.setSourceShares(Values.Share.factorize(5));
        model.setTargetShares(Values.Share.factorize(5));
        model.setSourceAmount(Values.Amount.factorize(650));
        model.setTargetAmount(Values.Amount.factorize(650));

        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.OK));
        assertThat(model.getCarriedLots().size(), is(1));
        assertThat(model.getCarriedLots().get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(500))));

        model.setCarriedLotAcquisitionAmount(model.getCarriedLots().get(0), Values.Amount.factorize(510));
        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.OK));
        assertThat(model.getCarriedLots().get(0).getAcquisitionValue(),
                        is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(510))));

        // A lot claiming USD instead of the open lot's inherited EUR basis is rejected.
        FundTransferEntry mismatchedCurrencyEntry = new FundTransferEntry(sourcePortfolio, targetPortfolio);
        mismatchedCurrencyEntry.setDate(LocalDate.parse("2020-06-01").atStartOfDay());
        mismatchedCurrencyEntry.setSourceSecurity(usdSourceFund);
        mismatchedCurrencyEntry.setTargetSecurity(usdTargetFund);
        mismatchedCurrencyEntry.setSourceShares(Values.Share.factorize(5));
        mismatchedCurrencyEntry.setTargetShares(Values.Share.factorize(5));
        mismatchedCurrencyEntry.setSourceMonetaryAmount(Money.of(CurrencyUnit.USD, Values.Amount.factorize(650)));
        mismatchedCurrencyEntry.setTargetMonetaryAmount(Money.of(CurrencyUnit.USD, Values.Amount.factorize(650)));
        mismatchedCurrencyEntry.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-01-01"),
                        Values.Share.factorize(5), Values.Share.factorize(5),
                        Money.of(CurrencyUnit.USD, Values.Amount.factorize(500)), originBuy.getUUID()));

        FundTransferModel mismatchedModel = new FundTransferModel(client);
        mismatchedModel.setSource(mismatchedCurrencyEntry);

        assertThat(mismatchedModel.getCalculationStatus().getSeverity(), is(IStatus.ERROR));
        assertThat(mismatchedModel.getCalculationStatus().getMessage(),
                        is(Messages.MsgFundTransferCarriedLotCurrencyMismatch));

        // Direct open-lot helper also validates against FundTransferLotBuilder.AvailableLot currencies.
        List<FundTransferLotBuilder.AvailableLot> gbpOpenLots = List.of(new FundTransferLotBuilder.AvailableLot(
                        LocalDate.parse("2020-01-01"), Values.Share.factorize(10),
                        Money.of("GBP", Values.Amount.factorize(1000)), originBuy.getUUID()));

        IStatus directMismatch = model.validateCarriedLotsAgainstAvailableLots(gbpOpenLots);
        assertThat(directMismatch.getSeverity(), is(IStatus.ERROR));
        assertThat(directMismatch.getMessage(), is(Messages.MsgFundTransferCarriedLotCurrencyMismatch));
    }

    @Test
    public void testManualCarriedLotValidationRespectsTimedSameDayCutoff()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(10), Values.Amount.factorize(1000)) //
                        .buy(sourceFund, "2020-06-01T14:00", Values.Share.factorize(5), Values.Amount.factorize(600)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);

        // At 10:00 on 2020-06-01, the 14:00 purchase is not yet open; manual validation of the earlier lot must pass.
        FundTransferModel morningModel = new FundTransferModel(client);
        morningModel.setSourcePortfolio(sourcePortfolio);
        morningModel.setTargetPortfolio(targetPortfolio);
        morningModel.setSourceSecurity(sourceFund);
        morningModel.setTargetSecurity(targetFund);
        morningModel.setDate(LocalDate.parse("2020-06-01"));
        morningModel.setTime(LocalTime.of(10, 0));
        morningModel.setSourceShares(Values.Share.factorize(5));
        morningModel.setTargetShares(Values.Share.factorize(5));
        morningModel.setSourceAmount(Values.Amount.factorize(600));
        morningModel.setTargetAmount(Values.Amount.factorize(600));

        assertThat(morningModel.getCalculationStatus().getSeverity(), is(IStatus.OK));
        morningModel.setCarriedLotAcquisitionAmount(morningModel.getCarriedLots().get(0), Values.Amount.factorize(505));
        assertThat(morningModel.getCalculationStatus().getSeverity(), is(IStatus.OK));

        // A transfer at 15:00 can use both lots, but moving its time back to 10:00 invalidates the 14:00 lot.
        FundTransferModel afternoonModel = new FundTransferModel(client);
        afternoonModel.setSourcePortfolio(sourcePortfolio);
        afternoonModel.setTargetPortfolio(targetPortfolio);
        afternoonModel.setSourceSecurity(sourceFund);
        afternoonModel.setTargetSecurity(targetFund);
        afternoonModel.setDate(LocalDate.parse("2020-06-01"));
        afternoonModel.setTime(LocalTime.of(15, 0));
        afternoonModel.setSourceShares(Values.Share.factorize(12));
        afternoonModel.setTargetShares(Values.Share.factorize(12));
        afternoonModel.setSourceAmount(Values.Amount.factorize(1500));
        afternoonModel.setTargetAmount(Values.Amount.factorize(1500));

        assertThat(afternoonModel.getCalculationStatus().getSeverity(), is(IStatus.OK));
        assertThat(afternoonModel.getCarriedLots().size(), is(2));
        afternoonModel.setCarriedLotAcquisitionAmount(afternoonModel.getCarriedLots().get(0),
                        Values.Amount.factorize(1005));
        assertThat(afternoonModel.getCalculationStatus().getSeverity(), is(IStatus.OK));

        afternoonModel.setTime(LocalTime.of(10, 0));
        assertThat(afternoonModel.getCalculationStatus().getSeverity(), is(IStatus.ERROR));
        assertThat(afternoonModel.getCalculationStatus().getMessage(),
                        is(Messages.MsgFundTransferCarriedLotExceedsAvailableShares));

        afternoonModel.setTime(LocalTime.of(15, 0));
        assertThat(afternoonModel.getCalculationStatus().getSeverity(), is(IStatus.OK));
    }

    @Test
    public void testManualCarriedLotValidationRespectsPriorNonFifoFundTransfer()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(5), Values.Amount.factorize(500)) //
                        .buy(sourceFund, "2020-02-01", Values.Share.factorize(5), Values.Amount.factorize(700)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);
        PortfolioTransaction janBuy = sourcePortfolio.getTransactions().get(0);
        PortfolioTransaction febBuy = sourcePortfolio.getTransactions().get(1);

        // Prior non-FIFO transfer consumed the February lot specifically, leaving only the January lot open.
        FundTransferEntry priorTransfer = new FundTransferEntry(sourcePortfolio, targetPortfolio);
        priorTransfer.setDate(LocalDate.parse("2020-03-01").atStartOfDay());
        priorTransfer.setSourceSecurity(sourceFund);
        priorTransfer.setTargetSecurity(targetFund);
        priorTransfer.setSourceShares(Values.Share.factorize(5));
        priorTransfer.setTargetShares(Values.Share.factorize(5));
        priorTransfer.setSourceMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(750)));
        priorTransfer.setTargetMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(750)));
        priorTransfer.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-02-01"),
                        Values.Share.factorize(5), Values.Share.factorize(5),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(700)), febBuy.getUUID()));
        priorTransfer.insert();

        // A new manual transfer referencing the already-consumed February lot must be rejected.
        FundTransferEntry staleLotEntry = new FundTransferEntry(sourcePortfolio, targetPortfolio);
        staleLotEntry.setDate(LocalDate.parse("2020-06-01").atStartOfDay());
        staleLotEntry.setSourceSecurity(sourceFund);
        staleLotEntry.setTargetSecurity(targetFund);
        staleLotEntry.setSourceShares(Values.Share.factorize(5));
        staleLotEntry.setTargetShares(Values.Share.factorize(5));
        staleLotEntry.setSourceMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(800)));
        staleLotEntry.setTargetMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(800)));
        staleLotEntry.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-02-01"),
                        Values.Share.factorize(5), Values.Share.factorize(5),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(700)), febBuy.getUUID()));

        FundTransferModel staleModel = new FundTransferModel(client);
        staleModel.setSource(staleLotEntry);
        assertThat(staleModel.getCalculationStatus().getSeverity(), is(IStatus.ERROR));
        assertThat(staleModel.getCalculationStatus().getMessage(),
                        is(Messages.MsgFundTransferCarriedLotExceedsAvailableShares));

        // Resetting recalculates from the still-open January lot and validates OK.
        staleModel.resetCarriedLots();
        assertThat(staleModel.getCalculationStatus().getSeverity(), is(IStatus.OK));
        assertThat(staleModel.getCarriedLots().size(), is(1));
        assertThat(staleModel.getCarriedLots().get(0).getSourceTransactionUUID(), is(janBuy.getUUID()));
        staleModel.setCarriedLotAcquisitionAmount(staleModel.getCarriedLots().get(0), Values.Amount.factorize(510));
        assertThat(staleModel.getCalculationStatus().getSeverity(), is(IStatus.OK));
    }

    @Test
    public void testAutomaticCarriedLotsRejectZeroRoundedBasis()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder() //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(100), Values.Amount.factorize(1)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder().addTo(client);

        FundTransferModel model = new FundTransferModel(client);
        model.setSourcePortfolio(sourcePortfolio);
        model.setTargetPortfolio(targetPortfolio);
        model.setSourceSecurity(sourceFund);
        model.setTargetSecurity(targetFund);
        model.setDate(LocalDate.parse("2020-06-01"));
        model.setTime(LocalTime.MIDNIGHT);
        model.setSourceShares(Values.Share.factorize(0.1));
        model.setTargetShares(Values.Share.factorize(0.1));
        model.setSourceAmount(Values.Amount.factorize(1));
        model.setTargetAmount(Values.Amount.factorize(1));

        assertThat(model.getCalculationStatus().getSeverity(), is(IStatus.ERROR));
        assertThat(model.getCalculationStatus().getMessage(), is(Messages.MsgFundTransferCarriedLotValuesMustBePositive));
    }
}
