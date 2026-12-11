package name.abuchen.portfolio.datatransfer.csv;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.CoreMatchers.startsWith;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.MessageFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.json.simple.JSONObject;
import org.json.simple.JSONValue;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.datatransfer.Extractor.Item;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.money.Values;

@SuppressWarnings("nls")
public class CSVImporterTest
{
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void testBomIsStrippedBeforeHeader() throws IOException
    {
        File file = folder.newFile("bom.csv");
        // the column names follow the test locale, as in a real export
        Files.write(file.toPath(),
                        ("\uFEFF\"" + Messages.CSVColumn_Date + "\";\"" + Messages.CSVColumn_Value
                                        + "\"\n2024-01-01;10.00\n").getBytes(StandardCharsets.UTF_8));

        var importer = new CSVImporter(new Client(), file);
        importer.setDelimiter(';'); // the default follows the locale
        importer.processFile(true);

        // without removing the BOM, the quoted header keeps its quotes and
        // the first column is not mapped automatically
        assertThat(importer.getColumns().length, is(2));
        assertThat(importer.getColumns()[0].getField().getCode(), is(FieldCode.DATE));
        assertThat(importer.getColumns()[1].getField().getCode(), is(FieldCode.VALUE));
    }

    @Test
    public void testFailedReadIsNotImported() throws IOException
    {
        File file = folder.newFile("failed.csv");
        Files.write(file.toPath(), (header() + "\n2024-01-01;10.00\n").getBytes(StandardCharsets.UTF_8));

        var importer = new CSVImporter(new Client(), file);
        importer.setDelimiter(';'); // the default follows the locale
        importer.processFile(true);
        assertThat(importer.getReadError() == null, is(true));

        // the reread fails (unterminated quote) while the mapping is kept
        Files.write(file.toPath(), (header() + "\n\"2024-01-01;10.00\n").getBytes(StandardCharsets.UTF_8));
        importer.processFile(false);

        assertThat(importer.getReadError() != null, is(true));
        List<Exception> errors = new ArrayList<>();
        assertThat(importer.createItems(errors).isEmpty(), is(true));
        assertThat(errors.size(), is(1));

        // a file that cannot be opened anymore invalidates the rows as well
        File missing = folder.newFile("missing.csv");
        Files.write(missing.toPath(), (header() + "\n2024-01-01;10.00\n").getBytes(StandardCharsets.UTF_8));
        var other = new CSVImporter(new Client(), missing);
        other.setDelimiter(';');
        other.processFile(true);
        Files.delete(missing.toPath());
        try
        {
            other.processFile(false);
            fail("expected an IOException");
        }
        catch (IOException expected)
        {
            assertThat(other.getReadError() != null, is(true));
        }

        // a successful reread clears the error
        Files.write(file.toPath(), (header() + "\n2024-01-01;10.00\n").getBytes(StandardCharsets.UTF_8));
        importer.processFile(false);
        assertThat(importer.getReadError() == null, is(true));
    }

    @Test
    public void testTooManyColumnsAreRejected() throws IOException
    {
        StringBuilder row = new StringBuilder("2024-01-01;10.00");
        for (int ii = 0; ii < CSVImporter.MAX_COLUMNS; ii++)
            row.append(";x");

        File file = folder.newFile("many-columns.csv");
        Files.write(file.toPath(), (header() + "\n" + row + "\n").getBytes(StandardCharsets.UTF_8));

        var importer = new CSVImporter(new Client(), file);
        importer.setDelimiter(';'); // the default follows the locale
        importer.processFile(true);

        // the preview shows one table column per file column; a prepared row
        // with millions of delimiters would freeze the wizard
        assertThat(importer.getColumns().length, is(1));
        assertThat(importer.getColumns()[0].getLabel(), is(Messages.LabelError));
        assertThat(importer.getRawValues().size(), is(1));
    }

    @Test
    public void testErrorColumnsAreRebuiltAfterTheFileIsFixed() throws IOException
    {
        File file = folder.newFile("broken.csv");
        Files.write(file.toPath(), ("\"" + header() + "\n2024-01-01;10.00\n").getBytes(StandardCharsets.UTF_8));

        var importer = new CSVImporter(new Client(), file);
        importer.setDelimiter(';'); // the default follows the locale
        importer.processFile(true);
        assertThat(importer.getColumns().length, is(1));
        assertThat(importer.getColumns()[0].getLabel(), is(Messages.LabelError));

        // the file is repaired while the wizard is open; reading without
        // remap must not keep the error column
        Files.write(file.toPath(), (header() + "\n2024-01-01;10.00\n").getBytes(StandardCharsets.UTF_8));
        importer.processFile(false);

        assertThat(importer.getColumns().length, is(2));
        assertThat(importer.getColumns()[0].getField().getCode(), is(FieldCode.DATE));
        assertThat(importer.getColumns()[1].getField().getCode(), is(FieldCode.VALUE));
    }

    @Test
    public void testColumnsAreRebuiltWhenTheHeaderChanges() throws IOException
    {
        File file = folder.newFile("changed.csv");
        Files.write(file.toPath(), (header() + "\n2024-01-01;10.00\n").getBytes(StandardCharsets.UTF_8));

        var importer = new CSVImporter(new Client(), file);
        importer.setDelimiter(';'); // the default follows the locale
        importer.processFile(true);

        // a column is inserted in the file while the wizard is open; the new
        // values must not be read under the old mapping
        Files.write(file.toPath(),
                        (headerWithNote() + "\n2024-01-01;note;10.00\n").getBytes(StandardCharsets.UTF_8));
        importer.processFile(false);

        assertThat(importer.getColumns().length, is(3));
        assertThat(importer.getColumns()[2].getField().getCode(), is(FieldCode.VALUE));
    }

    @Test
    public void testBlankLinesKeepTheFileLineNumbers() throws IOException
    {
        File file = folder.newFile("blank.csv");
        Files.write(file.toPath(), (header() + "\n\n2024-01-01;abc\n").getBytes(StandardCharsets.UTF_8));

        var importer = new CSVImporter(new Client(), file);
        importer.setDelimiter(';'); // the default follows the locale
        importer.processFile(true);

        List<Exception> errors = new ArrayList<>();
        List<Item> items = importer.createItems(errors);

        assertThat(items.isEmpty(), is(true));
        assertThat(errors.size(), is(1));

        String prefix = linePrefix(3);
        assertThat(errors.get(0).getMessage(), startsWith(prefix));
    }

    @Test
    public void testSkipLinesDoesNotCountEmptyLines() throws IOException
    {
        // bank exports often have an empty line between the account details
        // and the header; saved configurations count the lines without it
        File file = folder.newFile("skip.csv");
        Files.write(file.toPath(), ("Account 123\nPeriod 2024\n\n" + header() + "\n2024-01-01;abc\n")
                        .getBytes(StandardCharsets.UTF_8));

        var importer = new CSVImporter(new Client(), file);
        importer.setDelimiter(';'); // the default follows the locale
        importer.setSkipLines(2);
        importer.processFile(true);

        assertThat(importer.getColumns().length, is(2));
        assertThat(importer.getColumns()[0].getField().getCode(), is(FieldCode.DATE));
        assertThat(importer.getColumns()[1].getField().getCode(), is(FieldCode.VALUE));
        assertThat(importer.getRawValues().size(), is(1));

        // the error names the line of the file
        List<Exception> errors = new ArrayList<>();
        importer.createItems(errors);
        assertThat(errors.size(), is(1));

        String prefix = linePrefix(5);
        assertThat(errors.get(0).getMessage(), startsWith(prefix));
    }

    @Test
    public void testLineNumbersCountLoneCarriageReturns() throws IOException
    {
        File file = folder.newFile("cr.csv");
        Files.write(file.toPath(), (header() + "\r\"2024-01-01\";\"a\rb\"\r").getBytes(StandardCharsets.UTF_8));

        var importer = new CSVImporter(new Client(), file);
        importer.setDelimiter(';'); // the default follows the locale
        importer.processFile(true);

        // the record starts on line 2 although its value spans two lines
        List<Exception> errors = new ArrayList<>();
        importer.createItems(errors);
        assertThat(errors.size(), is(1));
        assertThat(errors.get(0).getMessage(), startsWith(linePrefix(2)));
    }

    @Test
    public void testConfigurationReplacesTheErrorColumn() throws IOException, ParseException
    {
        File file = folder.newFile("error-then-config.csv");
        Files.write(file.toPath(), "\"broken\n".getBytes(StandardCharsets.UTF_8));

        var importer = new CSVImporter(new Client(), file);
        importer.setDelimiter(';'); // the default follows the locale
        importer.processFile(true);
        assertThat(importer.getColumns()[0].getLabel(), is(Messages.LabelError));

        // the file is repaired and a configuration with custom labels is
        // selected: its mapping must survive the next read
        Files.write(file.toPath(), "Booking day;Amount in EUR\n01.01.2024;10,00\n".getBytes(StandardCharsets.UTF_8));
        var config = new CSVConfig();
        config.fromJSON((JSONObject) JSONValue.parse("{\"label\":\"My bank\",\"target\":\"account-transaction\","
                        + "\"delimiter\":\";\",\"encoding\":\"UTF-8\",\"skipLines\":0,\"isFirstLineHeader\":true,"
                        + "\"columns\":[{\"label\":\"Booking day\",\"field\":\"date\",\"format\":\"dd.MM.yyyy\"},"
                        + "{\"label\":\"Amount\",\"field\":\"value\",\"format\":\"0.000,00\"}]}"));
        config.writeTo(importer);
        importer.processFile(false);

        assertThat(importer.getColumns()[0].getField().getCode(), is(FieldCode.DATE));
        assertThat(importer.getColumns()[1].getField().getCode(), is(FieldCode.VALUE));
    }

    @Test
    public void testConfigurationKeepsItsMappingIfTheHeaderDiffers() throws IOException, ParseException
    {
        File file = folder.newFile("config.csv");
        Files.write(file.toPath(), "Booking day;Amount in EUR\n01.01.2024;10,00\n".getBytes(StandardCharsets.UTF_8));

        var config = new CSVConfig();
        config.fromJSON((JSONObject) JSONValue.parse("{\"label\":\"My bank\",\"target\":\"account-transaction\","
                        + "\"delimiter\":\";\",\"encoding\":\"UTF-8\",\"skipLines\":0,\"isFirstLineHeader\":true,"
                        + "\"columns\":[{\"label\":\"Booking day\",\"field\":\"date\",\"format\":\"dd.MM.yyyy\"},"
                        + "{\"label\":\"Amount\",\"field\":\"value\",\"format\":\"0.000,00\"}]}"));

        var importer = new CSVImporter(new Client(), file);
        importer.setDelimiter(';'); // the default follows the locale
        importer.processFile(true);

        // the user selects the configuration; its labels differ slightly from
        // the header of the file, but the mapping must stay
        config.writeTo(importer);
        importer.processFile(false);

        assertThat(importer.getColumns()[0].getField().getCode(), is(FieldCode.DATE));
        assertThat(importer.getColumns()[1].getField().getCode(), is(FieldCode.VALUE));
    }

    @Test
    public void testDateFallbackKeepsTheOrderOfDayAndMonth() throws ParseException
    {
        CSVImporter.FieldFormat format = null;
        for (var f : new CSVImporter.DateField(FieldCode.DATE, "Date").getAvailableFieldFormats())
            if ("MM/dd/yyyy".equals(f.getCode()))
                format = f;

        assertThat(asDate(CSVImporter.DateField.parse("01/02/2024", format)), is("2024-01-02"));

        // not a valid MM/dd/yyyy date: an error, not a silent switch to
        // dd/MM/yyyy for this one line
        assertParseFails("13/01/2024", format);
    }

    @Test
    public void testMixedDateFormsInOneColumn() throws ParseException
    {
        var field = new CSVImporter.DateField(FieldCode.DATE, "Date");
        var format = field.guessFormat(null, "24.12.2024");

        // the format of the column is a proposal; other forms in the column
        // are read with the format that fits
        assertThat(asDate(CSVImporter.DateField.parse("24.12.2024", format)), is("2024-12-24"));
        assertThat(asDate(CSVImporter.DateField.parse("24.12.24", format)), is("2024-12-24"));
        assertThat(asDate(CSVImporter.DateField.parse("2024-12-24", format)), is("2024-12-24"));
        assertThat(asDate(CSVImporter.DateField.parse("1.1.24", format)), is("2024-01-01"));

        // invalid dates and trailing text are errors, not silent rollovers
        assertParseFails("31.02.2024", format);
        assertParseFails("01.01.2024abc", format);

        // a three digit year is not read as the year 24 or (Julian) 1000
        assertParseFails("01.01.024", format);
        assertParseFails("31.12.999", format);

        // the compact form needs all eight digits
        assertParseFails("2024111", format);
        assertThat(asDate(CSVImporter.DateField.parse("20240101", format)), is("2024-01-01"));
    }

    @Test
    public void testDateSamplesAreTrimmed() throws IOException, ParseException
    {
        File file = folder.newFile("trimmed-date.csv");
        Files.write(file.toPath(), (header() + "\n\"13/02/2024 \";1\n03/04/2024;2\n").getBytes(StandardCharsets.UTF_8));

        var importer = new CSVImporter(new Client(), file);
        importer.setDelimiter(';'); // the default follows the locale
        importer.processFile(true);

        // the trailing space must not discard the first sample: the day comes
        // first, so the second date is the 3rd of April
        assertThat(importer.getFirstNonEmptyValue(importer.getColumns()[0]), is("13/02/2024"));
        var format = importer.getColumns()[0].getFormat();
        assertThat(asDate(CSVImporter.DateField.parse("03/04/2024", format)), is("2024-04-03"));
    }

    @Test
    public void testInvalidFirstDateDoesNotSelectAnotherPattern() throws IOException, ParseException
    {
        File file = folder.newFile("first-date.csv");
        Files.write(file.toPath(), (header() + "\n31.02.2024;1\n24.12.2024;2\n").getBytes(StandardCharsets.UTF_8));

        var importer = new CSVImporter(new Client(), file);
        importer.setDelimiter(';'); // the default follows the locale
        importer.processFile(true);

        // the format is guessed from the first valid date; the invalid first
        // date stays an error, the valid dates of the column are imported
        var format = importer.getColumns()[0].getFormat();
        assertParseFails("31.02.2024", format);
        assertThat(asDate(CSVImporter.DateField.parse("24.12.2024", format)), is("2024-12-24"));
    }

    @Test
    public void testConfigurationWithoutTypeFormatReadsEnumIdentifiers() throws IOException, ParseException
    {
        File file = folder.newFile("type.csv");
        Files.write(file.toPath(), "Date;Type;Value\n2024-01-01;FEES_REFUND;10.00\n".getBytes(StandardCharsets.UTF_8));

        var config = new CSVConfig();
        config.fromJSON((JSONObject) JSONValue.parse("{\"label\":\"Types\",\"target\":\"account-transaction\","
                        + "\"delimiter\":\";\",\"encoding\":\"UTF-8\",\"skipLines\":0,\"isFirstLineHeader\":true,"
                        + "\"columns\":[{\"label\":\"Date\",\"field\":\"date\",\"format\":\"yyyy-MM-dd\"},"
                        + "{\"label\":\"Type\",\"field\":\"type\"},"
                        + "{\"label\":\"Value\",\"field\":\"value\",\"format\":\"0,000.00\"}]}"));

        var importer = new CSVImporter(new Client(), file);
        config.writeTo(importer);
        importer.processFile(false);

        List<Exception> errors = new ArrayList<>();
        var items = importer.createItems(errors);

        assertThat(errors.toString(), errors.isEmpty(), is(true));
        assertThat(items.size(), is(1));
        assertThat(((AccountTransaction) items.get(0).getSubject()).getType(), is(AccountTransaction.Type.FEES_REFUND));
    }

    @Test
    public void testUnknownCurrencyIsRejected() throws ParseException
    {
        var client = new Client();
        var extractor = new CSVAccountTransactionExtractor(client);
        var field2column = CSVExtractorTestUtil.buildField2Column(extractor,
                        new String[] { "date", "value", "currency" });

        // a code in lower case is resolved
        assertThat(
                        extractor.getCurrencyCode(FieldCode.CURRENCY,
                                        new String[] { "2024-01-01", "10.00", "usd" }, field2column),
                        is("USD"));

        try
        {
            extractor.getCurrencyCode(FieldCode.CURRENCY, new String[] { "2024-01-01", "10.00", "usdollar" },
                            field2column);
            fail("expected a parse error");
        }
        catch (ParseException e)
        {
            assertThat(e.getMessage(), containsString("usdollar"));
        }

        // symbols are ambiguous ("\u00a3" is also the symbol of FKP)
        for (String symbol : new String[] { "\u00a3", "$", "kr" })
        {
            try
            {
                extractor.getCurrencyCode(FieldCode.CURRENCY, new String[] { "2024-01-01", "10.00", symbol },
                                field2column);
                fail("expected a parse error for " + symbol);
            }
            catch (ParseException e)
            {
                assertThat(e.getMessage(), containsString(symbol));
            }
        }
    }

    @Test
    public void testPortfolioUsesOneCurrencyForSecurityAndValue()
    {
        var client = new Client();
        var extractor = new CSVPortfolioExtractor(client);
        var field2column = CSVExtractorTestUtil.buildField2Column(extractor,
                        new String[] { "isin", "value", "currency", "shares" });

        // a currency code in lower case is used for the new security and the
        // valuation alike; otherwise the currency check rejects the purchase
        List<Exception> errors = new ArrayList<>();
        List<Item> items = extractor.extract(0,
                        List.<String[]>of(new String[] { "US0378331005", "100.00", "usd", "1" }), field2column,
                        errors);

        assertThat(errors.toString(), errors.isEmpty(), is(true));
        var entry = (name.abuchen.portfolio.model.BuySellEntry) items.stream()
                        .filter(i -> i.getSubject() instanceof name.abuchen.portfolio.model.BuySellEntry).findFirst()
                        .orElseThrow().getSubject();
        assertThat(entry.getPortfolioTransaction().getSecurity().getCurrencyCode(), is("USD"));
        assertThat(entry.getPortfolioTransaction().getCurrencyCode(), is("USD"));
    }

    @Test
    public void testValueOutsideTheLongRangeIsAnError() throws ParseException
    {
        var client = new Client();
        var extractor = new CSVAccountTransactionExtractor(client);
        var field2column = CSVExtractorTestUtil.buildField2Column(extractor, new String[] { "date", "value" });

        try
        {
            extractor.getValue(FieldCode.VALUE, new String[] { "2024-01-01", "1E400" }, field2column, Values.Amount);
            fail("expected a parse error");
        }
        catch (ParseException e)
        {
            assertThat(e.getMessage(), containsString("1E400"));
        }

        // finite values that only exceed the range after scaling; the second
        // one scales to exactly 2^63
        for (String value : new String[] { "1E30", "-1E30", "92233720368547758.08", "-92233720368547758.08" })
        {
            try
            {
                extractor.getValue(FieldCode.VALUE, new String[] { "2024-01-01", value }, field2column,
                                Values.Amount);
                fail("expected a parse error for " + value);
            }
            catch (ParseException e)
            {
                assertThat(e.getMessage(), containsString(value));
            }
        }

        assertThat(extractor.getValue(FieldCode.VALUE, new String[] { "2024-01-01", "123.45" }, field2column,
                        Values.Amount), is(12345L));
    }

    @Test
    public void testColumnWithoutFormatGetsAGuessedOne() throws IOException
    {
        File file = folder.newFile("columns.csv");
        Files.write(file.toPath(), (header() + "\n2024-01-01;10.00\n").getBytes(StandardCharsets.UTF_8));

        var importer = new CSVImporter(new Client(), file);
        importer.setDelimiter(';'); // the default follows the locale
        importer.processFile(true);
        assertThat(importer.getColumns()[0].getField(), notNullValue());
        importer.getColumns()[0].setFormat(null);

        // a configuration without "format" values must not leave the columns
        // without a format; the preview job fails on a null format otherwise
        CSVConfig config = new CSVConfig();
        config.readFrom(importer);
        config.writeTo(importer);

        assertThat(importer.getColumns()[0].getField(), notNullValue());
        assertThat(importer.getColumns()[0].getFormat(), notNullValue());
        assertThat(importer.getColumns()[1].getFormat(), notNullValue());
    }

    @Test(timeout = 10_000)
    public void testEnumMapPatternMatchingIsBounded() throws ParseException
    {
        var format = new CSVImporter.EnumMapFormat<AccountTransaction.Type>(AccountTransaction.Type.class);
        format.map().put(AccountTransaction.Type.SELL, "(a{1,9}){1,99}$");

        // a prepared pattern explodes on some inputs; matching is aborted and
        // the value stays unmapped instead of freezing the import
        try
        {
            format.parseObject("a".repeat(60) + "b");
            fail("expected no enum for the prepared pattern");
        }
        catch (ParseException e)
        {
            // expected
        }

        // the regular mapping still works (the labels follow the test locale)
        String buyLabel = format.map().get(AccountTransaction.Type.BUY);
        assertThat(format.parseObject(buyLabel), is(AccountTransaction.Type.BUY));
    }

    @Test
    public void testEnumMapPatternsFollowMapChanges() throws ParseException
    {
        var format = new CSVImporter.EnumMapFormat<AccountTransaction.Type>(AccountTransaction.Type.class);

        // build the compiled patterns (no exact match, the pattern is used)
        format.map().put(AccountTransaction.Type.SELL, "X|Y");
        assertThat(format.parseObject("X"), is(AccountTransaction.Type.SELL));

        // the mapping editor can change the map in place; the patterns of the
        // changed value must be used afterwards
        format.map().put(AccountTransaction.Type.SELL, "P|Q");
        assertThat(format.parseObject("P"), is(AccountTransaction.Type.SELL));

        try
        {
            format.parseObject("X");
            fail("expected the old pattern to be gone");
        }
        catch (ParseException e)
        {
            // expected
        }
    }

    @Test
    public void testLongPatternValuesAreNotUsedAsRegex() throws ParseException
    {
        var format = new CSVImporter.EnumMapFormat<AccountTransaction.Type>(AccountTransaction.Type.class);

        // longer than the pattern limit: exact match only, not as pattern
        String sellLabel = "a" + "b".repeat(255) + "{1,2}";
        format.map().put(AccountTransaction.Type.SELL, sellLabel);

        try
        {
            // matches the value as a regex, but must not be used as one
            format.parseObject("a" + "b".repeat(255));
            fail("expected no enum for the long value");
        }
        catch (ParseException e)
        {
            // expected
        }

        assertThat(format.parseObject(sellLabel), is(AccountTransaction.Type.SELL));
    }

    /**
     * Returns the text of the error message up to the message itself, which
     * includes the line number, independent of the punctuation of the bundle.
     */
    private static String linePrefix(int line)
    {
        String marker = "\u0000";
        String formatted = MessageFormat.format(Messages.CSVLineXwithMsgY, line, marker, "");
        String prefix = formatted.substring(0, formatted.indexOf(marker));
        assertThat(prefix, containsString(String.valueOf(line)));
        return prefix;
    }

    // the column names follow the test locale, as in a real export
    private static String header()
    {
        return Messages.CSVColumn_Date + ";" + Messages.CSVColumn_Value;
    }

    private static String headerWithNote()
    {
        return Messages.CSVColumn_Date + ";" + Messages.CSVColumn_Note + ";" + Messages.CSVColumn_Value;
    }

    private static String asDate(Date date)
    {
        return new SimpleDateFormat("yyyy-MM-dd").format(date);
    }

    private static void assertParseFails(String value, CSVImporter.FieldFormat format)
    {
        try
        {
            CSVImporter.DateField.parse(value, format);
            fail("expected a parse error for " + value);
        }
        catch (ParseException e)
        {
            // expected
        }
    }
}