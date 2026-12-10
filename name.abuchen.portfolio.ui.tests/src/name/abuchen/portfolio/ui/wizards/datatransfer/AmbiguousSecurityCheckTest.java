package name.abuchen.portfolio.ui.wizards.datatransfer;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.Test;

import name.abuchen.portfolio.datatransfer.Extractor;
import name.abuchen.portfolio.datatransfer.ImportAction.Status.Code;
import name.abuchen.portfolio.datatransfer.SecurityCache;
import name.abuchen.portfolio.model.BuySellEntry;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.SecurityPrice;
import name.abuchen.portfolio.money.CurrencyUnit;
import name.abuchen.portfolio.money.Values;

@SuppressWarnings("nls")
public class AmbiguousSecurityCheckTest
{
    private Security inUSD;
    private Security inEUR;

    private ExtractedEntry securityEntry;
    private ExtractedEntry purchase;
    private List<ExtractedEntry> entries;

    private void setup(boolean isNewSecurityAllowed)
    {
        // the same security twice, once in USD and once in EUR
        inUSD = new Security("D-Wave Quantum", CurrencyUnit.USD);
        inUSD.setIsin("US26740W1099");
        inEUR = new Security("D-Wave Quantum", CurrencyUnit.EUR);
        inEUR.setIsin("US26740W1099");

        var placeholder = new Security("D-Wave Quantum Inc.", CurrencyUnit.EUR);
        placeholder.setIsin("US26740W1099");

        var securityItem = new Extractor.SecurityItem(placeholder);
        securityItem.setAmbiguity(new SecurityCache.Ambiguity(List.of(inUSD, inEUR), isNewSecurityAllowed));
        securityEntry = new ExtractedEntry(securityItem);

        var entry = new BuySellEntry();
        entry.setType(PortfolioTransaction.Type.BUY);
        entry.setDate(LocalDateTime.parse("2024-01-02T00:00"));
        entry.setSecurity(placeholder);
        entry.setShares(Values.Share.factorize(10));
        entry.setCurrencyCode(CurrencyUnit.EUR);
        entry.setAmount(Values.Amount.factorize(100));
        purchase = new ExtractedEntry(new Extractor.BuySellEntryItem(entry));
        purchase.setSecurityDependency(securityEntry);

        entries = List.of(securityEntry, purchase);
    }

    private void check()
    {
        entries.forEach(ExtractedEntry::clearStatus);
        entries.forEach(e -> AmbiguousSecurityCheck.checkSecurity(e, entries));
        entries.forEach(AmbiguousSecurityCheck::checkTransaction);
    }

    @Test
    public void testThatAmbiguousSecurityIsNotImportedAsNewSecurity()
    {
        setup(false);
        check();

        assertThat(securityEntry.getMaxCode(), is(Code.ERROR));
        assertThat(securityEntry.isImported(), is(false));

        assertThat(purchase.getMaxCode(), is(Code.WARNING));
        assertThat(purchase.isImported(), is(false));

        // the user can choose the security from the transaction as well
        assertThat(AmbiguousSecurityCheck.getAmbiguousSecurityDependency(purchase), is(securityEntry));
    }

    @Test
    public void testThatChoosingAnExistingSecurityClearsTheStatus()
    {
        setup(false);

        // what "Use existing security" does
        securityEntry.setImported(false);
        purchase.setSecurityOverride(inEUR);

        check();

        assertThat(securityEntry.getMaxCode(), is(Code.OK));
        assertThat(securityEntry.isImported(), is(false));

        assertThat(purchase.getMaxCode(), is(Code.OK));
        assertThat(purchase.isImported(), is(true));
    }

    @Test
    public void testThatTickerOnlyMatchCanBeImportedAsNewSecurity()
    {
        setup(true);
        check();

        assertThat(securityEntry.getMaxCode(), is(Code.WARNING));
        assertThat(purchase.getMaxCode(), is(Code.WARNING));
        assertThat(purchase.isImported(), is(false));

        // what "Import" on the security entry does
        securityEntry.setImported(true);
        check();

        assertThat(securityEntry.isImported(), is(true));
        assertThat(purchase.getMaxCode(), is(Code.OK));
        assertThat(purchase.isImported(), is(true));
    }

    @Test
    public void testThatEntriesWithoutAmbiguityAreNotChanged()
    {
        setup(false);
        var other = new ExtractedEntry(new Extractor.SecurityItem(new Security("Other", CurrencyUnit.EUR)));

        AmbiguousSecurityCheck.checkSecurity(other, List.of(other));
        AmbiguousSecurityCheck.checkTransaction(other);

        assertThat(other.getMaxCode(), is(Code.OK));
        assertThat(AmbiguousSecurityCheck.getAmbiguity(other), is(nullValue()));
        assertThat(AmbiguousSecurityCheck.getAmbiguousSecurityDependency(other), is(nullValue()));
    }

    @Test
    public void testThatMessageNamesCandidatesWithCurrency()
    {
        setup(false);

        var message = AmbiguousSecurityCheck
                        .getMessage(((Extractor.SecurityItem) securityEntry.getItem()).getAmbiguity());

        assertThat(message, containsString(AmbiguousSecurityCheck.getLabelWithCurrency(inUSD)));
        assertThat(message, containsString(AmbiguousSecurityCheck.getLabelWithCurrency(inEUR)));
        assertThat(AmbiguousSecurityCheck.getLabelWithCurrency(inUSD), containsString("USD"));
        assertThat(message, not(containsString("...")));
        assertThat(message, not(containsString("\u2026")));
    }

    private static ExtractedEntry priceOf(ExtractedEntry securityEntry)
    {
        var price = new ExtractedEntry(new Extractor.SecurityPriceItem(securityEntry.getItem().getSecurity(),
                        new SecurityPrice(LocalDate.parse("2024-01-02"), Values.Quote.factorize(10))));
        price.setSecurityDependency(securityEntry);
        return price;
    }

    @Test
    public void testThatPricesForSecurityInOtherCurrencyMustBeConfirmed()
    {
        setup(false);

        // the placeholder is in EUR, the user chooses the security in USD
        var price = priceOf(securityEntry);
        price.setSecurityOverride(inUSD);

        AmbiguousSecurityCheck.checkPriceCurrency(price);

        assertThat(price.getMaxCode(), is(Code.WARNING));
        assertThat(price.isImported(), is(false));
        assertThat(price.getStatus().findFirst().orElseThrow().getMessage(), containsString("USD"));
    }

    @Test
    public void testThatPricesForSecurityInSameCurrencyAreImported()
    {
        setup(false);

        var price = priceOf(securityEntry);
        price.setSecurityOverride(inEUR);

        AmbiguousSecurityCheck.checkPriceCurrency(price);

        assertThat(price.getMaxCode(), is(Code.OK));
        assertThat(price.isImported(), is(true));
    }
}
