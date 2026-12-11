package name.abuchen.portfolio.datatransfer.csv;

import static name.abuchen.portfolio.util.TextUtil.trim;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.MessageFormat;
import java.text.ParseException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.IntUnaryOperator;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.datatransfer.Extractor;
import name.abuchen.portfolio.datatransfer.SecurityCache;
import name.abuchen.portfolio.datatransfer.csv.CSVImporter.Column;
import name.abuchen.portfolio.datatransfer.csv.CSVImporter.Field;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.SecurityPrice;
import name.abuchen.portfolio.model.Transaction;
import name.abuchen.portfolio.model.Transaction.Unit;
import name.abuchen.portfolio.money.CurrencyUnit;
import name.abuchen.portfolio.money.Money;

/* package */ abstract class BaseCSVExtractor extends CSVExtractor
{
    private Client client;
    private SecurityCache securityCache;
    private String label;
    private List<Field> fields;

    /* package */ BaseCSVExtractor(Client client, String label)
    {
        this.client = client;
        this.label = label;
        this.fields = new ArrayList<>();
    }

    @Override
    public final String getLabel()
    {
        return label;
    }

    @Override
    public final List<Field> getFields()
    {
        return fields;
    }

    @Override
    public final String toString()
    {
        return label;
    }

    public Client getClient()
    {
        return client;
    }

    protected boolean wasSecurityCreated(Security security)
    {
        return securityCache.wasCreated(security);
    }

    @Override
    public List<Item> extract(int skipLines, List<String[]> rawValues, Map<String, Column> field2column,
                    List<Exception> errors)
    {
        return extract(index -> 1 + skipLines + index, rawValues, field2column, errors); // +1 because of end user
    }

    @Override
    public List<Item> extract(List<Integer> lineNumbers, List<String[]> rawValues, Map<String, Column> field2column,
                    List<Exception> errors)
    {
        return extract(index -> index < lineNumbers.size() ? lineNumbers.get(index) : index + 1, rawValues,
                        field2column, errors);
    }

    /**
     * Called before the rows of a file are extracted.
     */
    protected void beforeExtract()
    {
    }

    private List<Item> extract(IntUnaryOperator lineOf, List<String[]> rawValues, Map<String, Column> field2column,
                    List<Exception> errors)
    {
        beforeExtract();

        // careful: the security cache makes the extractor stateful because
        // securities extracted during a previous run will not be created again
        securityCache = new SecurityCache(client);

        List<Item> result = new ArrayList<>();
        for (int index = 0; index < rawValues.size(); index++)
        {
            String[] trimmed = trim(rawValues.get(index));
            int lineNo = lineOf.applyAsInt(index);

            try
            {
                extract(result, trimmed, field2column);
            }
            catch (ParseException | UnsupportedOperationException | IllegalArgumentException e)
            {
                errors.add(new IOException(MessageFormat.format(Messages.CSVLineXwithMsgY, lineNo, e.getMessage(),
                                Arrays.toString(trimmed)), e));
            }
        }

        Map<Extractor, List<Item>> itemsByExtractor = new HashMap<>();
        itemsByExtractor.put(this, result);
        securityCache.addMissingSecurityItems(itemsByExtractor);

        securityCache = null;

        return result;
    }

    /* package */ abstract void extract(List<Item> items, String[] rawValues, Map<String, Column> field2column)
                    throws ParseException;

    protected Security getSecurity(String[] rawValues, Map<String, Column> field2column,
                    Consumer<Security> onSecurityCreated)
    {
        Security security = null;

        String isin = getISIN(FieldCode.ISIN, rawValues, field2column);
        String tickerSymbol = getText(FieldCode.TICKER, rawValues, field2column);
        String wkn = getText(FieldCode.WKN, rawValues, field2column);
        String name = getText(FieldCode.NAME, rawValues, field2column);

        if (isin != null || tickerSymbol != null || wkn != null || name != null)
        {
            name = constructName(isin, tickerSymbol, wkn, name);
            security = securityCache.lookup(isin, tickerSymbol, wkn, name, () -> {
                Security s = new Security(null, client.getBaseCurrency());

                onSecurityCreated.accept(s);

                return s;
            });
        }

        return security;
    }

    private String constructName(String isin, String tickerSymbol, String wkn, String name)
    {
        if (name != null && !name.isEmpty())
        {
            return name;
        }
        else
        {
            String key = isin != null ? isin : tickerSymbol != null ? tickerSymbol : wkn;
            return MessageFormat.format(Messages.CSVImportedSecurityLabel, key);
        }
    }

    protected String getCurrencyCode(String name, String[] rawValues, Map<String, Column> field2column)
                    throws ParseException
    {
        String value = getText(name, rawValues, field2column);
        if (value == null)
            return client.getBaseCurrency();

        String trimmed = value.trim();

        CurrencyUnit unit = CurrencyUnit.getInstance(trimmed);
        if (unit == null)
            unit = CurrencyUnit.getInstance(trimmed.toUpperCase(Locale.ROOT));

        // an unknown currency must not book silently into the base currency.
        // Symbols are not resolved: they are ambiguous ("$", "kr", "£" is
        // also used for FKP)
        if (unit == null)
            throw new ParseException(MessageFormat.format(Messages.CSVImportUnknownCurrency, trimmed), 0);

        return unit.getCurrencyCode();
    }

    protected Money getMoney(String[] rawValues, Map<String, Column> field2column) throws ParseException
    {
        return getMoney(FieldCode.VALUE, FieldCode.CURRENCY, rawValues, field2column);
    }

    protected Money getMoney(String value, String currency, String[] rawValues, Map<String, Column> field2column)
                    throws ParseException
    {
        Long amount = getAmount(value, rawValues, field2column);
        if (amount == null)
            throw new ParseException(MessageFormat.format(Messages.CSVImportMissingField, Messages.CSVColumn_Value), 0);
        String currencyCode = getCurrencyCode(currency, rawValues, field2column);
        return Money.of(currencyCode, amount);
    }

    protected Optional<SecurityPrice> getSecurityPrice(String dateField, String[] rawValues,
                    Map<String, Column> field2column) throws ParseException
    {
        Long amount = getQuote(FieldCode.QUOTE, rawValues, field2column);
        if (amount == null)
            return Optional.empty();

        LocalDateTime date = getDate(dateField, null, rawValues, field2column);
        if (date == null)
            date = LocalDate.now().atStartOfDay();

        return Optional.of(new SecurityPrice(date.toLocalDate(), Math.abs(amount)));
    }

    protected Optional<Unit> extractGrossAmount(String[] rawValues, Map<String, Column> field2column, Money amount)
                    throws ParseException
    {
        Long grossAmount = getAmount(FieldCode.GROSS, rawValues, field2column);
        String currencyCode = getCurrencyCode(FieldCode.CURRENCY_GROSS, rawValues, field2column);
        BigDecimal exchangeRate = getBigDecimal(FieldCode.EXCHANGE_RATE, rawValues, field2column);

        // if no currency code is given, let's assume the gross amount is in the
        // same currency as the transaction itself. Either way, if the gross
        // amount currency equals the transaction currency, no unit is created
        if (currencyCode == null || amount.getCurrencyCode().equals(currencyCode))
            return Optional.empty();

        // if no gross amount is given at all, no unit
        if (grossAmount == null || grossAmount.longValue() == 0)
            return Optional.empty();

        if (exchangeRate == null || exchangeRate.compareTo(BigDecimal.ZERO) == 0)
        {
            // if no exchange rate is available, try to calculate given the
            // amount

            var forex = Money.of(currencyCode, Math.abs(grossAmount.longValue()));
            var converted = Money.of(amount.getCurrencyCode(), amount.getAmount());
            var calcluatedRate = BigDecimal.valueOf((double)amount.getAmount() / forex.getAmount());

            return Optional.of(new Unit(Unit.Type.GROSS_VALUE, converted, forex, calcluatedRate));
        }
        else
        {
            // create the unit out of given amount, currency, and exchange rate

            Money forex = Money.of(currencyCode, Math.abs(grossAmount.longValue()));
            BigDecimal grossAmountConverted = exchangeRate.multiply(BigDecimal.valueOf(grossAmount));
            Money converted = Money.of(amount.getCurrencyCode(), Math.round(grossAmountConverted.doubleValue()));

            return Optional.of(new Unit(Unit.Type.GROSS_VALUE, converted, forex, exchangeRate));
        }
    }

    protected void createGrossValueIfNecessary(String[] rawValues, Map<String, Column> field2column,
                    Transaction transaction) throws ParseException
    {
        var securityCurrency = transaction.getSecurity().getCurrencyCode();
        if (securityCurrency == null || securityCurrency.equals(transaction.getCurrencyCode()))
            return;

        var exchangeRate = getBigDecimal(FieldCode.EXCHANGE_RATE, rawValues, field2column);
        if (exchangeRate != null && exchangeRate.compareTo(BigDecimal.ZERO) != 0)
        {
            var grossValue = transaction.getGrossValue();
            var forex = Money.of(transaction.getSecurity().getCurrencyCode(), Math
                            .round(exchangeRate.multiply(BigDecimal.valueOf(grossValue.getAmount())).doubleValue()));
            exchangeRate = BigDecimal.ONE.divide(exchangeRate, 10, RoundingMode.HALF_DOWN);
            transaction.addUnit(new Unit(Unit.Type.GROSS_VALUE, grossValue, forex, exchangeRate));
        }
    }
}
