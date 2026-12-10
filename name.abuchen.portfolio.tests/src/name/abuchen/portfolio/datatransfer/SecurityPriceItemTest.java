package name.abuchen.portfolio.datatransfer;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;

import java.time.LocalDate;

import org.junit.Test;

import name.abuchen.portfolio.datatransfer.Extractor.SecurityPriceItem;
import name.abuchen.portfolio.datatransfer.actions.InsertAction;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.SecurityPrice;
import name.abuchen.portfolio.money.CurrencyUnit;
import name.abuchen.portfolio.money.Values;

@SuppressWarnings("nls")
public class SecurityPriceItemTest
{
    @Test
    public void testThatPriceIsImportedForTheChosenExistingSecurity()
    {
        var client = new Client();
        var existing = new Security("SAP SE", CurrencyUnit.EUR);
        client.addSecurity(existing);

        // extracted for a new security, then the user chooses the existing one
        var extracted = new Security("SAP", CurrencyUnit.EUR);
        var item = new SecurityPriceItem(extracted,
                        new SecurityPrice(LocalDate.parse("2024-01-02"), Values.Quote.factorize(100)));

        item.setSecurity(existing);
        item.apply(new InsertAction(client), null);

        assertThat(item.getSecurity(), is(existing));
        assertThat(existing.getPrices().size(), is(1));
        assertThat(existing.getPrices().get(0).getValue(), is(Values.Quote.factorize(100)));
        assertThat(extracted.getPrices(), empty());
        assertThat(client.getSecurities().size(), is(1));
    }
}
