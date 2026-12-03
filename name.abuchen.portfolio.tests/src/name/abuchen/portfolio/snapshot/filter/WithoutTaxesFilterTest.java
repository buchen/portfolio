package name.abuchen.portfolio.snapshot.filter;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import name.abuchen.portfolio.junit.AccountBuilder;
import name.abuchen.portfolio.junit.PortfolioBuilder;
import name.abuchen.portfolio.junit.SecurityBuilder;
import name.abuchen.portfolio.junit.TestCurrencyConverter;
import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.AccountTransferEntry;
import name.abuchen.portfolio.model.Classification;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.FundTransferEntry;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.Transaction;
import name.abuchen.portfolio.money.CurrencyConverter;
import name.abuchen.portfolio.money.CurrencyUnit;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.snapshot.AccountSnapshot;
import name.abuchen.portfolio.snapshot.ClientPerformanceSnapshot;
import name.abuchen.portfolio.snapshot.ClientPerformanceSnapshot.CategoryType;
import name.abuchen.portfolio.util.Interval;

@SuppressWarnings("nls")
public class WithoutTaxesFilterTest
{
    private Client client;

    /**
     * Creates three portfolios (A-C) with a reference account each.
     */
    @Before
    public void setupClient()
    {
        client = new Client();

        Security security1 = new SecurityBuilder().addTo(client);
        Security security2 = new SecurityBuilder().addTo(client);

        Arrays.asList("A", "B", "C").forEach(index -> {
            Account a = new AccountBuilder() //
                            .deposit_("2016-01-01", Values.Amount.factorize(100))
                            .tax_____("2016-01-02", Values.Amount.factorize(5))
                            .taxrefnd("2016-02-02", Values.Amount.factorize(5))
                            .interest("2016-02-15", Values.Amount.factorize(6), Values.Amount.factorize(1))
                            .dividend("2016-03-01", Values.Amount.factorize(10), Values.Amount.factorize(1), security1) //
                            .addTo(client);
            a.setName(index);

            Portfolio p = new PortfolioBuilder(a) //
                            .buy(security1, "2016-02-01", Values.Share.factorize(1), Values.Amount.factorize(100),
                                            Values.Amount.factorize(10), Values.Amount.factorize(5))
                            .outbound_delivery(security1, "2016-02-02", Values.Share.factorize(1),
                                            Values.Amount.factorize(200), Values.Amount.factorize(20),
                                            Values.Amount.factorize(10))
                            .inbound_delivery(security2, "2016-03-01", Values.Share.factorize(2),
                                            Values.Amount.factorize(500), Values.Amount.factorize(9),
                                            Values.Amount.factorize(4))
                            .sell(security2, "2016-03-02", Values.Share.factorize(1), Values.Amount.factorize(250),
                                            Values.Amount.factorize(6), Values.Amount.factorize(3))
                            .addTo(client);
            p.setName(index);
        });
    }

    @Test
    public void testThatTaxAndTaxRefundIsNotIncluded()
    {
        Client result = new WithoutTaxesFilter().filter(client);

        assertThat(result.getPortfolios().size(), is(3));
        assertThat(result.getAccounts().size(), is(3));

        Account account = result.getAccounts().get(0);

        // 7 regular transactions + 4 corrections for buy, sell, interest, and dividend tx
        assertThat(account.getTransactions().size(), is(11));

        assertThat(account.getTransactions().stream() //
                        .filter(t -> t.getType() == AccountTransaction.Type.DIVIDENDS)
                        .filter(t -> t.getAmount() == Values.Amount.factorize(11)) //
                        .findAny().isPresent(), is(true));
        assertThat(account.getTransactions().stream().filter(t -> t.getType() == AccountTransaction.Type.REMOVAL)
                        .findAny().isPresent(), is(true));

        // taxes converted to withdrawal
        assertThat(account.getTransactions().stream().filter(t -> t.getType() == AccountTransaction.Type.TAXES)
                        .findAny().isPresent(), is(false));

        // expect 5 withdrawals: for the tax transaction + part of buy + sell + interest +
        // dividend
        assertThat(account.getTransactions().stream().filter(t -> t.getType() == AccountTransaction.Type.REMOVAL)
                        .count(), is(5L));

        // tax refund converted to deposit
        assertThat(account.getTransactions().stream().filter(t -> t.getType() == AccountTransaction.Type.TAX_REFUND)
                        .findAny().isPresent(), is(false));
        assertThat(account.getTransactions().stream().filter(t -> t.getType() == AccountTransaction.Type.DEPOSIT)
                        .count(), is(2L));

        assertThat(AccountSnapshot.create(account, new TestCurrencyConverter(), LocalDate.parse("2016-09-03"))
                        .getFunds(), is(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(10 + 250 + 6))));

        Portfolio portfolio = result.getPortfolios().get(0);
        assertThat(portfolio.getTransactions().size(), is(4));

        assertThat(portfolio.getTransactions().stream() //
                        .filter(t -> t.getType() == PortfolioTransaction.Type.BUY) //
                        .filter(t -> t.getDateTime().equals(LocalDateTime.parse("2016-02-01T00:00"))) //
                        .filter(t -> t.getAmount() == Values.Amount.factorize(100 - 5)) //
                        .findAny().isPresent(), is(true));

        assertThat(portfolio.getTransactions().stream() //
                        .filter(t -> t.getType() == PortfolioTransaction.Type.DELIVERY_OUTBOUND) //
                        .filter(t -> t.getDateTime().equals(LocalDateTime.parse("2016-02-02T00:00"))) //
                        .filter(t -> t.getAmount() == Values.Amount.factorize(200 + 10)) //
                        .findAny().isPresent(), is(true));

        assertThat(portfolio.getTransactions().stream() //
                        .filter(t -> t.getType() == PortfolioTransaction.Type.DELIVERY_INBOUND) //
                        .filter(t -> t.getDateTime().equals(LocalDateTime.parse("2016-03-01T00:00"))) //
                        .filter(t -> t.getAmount() == Values.Amount.factorize(500 - 4)) //
                        .findAny().isPresent(), is(true));

        assertThat(portfolio.getTransactions().stream() //
                        .filter(t -> t.getType() == PortfolioTransaction.Type.SELL) //
                        .filter(t -> t.getDateTime().equals(LocalDateTime.parse("2016-03-02T00:00"))) //
                        .filter(t -> t.getAmount() == Values.Amount.factorize(250 + 3)) //
                        .findAny().isPresent(), is(true));

    }

    @Test
    public void testMultipleFilters()
    {
        Client result = new WithoutTaxesFilter()
                        .filter(new PortfolioClientFilter(client.getPortfolios().get(0)).filter(client));

        assertThat(result.getPortfolios().size(), is(1));
        assertThat(result.getAccounts().size(), is(1));

        Account account = result.getAccounts().get(0);

        // dividend + withdrawal taxes + withdrawal dividend
        assertThat(account.getTransactions().size(), is(3));
        assertThat(account.getTransactions().stream() //
                        .filter(t -> t.getType() == AccountTransaction.Type.DIVIDENDS)
                        .filter(t -> t.getAmount() == Values.Amount.factorize(11)).findAny().isPresent(), is(true));

        assertThat(account.getTransactions().stream().filter(t -> t.getType() == AccountTransaction.Type.REMOVAL)
                        .findAny().isPresent(), is(true));

        assertThat(AccountSnapshot.create(account, new TestCurrencyConverter(), LocalDate.parse("2016-09-03"))
                        .getFunds(), is(Money.of(CurrencyUnit.EUR, 0)));

        Portfolio portfolio = result.getPortfolios().get(0);
        assertThat(portfolio.getTransactions().stream() //
                        .filter(t -> t.getType() == PortfolioTransaction.Type.DELIVERY_INBOUND) //
                        .filter(t -> t.getDateTime().equals(LocalDateTime.parse("2016-02-01T00:00"))) //
                        .filter(t -> t.getAmount() == Values.Amount.factorize(100 - 5)) //
                        .findAny().isPresent(), is(true));

        assertThat(portfolio.getTransactions().stream() //
                        .filter(t -> t.getType() == PortfolioTransaction.Type.DELIVERY_OUTBOUND) //
                        .filter(t -> t.getDateTime().equals(LocalDateTime.parse("2016-03-02T00:00"))) //
                        .filter(t -> t.getAmount() == Values.Amount.factorize(250 + 3)) //
                        .findAny().isPresent(), is(true));
    }

    @Test
    public void testAccountTransfersWithForex()
    {
        Client client = new Client();

        Account a = new Account();
        a.setCurrencyCode(CurrencyUnit.EUR);
        client.addAccount(a);

        Account b = new Account();
        b.setCurrencyCode(CurrencyUnit.USD);
        client.addAccount(b);

        AccountTransferEntry entry = new AccountTransferEntry(a, b);
        entry.setDate(LocalDateTime.now());
        entry.getSourceTransaction().setMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(100)));
        entry.getTargetTransaction().setMonetaryAmount(Money.of(CurrencyUnit.USD, Values.Amount.factorize(200)));

        Transaction.Unit forex = new Transaction.Unit(Transaction.Unit.Type.GROSS_VALUE, //
                        entry.getSourceTransaction().getMonetaryAmount(), //
                        entry.getTargetTransaction().getMonetaryAmount(), //
                        BigDecimal.valueOf(0.5));
        entry.getSourceTransaction().addUnit(forex);

        entry.insert();

        Client result = new WithoutTaxesFilter().filter(client);

        assertThat(result.getAccounts().size(), is(2));

        AccountTransferEntry copy = (AccountTransferEntry) result.getAccounts().get(0).getTransactions().get(0)
                        .getCrossEntry();
        assertThat(copy.getSourceAccount().getCurrencyCode(), is(CurrencyUnit.EUR));
        assertThat(copy.getTargetAccount().getCurrencyCode(), is(CurrencyUnit.USD));
    }

    @Test
    public void testFundTransfersAreKept()
    {
        Client client = new Client();
        Security sourceFund = new SecurityBuilder().addTo(client);
        Security targetFund = new SecurityBuilder().addTo(client);
        Account sourceAccount = new AccountBuilder().addTo(client);
        Account targetAccount = new AccountBuilder().addTo(client);

        Portfolio sourcePortfolio = new PortfolioBuilder(sourceAccount) //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(10),
                                        Values.Amount.factorize(1000)) //
                        .addTo(client);
        Portfolio targetPortfolio = new PortfolioBuilder(targetAccount).addTo(client);

        PortfolioTransaction sourceBuy = sourcePortfolio.getTransactions().get(0);

        FundTransferEntry entry = new FundTransferEntry(sourcePortfolio, targetPortfolio);
        entry.setDate(LocalDateTime.parse("2020-06-01T00:00"));
        entry.setSourceSecurity(sourceFund);
        entry.setTargetSecurity(targetFund);
        entry.setSourceShares(Values.Share.factorize(3));
        entry.setTargetShares(Values.Share.factorize(5));
        entry.setSourceMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(600)));
        entry.setTargetMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(600)));
        entry.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-01-01"),
                        Values.Share.factorize(3), Values.Share.factorize(5),
                        Money.of(CurrencyUnit.EUR, Values.Amount.factorize(300)), sourceBuy.getUUID()));
        entry.insert();

        Client result = new WithoutTaxesFilter().filter(client);

        PortfolioTransaction sourceTransaction = findTransaction(result.getPortfolios().get(0),
                        PortfolioTransaction.Type.FUND_TRANSFER_OUT);
        PortfolioTransaction targetTransaction = findTransaction(result.getPortfolios().get(1),
                        PortfolioTransaction.Type.FUND_TRANSFER_IN);

        assertThat(sourceTransaction.getCrossEntry(), is(targetTransaction.getCrossEntry()));
        assertThat(((FundTransferEntry) targetTransaction.getCrossEntry()).getCarriedLots().size(), is(1));
    }

    @Test
    public void testWithoutTaxesFilterPreservesSingleSidedFundTransfers()
    {
        Client fundTransferClient = new Client();
        Security sourceFund = new SecurityBuilder().addTo(fundTransferClient);
        Security targetFund = new SecurityBuilder().addTo(fundTransferClient);
        Account sourceAccount = new AccountBuilder().addTo(fundTransferClient);
        Account targetAccount = new AccountBuilder().addTo(fundTransferClient);

        Portfolio sourcePortfolio = new PortfolioBuilder(sourceAccount) //
                        .buy(sourceFund, "2020-01-01", Values.Share.factorize(10), Values.Amount.factorize(1000)) //
                        .addTo(fundTransferClient);
        Portfolio targetPortfolio = new PortfolioBuilder(targetAccount).addTo(fundTransferClient);

        PortfolioTransaction sourceBuy = sourcePortfolio.getTransactions().get(0);

        FundTransferEntry entry = new FundTransferEntry(sourcePortfolio, targetPortfolio);
        entry.setDate(LocalDateTime.parse("2020-06-01T00:00"));
        entry.setSourceSecurity(sourceFund);
        entry.setTargetSecurity(targetFund);
        entry.setSourceShares(Values.Share.factorize(3));
        entry.setTargetShares(Values.Share.factorize(5));
        entry.setSourceMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(600)));
        entry.setTargetMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(600)));
        entry.addCarriedLot(new FundTransferEntry.CarriedLot(LocalDate.parse("2020-01-01"), Values.Share.factorize(3),
                        Values.Share.factorize(5), Money.of(CurrencyUnit.EUR, Values.Amount.factorize(300)),
                        sourceBuy.getUUID()));
        entry.insert();

        // Target-only PortfolioClientFilter -> WithoutTaxesFilter must not
        // throw NPE and must keep the target leg with its carried lots.
        Client targetOnly = new WithoutTaxesFilter()
                        .filter(new PortfolioClientFilter(targetPortfolio).filter(fundTransferClient));
        PortfolioTransaction targetTx = findTransaction(targetOnly.getPortfolios().get(0),
                        PortfolioTransaction.Type.FUND_TRANSFER_IN);
        assertThat(targetTx.getShares(), is(Values.Share.factorize(5)));
        assertThat(targetTx.getCrossEntry().getOwner(targetTx), is(targetOnly.getPortfolios().get(0)));
        assertThat(((FundTransferEntry) targetTx.getCrossEntry()).isInternalTo(targetOnly), is(false));
        assertThat(((FundTransferEntry) targetTx.getCrossEntry()).getCarriedLots().size(), is(1));

        // Source-only PortfolioClientFilter -> WithoutTaxesFilter must keep the
        // outbound leg instead of dropping it.
        Client sourceOnly = new WithoutTaxesFilter()
                        .filter(new PortfolioClientFilter(sourcePortfolio).filter(fundTransferClient));
        PortfolioTransaction sourceTx = findTransaction(sourceOnly.getPortfolios().get(0),
                        PortfolioTransaction.Type.FUND_TRANSFER_OUT);
        assertThat(sourceTx.getShares(), is(Values.Share.factorize(3)));
        assertThat(sourceTx.getCrossEntry().getOwner(sourceTx), is(sourceOnly.getPortfolios().get(0)));
        assertThat(((FundTransferEntry) sourceTx.getCrossEntry()).isInternalTo(sourceOnly), is(false));

        // Unequal-weighted PortfolioClientFilter -> WithoutTaxesFilter must
        // keep both the linked common pair and the single-sided excess leg.
        int half = Classification.ONE_HUNDRED_PERCENT / 2;
        Client weighted = new WithoutTaxesFilter().filter(new PortfolioClientFilter(
                        Arrays.asList(sourcePortfolio, targetPortfolio), Collections.emptyList(),
                        Map.of(sourcePortfolio, half)).filter(fundTransferClient));

        List<PortfolioTransaction> weightedSource = weighted.getPortfolios().get(0).getTransactions().stream()
                        .filter(t -> t.getType() == PortfolioTransaction.Type.FUND_TRANSFER_OUT).toList();
        List<PortfolioTransaction> weightedTarget = weighted.getPortfolios().get(1).getTransactions().stream()
                        .filter(t -> t.getType() == PortfolioTransaction.Type.FUND_TRANSFER_IN).toList();

        assertThat(weightedSource.size(), is(1));
        assertThat(weightedSource.get(0).getShares(), is(Values.Share.factorize(1.5)));
        assertThat(weightedTarget.size(), is(2));
        assertThat(weightedTarget.stream().mapToLong(PortfolioTransaction::getShares).sum(),
                        is(Values.Share.factorize(5)));
        assertThat(weightedTarget.stream()
                        .filter(t -> ((FundTransferEntry) t.getCrossEntry()).isInternalTo(weighted)).count(), is(1L));
    }

    @Test
    public void comparePerformanceSnapshots()
    {
        Client filtered = new WithoutTaxesFilter().filter(client);

        Interval period = Interval.of(LocalDate.of(2015, Month.DECEMBER, 31), //
                        LocalDate.of(2016, Month.MARCH, 31));
        CurrencyConverter converter = new TestCurrencyConverter();

        ClientPerformanceSnapshot originalP = new ClientPerformanceSnapshot(client, converter, period);
        ClientPerformanceSnapshot filteredP = new ClientPerformanceSnapshot(filtered, converter, period);

        // taxes should be 0 with the filter applied, even though they were originally not
        assertThat(filteredP.getValue(CategoryType.TAXES).isZero(), is(true));
        assertThat(originalP.getValue(CategoryType.TAXES).isZero(), is(false));

        // tax payments are treated as withdrawals, so transfers should be lower accordingly
        assertThat(filteredP.getValue(CategoryType.TRANSFERS),
                is(originalP.getValue(CategoryType.TRANSFERS).subtract(originalP.getValue(CategoryType.TAXES))));

        // other categories should be the same with and without taxes
        assertThat(filteredP.getValue(CategoryType.INITIAL_VALUE), is(originalP.getValue(CategoryType.INITIAL_VALUE)));
        assertThat(filteredP.getValue(CategoryType.CAPITAL_GAINS), is(originalP.getValue(CategoryType.CAPITAL_GAINS)));
        assertThat(filteredP.getValue(CategoryType.REALIZED_CAPITAL_GAINS), is(originalP.getValue(CategoryType.REALIZED_CAPITAL_GAINS)));
        assertThat(filteredP.getValue(CategoryType.EARNINGS), is(originalP.getValue(CategoryType.EARNINGS)));
        assertThat(filteredP.getValue(CategoryType.FEES), is(originalP.getValue(CategoryType.FEES)));
        assertThat(filteredP.getValue(CategoryType.CURRENCY_GAINS), is(originalP.getValue(CategoryType.CURRENCY_GAINS)));
        assertThat(filteredP.getValue(CategoryType.FINAL_VALUE), is(originalP.getValue(CategoryType.FINAL_VALUE)));
    }

    private PortfolioTransaction findTransaction(Portfolio portfolio, PortfolioTransaction.Type type)
    {
        return portfolio.getTransactions().stream().filter(t -> t.getType() == type).findFirst()
                        .orElseThrow(IllegalArgumentException::new);
    }

}
