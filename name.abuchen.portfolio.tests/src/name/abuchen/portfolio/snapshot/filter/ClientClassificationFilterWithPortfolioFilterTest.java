package name.abuchen.portfolio.snapshot.filter;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import name.abuchen.portfolio.junit.AccountBuilder;
import name.abuchen.portfolio.junit.PortfolioBuilder;
import name.abuchen.portfolio.junit.SecurityBuilder;
import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.Classification;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.FundTransferEntry;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.Taxonomy;
import name.abuchen.portfolio.money.CurrencyUnit;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.Values;

/**
 * Test case to verify that ClientClassificationFilter properly handles
 * ReadOnlyAccount instances when the client is already filtered by some other
 * filter. This reproduces the bug described in PR #4838 where account
 * categorization checks fail when dealing with filtered clients that already
 * contain ReadOnlyAccount instances instead of original Account instances.
 */
@SuppressWarnings("nls")
public class ClientClassificationFilterWithPortfolioFilterTest
{
    private Client client;
    private Classification cashClassification;

    @Before
    public void prepare()
    {
        client = new Client();

        var security = new SecurityBuilder().addTo(client);

        Arrays.asList("A", "B", "C").forEach(index -> {
            Account a = new AccountBuilder() //
                            .deposit_("2016-01-01", Values.Amount.factorize(100))
                            .dividend("2016-03-01", Values.Amount.factorize(10), security) //
                            .addTo(client);
            a.setName("Account " + index);

            Portfolio p = new PortfolioBuilder(a) //
                            .buy(security, "2016-02-01", Values.Share.factorize(1), Values.Amount.factorize(100))
                            .addTo(client);
            p.setName("Portfolio " + index);
        });

        // Create a simple taxonomy with a cash classification
        var taxonomy = new Taxonomy("Test Taxonomy");
        var root = new Classification("root", "Root");
        taxonomy.setRootNode(root);

        // Create a cash classification that includes all accounts
        cashClassification = new Classification(root, "cash", "Cash");
        root.addChild(cashClassification);

        // Add all accounts to the cash classification with 100% weight
        for (Account account : client.getAccounts())
        {
            cashClassification.addAssignment(new Classification.Assignment(account));
        }

        client.addTaxonomy(taxonomy);
    }

    @Test
    public void testClassificationFilterAfterPortfolioFilter()
    {
        // Create a PortfolioClientFilter that includes all portfolios and
        // accounts, This will wrap the original accounts in ReadOnlyAccount
        // instances
        var portfolioFilter = new PortfolioClientFilter(client.getPortfolios(), client.getAccounts());

        var filteredByPortfolio = portfolioFilter.filter(client);

        // Verify that the portfolio filter worked
        assertThat("Portfolio filter should preserve all portfolios", filteredByPortfolio.getPortfolios().size(),
                        is(client.getPortfolios().size()));
        assertThat("Portfolio filter should preserve all accounts", filteredByPortfolio.getAccounts().size(),
                        is(client.getAccounts().size()));

        // Now apply the classification filter on the already-filtered client
        var classificationFilter = new ClientClassificationFilter(cashClassification);
        var filteredByClassification = classificationFilter.filter(filteredByPortfolio);

        // The classification filter should work correctly even on a
        // pre-filtered client
        assertThat("Classification filter should work on pre-filtered client",
                        filteredByClassification.getAccounts().size() > 0, is(true));

        // Verify that the accounts in the classification-filtered client have
        // transactions
        var hasTransactions = filteredByClassification.getAccounts().stream()
                        .anyMatch(account -> !account.getTransactions().isEmpty());

        assertThat("Accounts should have transactions after classification filter", hasTransactions, is(true));
    }

    @Test
    public void testClassificationFilterKeepsFundTransfers()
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

        Classification targetClassification = new Classification("target", "Target Fund");
        targetClassification.addAssignment(new Classification.Assignment(targetFund));

        Client targetOnly = new ClientClassificationFilter(targetClassification).filter(client);
        PortfolioTransaction targetTransaction = findTransaction(targetOnly.getPortfolios().get(1),
                        PortfolioTransaction.Type.FUND_TRANSFER_IN);

        assertThat(targetTransaction.getCrossEntry().getOwner(targetTransaction), is(targetOnly.getPortfolios().get(1)));
        assertThat(((FundTransferEntry) targetTransaction.getCrossEntry()).getCarriedLots().size(), is(1));

        Classification bothClassification = new Classification("both", "Both Funds");
        bothClassification.addAssignment(new Classification.Assignment(sourceFund));
        bothClassification.addAssignment(new Classification.Assignment(targetFund));

        Client both = new ClientClassificationFilter(bothClassification).filter(client);
        PortfolioTransaction sourceTransaction = findTransaction(both.getPortfolios().get(0),
                        PortfolioTransaction.Type.FUND_TRANSFER_OUT);
        PortfolioTransaction copiedTargetTransaction = findTransaction(both.getPortfolios().get(1),
                        PortfolioTransaction.Type.FUND_TRANSFER_IN);

        assertThat(sourceTransaction.getCrossEntry(), is(copiedTargetTransaction.getCrossEntry()));
    }

    @Test
    public void testClassificationFilterPreservesSingleSidedFundTransfersAfterPortfolioFilter()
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

        Classification bothClassification = new Classification("both", "Both Funds");
        bothClassification.addAssignment(new Classification.Assignment(sourceFund));
        bothClassification.addAssignment(new Classification.Assignment(targetFund));

        // Source-only portfolio filter followed by classification with both
        // funds must keep the single visible outbound leg.
        Client sourceOnlyPortfolio = new PortfolioClientFilter(sourcePortfolio).filter(fundTransferClient);
        Client sourceOnlyFiltered = new ClientClassificationFilter(bothClassification).filter(sourceOnlyPortfolio);
        PortfolioTransaction sourceTx = findTransaction(sourceOnlyFiltered.getPortfolios().get(0),
                        PortfolioTransaction.Type.FUND_TRANSFER_OUT);
        assertThat(sourceTx.getShares(), is(Values.Share.factorize(3)));
        assertThat(sourceTx.getCrossEntry().getOwner(sourceTx), is(sourceOnlyFiltered.getPortfolios().get(0)));
        assertThat(((FundTransferEntry) sourceTx.getCrossEntry()).isInternalTo(sourceOnlyFiltered), is(false));

        // Target-only portfolio filter followed by classification with both
        // funds must preserve the visible inbound leg without throwing NPE.
        Client targetOnlyPortfolio = new PortfolioClientFilter(targetPortfolio).filter(fundTransferClient);
        Client targetOnlyFiltered = new ClientClassificationFilter(bothClassification).filter(targetOnlyPortfolio);
        PortfolioTransaction targetTx = findTransaction(targetOnlyFiltered.getPortfolios().get(0),
                        PortfolioTransaction.Type.FUND_TRANSFER_IN);
        assertThat(targetTx.getShares(), is(Values.Share.factorize(5)));
        assertThat(targetTx.getCrossEntry().getOwner(targetTx), is(targetOnlyFiltered.getPortfolios().get(0)));
        assertThat(((FundTransferEntry) targetTx.getCrossEntry()).isInternalTo(targetOnlyFiltered), is(false));
        assertThat(((FundTransferEntry) targetTx.getCrossEntry()).getCarriedLots().size(), is(1));

        // Unequal-weighted portfolio filter (50% source / 100% target) creates
        // one linked pair plus one single-sided excess leg; chaining a
        // classification filter must preserve both.
        int half = Classification.ONE_HUNDRED_PERCENT / 2;
        Client weightedPortfolio = new PortfolioClientFilter(Arrays.asList(sourcePortfolio, targetPortfolio),
                        Collections.emptyList(), Map.of(sourcePortfolio, half)).filter(fundTransferClient);
        Client weightedFiltered = new ClientClassificationFilter(bothClassification).filter(weightedPortfolio);

        List<PortfolioTransaction> weightedSource = weightedFiltered.getPortfolios().get(0).getTransactions().stream()
                        .filter(t -> t.getType() == PortfolioTransaction.Type.FUND_TRANSFER_OUT).toList();
        List<PortfolioTransaction> weightedTarget = weightedFiltered.getPortfolios().get(1).getTransactions().stream()
                        .filter(t -> t.getType() == PortfolioTransaction.Type.FUND_TRANSFER_IN).toList();

        assertThat(weightedSource.size(), is(1));
        assertThat(weightedSource.get(0).getShares(), is(Values.Share.factorize(1.5)));
        assertThat(weightedTarget.size(), is(2));
        assertThat(weightedTarget.stream().mapToLong(PortfolioTransaction::getShares).sum(),
                        is(Values.Share.factorize(5)));
        assertThat(weightedTarget.stream()
                        .filter(t -> ((FundTransferEntry) t.getCrossEntry()).isInternalTo(weightedFiltered)).count(),
                        is(1L));
    }

    private PortfolioTransaction findTransaction(Portfolio portfolio, PortfolioTransaction.Type type)
    {
        return portfolio.getTransactions().stream().filter(t -> t.getType() == type).findFirst()
                        .orElseThrow(IllegalArgumentException::new);
    }
}
