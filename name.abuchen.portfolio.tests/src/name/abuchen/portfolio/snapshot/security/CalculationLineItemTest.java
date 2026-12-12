package name.abuchen.portfolio.snapshot.security;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.eclipse.core.runtime.NullProgressMonitor;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import name.abuchen.portfolio.junit.PortfolioBuilder;
import name.abuchen.portfolio.junit.SecurityBuilder;
import name.abuchen.portfolio.junit.TestCurrencyConverter;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.ClientFactory;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.SaveFlag;
import name.abuchen.portfolio.model.SecurityPrice;
import name.abuchen.portfolio.snapshot.SecurityPosition;

@SuppressWarnings("nls")
public class CalculationLineItemTest
{
    private static final Instant UPDATED_AT = Instant.parse("2021-04-07T10:00:00Z");

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void testSortByDateWithoutUpdatedAtFromXml() throws IOException
    {
        assertSortedByDate(reload("client.xml", EnumSet.of(SaveFlag.XML)));
    }

    @Test
    public void testSortByDateWithoutUpdatedAtFromBinary() throws IOException
    {
        assertSortedByDate(reload("client.portfolio", EnumSet.of(SaveFlag.BINARY, SaveFlag.COMPRESSED)));
    }

    /**
     * Saves three deliveries of the same day, of which the first (1 share) and
     * the last (3 shares) have no updatedAt, and loads them back the way the
     * application opens a file.
     */
    private Client reload(String filename, Set<SaveFlag> flags) throws IOException
    {
        var client = new Client();
        var security = new SecurityBuilder().addTo(client);
        var portfolio = new PortfolioBuilder() //
                        .inbound_delivery(security, "2020-01-01", 1, 100) //
                        .inbound_delivery(security, "2020-01-01", 2, 200) //
                        .inbound_delivery(security, "2020-01-01", 3, 300) //
                        .addTo(client);

        var transactions = portfolio.getTransactions();
        transactions.get(0).setUpdatedAt(null);
        transactions.get(1).setUpdatedAt(UPDATED_AT);
        transactions.get(2).setUpdatedAt(null);

        var file = new File(tempFolder.getRoot(), filename);
        ClientFactory.saveAs(client, file, null, flags);
        return ClientFactory.load(file, null, new NullProgressMonitor());
    }

    private void assertSortedByDate(Client client)
    {
        var portfolio = client.getPortfolios().get(0);
        var tx1 = item(portfolio, 1);
        var tx2 = item(portfolio, 2);
        var tx3 = item(portfolio, 3);

        assertThat(tx1.getTransaction().orElseThrow().getUpdatedAt(), is(nullValue()));
        assertThat(tx2.getTransaction().orElseThrow().getUpdatedAt(), is(UPDATED_AT));
        assertThat(tx3.getTransaction().orElseThrow().getUpdatedAt(), is(nullValue()));

        assertThat(tx1.getOrderingHint(), is(0L));
        assertThat(tx2.getOrderingHint(), is(UPDATED_AT.getEpochSecond()));
        assertThat(CalculationLineItem.BY_DATE.compare(tx1, tx3), is(0));

        var atEnd = CalculationLineItem.atEnd(portfolio,
                        new SecurityPosition(client.getSecurities().get(0), new TestCurrencyConverter(),
                                        new SecurityPrice(), Collections.emptyList()),
                        LocalDateTime.parse("2020-01-01T00:00"));

        // the transactions without updatedAt keep their relative order
        List<CalculationLineItem> list = new ArrayList<>(List.of(atEnd, tx3, tx2, tx1));
        Collections.sort(list, CalculationLineItem.BY_DATE);
        assertThat(list, contains(tx3, tx1, tx2, atEnd));
    }

    private CalculationLineItem item(Portfolio portfolio, long shares)
    {
        PortfolioTransaction tx = portfolio.getTransactions().stream().filter(t -> t.getShares() == shares)
                        .findAny().orElseThrow();
        return CalculationLineItem.of(portfolio, tx);
    }
}
