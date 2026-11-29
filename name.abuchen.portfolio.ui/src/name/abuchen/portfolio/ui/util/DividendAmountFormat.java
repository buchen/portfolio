package name.abuchen.portfolio.ui.util;

import java.time.LocalDate;
import java.util.Optional;

import name.abuchen.portfolio.model.SecurityEvent.DividendEvent;
import name.abuchen.portfolio.money.CurrencyConverterImpl;
import name.abuchen.portfolio.money.ExchangeRateProviderFactory;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.Values;

/**
 * Formats the amount of a dividend event. Dividend feeds report the amount in
 * the currency of the payment, which often is not the base currency of the
 * client. Then the amount converted into the base currency is appended in
 * brackets, for example "USD 0.50 (EUR 0.46)".
 */
public final class DividendAmountFormat
{
    private DividendAmountFormat()
    {
    }

    /**
     * Returns the amount of the event, followed by the amount in the base
     * currency if the event is in a foreign currency and an exchange rate is
     * available. Returns null if the event has no amount.
     */
    public static String format(DividendEvent event, ExchangeRateProviderFactory factory, String baseCurrency)
    {
        var amount = event.getAmount();
        if (amount == null)
            return null;

        var text = Values.Money.formatAlwaysVisible(amount, baseCurrency);

        // the converted amount always carries its currency code: skip only the
        // (different) currency of the original amount
        return convert(event, factory, baseCurrency)
                        .map(converted -> text + " (" //$NON-NLS-1$
                                        + Values.Money.formatAlwaysVisible(converted, amount.getCurrencyCode()) + ")") //$NON-NLS-1$
                        .orElse(text);
    }

    /**
     * Converts the amount of the event into the base currency at the payment
     * date (or the ex-date if the payment date is missing). For dates after
     * the last known exchange rate, the last rate is used.
     * <p/>
     * Returns an empty result if the event is already in the base currency or
     * if no exchange rate is available. The currency converter would convert
     * at 1:1 in the latter case, which would show a wrong amount.
     */
    public static Optional<Money> convert(DividendEvent event, ExchangeRateProviderFactory factory,
                    String baseCurrency)
    {
        var amount = event.getAmount();
        if (amount == null || factory == null || baseCurrency == null
                        || baseCurrency.equals(amount.getCurrencyCode()))
            return Optional.empty();

        LocalDate date = event.getPaymentDate() != null ? event.getPaymentDate() : event.getDate();
        if (date == null)
            return Optional.empty();

        if (!factory.hasTimeSeries(amount.getCurrencyCode(), baseCurrency))
            return Optional.empty();

        if (factory.getTimeSeries(amount.getCurrencyCode(), baseCurrency).lookupRate(date).isEmpty())
            return Optional.empty();

        return Optional.of(new CurrencyConverterImpl(factory, baseCurrency).convert(date, amount));
    }
}
