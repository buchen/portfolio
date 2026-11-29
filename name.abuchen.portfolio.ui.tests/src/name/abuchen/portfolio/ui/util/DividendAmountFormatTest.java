package name.abuchen.portfolio.ui.util;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.Test;

import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.SecurityEvent.DividendEvent;
import name.abuchen.portfolio.model.SecurityPrice;
import name.abuchen.portfolio.money.CurrencyUnit;
import name.abuchen.portfolio.money.ExchangeRateProviderFactory;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.Values;

@SuppressWarnings("nls")
public class DividendAmountFormatTest
{
    private static final LocalDate RATE_DATE = LocalDate.of(2026, 11, 2);
    private static final LocalDate EX_DATE = LocalDate.of(2026, 11, 20);
    private static final LocalDate PAY_DATE = LocalDate.of(2026, 12, 10);

    /**
     * The exchange rate comes from an exchange rate security (1 ARS = 0.001
     * EUR). Argentine pesos are neither quoted by the ECB nor fixed to the
     * euro, so no other provider interferes.
     */
    private static ExchangeRateProviderFactory factory(boolean withPrice)
    {
        var client = new Client();
        var rates = new Security("ARS/EUR", "ARS");
        rates.setTargetCurrencyCode(CurrencyUnit.EUR);
        if (withPrice)
            rates.addPrice(new SecurityPrice(RATE_DATE, Values.Quote.factorize(0.001)));
        client.addSecurity(rates);

        return new ExchangeRateProviderFactory(client);
    }

    private static DividendEvent event(LocalDate payDate, Money amount)
    {
        return new DividendEvent(EX_DATE, payDate, amount, "test");
    }

    @Test
    public void testAmountInBaseCurrencyIsNotConverted()
    {
        var event = event(PAY_DATE, Money.of(CurrencyUnit.EUR, 50));

        assertThat(DividendAmountFormat.convert(event, factory(true), CurrencyUnit.EUR), is(Optional.empty()));
        assertThat(DividendAmountFormat.format(event, factory(true), CurrencyUnit.EUR),
                        is(Values.Money.formatAlwaysVisible(Money.of(CurrencyUnit.EUR, 50), CurrencyUnit.EUR)));
    }

    /** the payment date lies after the last rate: the last rate applies */
    @Test
    public void testForeignAmountIsConvertedAndAppended()
    {
        var amount = Money.of("ARS", Values.Amount.factorize(1500));
        var event = event(PAY_DATE, amount);

        var converted = Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1.50));
        assertThat(DividendAmountFormat.convert(event, factory(true), CurrencyUnit.EUR), is(Optional.of(converted)));
        assertThat(DividendAmountFormat.format(event, factory(true), CurrencyUnit.EUR),
                        is(Values.Money.formatAlwaysVisible(amount, CurrencyUnit.EUR) + " ("
                                        + Values.Money.formatAlwaysVisible(converted, "ARS") + ")"));
    }

    @Test
    public void testExDateIsUsedWithoutPaymentDate()
    {
        var event = event(null, Money.of("ARS", Values.Amount.factorize(1500)));

        assertThat(DividendAmountFormat.convert(event, factory(true), CurrencyUnit.EUR),
                        is(Optional.of(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(1.50)))));
    }

    @Test
    public void testCurrencyWithoutSeriesIsNotConverted()
    {
        var amount = Money.of("VND", Values.Amount.factorize(10000));
        var event = event(PAY_DATE, amount);

        assertThat(DividendAmountFormat.convert(event, factory(true), CurrencyUnit.EUR), is(Optional.empty()));
        assertThat(DividendAmountFormat.format(event, factory(true), CurrencyUnit.EUR),
                        is(Values.Money.formatAlwaysVisible(amount, CurrencyUnit.EUR)));
    }

    /** a series without any rate would convert at 1:1 - show no amount instead */
    @Test
    public void testSeriesWithoutRateIsNotConverted()
    {
        var factory = factory(false);
        var event = event(PAY_DATE, Money.of("ARS", Values.Amount.factorize(1500)));

        assertThat(factory.hasTimeSeries("ARS", CurrencyUnit.EUR), is(true));
        assertThat(DividendAmountFormat.convert(event, factory, CurrencyUnit.EUR), is(Optional.empty()));
    }

    @Test
    public void testEventWithoutAmount()
    {
        var event = event(PAY_DATE, null);

        assertThat(DividendAmountFormat.convert(event, factory(true), CurrencyUnit.EUR), is(Optional.empty()));
        assertThat(DividendAmountFormat.format(event, factory(true), CurrencyUnit.EUR), is(nullValue()));
    }
}
