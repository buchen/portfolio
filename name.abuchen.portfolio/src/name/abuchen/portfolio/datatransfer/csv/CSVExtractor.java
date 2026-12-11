package name.abuchen.portfolio.datatransfer.csv;

import java.math.BigDecimal;
import java.text.MessageFormat;
import java.text.ParseException;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.datatransfer.Extractor;
import name.abuchen.portfolio.datatransfer.SecurityCache;
import name.abuchen.portfolio.datatransfer.csv.CSVImporter.Column;
import name.abuchen.portfolio.datatransfer.csv.CSVImporter.Field;
import name.abuchen.portfolio.datatransfer.csv.CSVImporter.FieldFormat;
import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.util.Isin;
import name.abuchen.portfolio.util.TextUtil;

public abstract class CSVExtractor implements Extractor
{
    public abstract List<Field> getFields();

    public Field getField(String code)
    {
        return getFields().stream().filter(f -> f.getCode().equals(code)).findFirst().orElse(null);
    }

    public abstract List<Item> extract(int skipLines, List<String[]> rawValues, Map<String, Column> field2column,
                    List<Exception> errors);

    public abstract String getCode();

    @Override
    public List<Item> extract(SecurityCache securityCache, Extractor.InputFile file, List<Exception> errors)
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Extracts the items with the line of the file for each entry of the raw
     * values, so that error messages name the line of the file even if empty
     * lines were skipped.
     */
    public List<Item> extract(List<Integer> lineNumbers, List<String[]> rawValues, Map<String, Column> field2column,
                    List<Exception> errors)
    {
        int skipLines = lineNumbers.isEmpty() ? 0 : lineNumbers.get(0) - 1;
        return extract(skipLines, rawValues, field2column, errors);
    }

    protected final String getText(String name, String[] rawValues, Map<String, Column> field2column)
    {
        var column = field2column.get(name);
        if (column == null)
            return null;

        int columnIndex = column.getColumnIndex();

        if (columnIndex < 0 || columnIndex >= rawValues.length)
            return null;

        String value = rawValues[columnIndex];
        return value != null && value.trim().isEmpty() ? null : value;
    }

    protected final String getISIN(String name, String[] rawValues, Map<String, Column> field2column)
    {
        var column = field2column.get(name);
        if (column == null)
            return null;

        int columnIndex = column.getColumnIndex();

        if (columnIndex < 0 || columnIndex >= rawValues.length)
            return null;

        String value = rawValues[columnIndex];
        if (value == null)
            return null;

        value = value.trim().toUpperCase(Locale.ROOT);

        var pattern = Pattern.compile("\\b(" + Isin.PATTERN + ")\\b"); //$NON-NLS-1$ //$NON-NLS-2$
        var matcher = pattern.matcher(value);
        if (matcher.find())
            value = matcher.group(1);

        return value.isEmpty() ? null : value;
    }

    protected final Long getAmount(String name, String[] rawValues, Map<String, Column> field2column)
                    throws ParseException
    {
        return getValue(name, rawValues, field2column, Values.Amount);
    }

    protected final Long getQuote(String name, String[] rawValues, Map<String, Column> field2column)
                    throws ParseException
    {
        return getValue(name, rawValues, field2column, Values.Quote);
    }

    protected final Long getValue(String name, String[] rawValues, Map<String, Column> field2column,
                    Values<Long> values) throws ParseException
    {
        var value = getText(name, rawValues, field2column);
        if (value == null)
            return null;

        Number num = parseNumber(name, rawValues, field2column, value);

        double scaled = num.doubleValue() * values.factor();
        // "1E30" parses fine but saturates the amount otherwise
        // 0x1p63 is Long.MAX_VALUE + 1 and the smallest double out of range
        if (Math.abs(scaled) >= 0x1p63)
            throw parseError(name, rawValues, field2column, value);

        return Long.valueOf(Math.round(scaled));
    }

    /**
     * Parses a value with the format of its column. A missing format or a
     * value the format does not read completely is a line error, not a
     * silent zero or a null pointer in the preview job.
     */
    private Number parseNumber(String name, String[] rawValues, Map<String, Column> field2column, String value)
                    throws ParseException
    {
        var column = field2column.get(name);
        var format = column == null ? null : column.getFormat();

        Object num;
        try
        {
            num = format == null || format.getFormat() == null ? null : format.getFormat().parseObject(value);
        }
        catch (ParseException e)
        {
            num = null;
        }

        if (!(num instanceof Number number) || !Double.isFinite(number.doubleValue()))
            throw parseError(name, rawValues, field2column, value);

        return number;
    }

    private ParseException parseError(String name, String[] rawValues, Map<String, Column> field2column, String value)
    {
        var column = field2column.get(name);
        var format = column == null ? null : column.getFormat();
        String pattern = format == null ? "" : String.valueOf(format.toPattern()); //$NON-NLS-1$

        return new ParseException(
                        MessageFormat.format(Messages.MsgErrorParseErrorWithGivenPattern, value, pattern), 0);
    }

    protected final LocalDateTime getDate(String dateColumn, String timeColumn, String[] rawValues,
                    Map<String, Column> field2column) throws ParseException
    {
        var dateValue = getText(dateColumn, rawValues, field2column);
        if (dateValue == null)
            return null;

        // the date is parsed completely; not every extractor trims the row
        // (historical quotes), padding is no part of the date
        dateValue = TextUtil.trim(dateValue);

        var column = field2column.get(dateColumn);
        var format = column == null ? null : column.getFormat();

        LocalDateTime result;
        try
        {
            Date date = CSVImporter.DateField.parse(dateValue, format);
            result = LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
        }
        catch (ParseException e)
        {
            // Improve error message by adding context
            throw new ParseException(
                            MessageFormat.format(Messages.MsgErrorParseErrorWithGivenPattern, dateValue,
                                            format == null ? "" : String.valueOf(format.toPattern())), //$NON-NLS-1$
                            e.getErrorOffset());
        }

        if (timeColumn == null)
            return result;

        var timeValue = getText(timeColumn, rawValues, field2column);
        if (timeValue != null)
        {
            String[] timeToks = timeValue.split(":"); //$NON-NLS-1$
            if (timeToks.length > 1)
            {
                try
                {
                    int hour = Integer.parseInt(timeToks[0]);
                    int minute = Integer.parseInt(timeToks[1]);

                    result = result.withHour(hour).withMinute(minute);
                }
                catch (NumberFormatException | DateTimeException ignore)
                {
                    // ignore time, just use the date - not parseable
                }
            }
        }

        return result;
    }

    protected final BigDecimal getBigDecimal(String name, String[] rawValues, Map<String, Column> field2column)
                    throws ParseException
    {
        var value = getText(name, rawValues, field2column);
        if (value == null)
            return null;

        return BigDecimal.valueOf(parseNumber(name, rawValues, field2column, value).doubleValue());
    }

    protected final Long getShares(String name, String[] rawValues, Map<String, Column> field2column)
                    throws ParseException
    {
        var value = getValue(name, rawValues, field2column, Values.Share);
        if (value == null)
            return null;
        return Math.abs(value);
    }

    @SuppressWarnings("unchecked")
    protected final <E extends Enum<E>> E getEnum(String name, Class<E> type, String[] rawValues,
                    Map<String, Column> field2column) throws ParseException
    {
        var value = getText(name, rawValues, field2column);
        if (value == null)
            return null;
        FieldFormat ff = field2column.get(name).getFormat();

        try
        {
            if (ff != null && ff.getFormat() != null)
                return (E) ff.getFormat().parseObject(value);
            else
                return Enum.valueOf(type, value);
        }
        catch (ParseException e)
        {
            // Improve error message by adding context
            throw new ParseException(MessageFormat.format(Messages.MsgErrorParseErrorWithGivenPattern, value,
                            field2column.get(name).getFormat().toPattern()), e.getErrorOffset());
        }
    }

    protected final Account getAccount(Client client, String[] rawValues, Map<String, Column> field2column)
    {
        return getAccount(client, rawValues, field2column, false);
    }

    protected final Account getAccount(Client client, String[] rawValues, Map<String, Column> field2column,
                    boolean use2nd)
    {
        var type = use2nd ? FieldCode.ACCOUNT_2ND : FieldCode.ACCOUNT;
        var accountName = getText(type, rawValues, field2column);

        if (accountName != null && !accountName.isEmpty())
        {
            return client.getAccounts().stream().filter(x -> x.getName().equals(accountName)).findFirst()
                            .orElse(null);
        }
        return null;
    }

    protected final Portfolio getPortfolio(Client client, String[] rawValues, Map<String, Column> field2column)
    {
        return getPortfolio(client, rawValues, field2column, false);
    }

    protected final Portfolio getPortfolio(Client client, String[] rawValues, Map<String, Column> field2column,
                    boolean use2nd)
    {
        var type = use2nd ? FieldCode.PORTFOLIO_2ND : FieldCode.PORTFOLIO;
        var portfolioName = getText(type, rawValues, field2column);

        if (portfolioName != null && !portfolioName.isEmpty())
        {
            return client.getPortfolios().stream().filter(x -> x.getName().equals(portfolioName)).findFirst()
                            .orElse(null);
        }
        return null;
    }
}
