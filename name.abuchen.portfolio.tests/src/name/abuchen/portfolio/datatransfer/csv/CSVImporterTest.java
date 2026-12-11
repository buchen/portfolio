package name.abuchen.portfolio.datatransfer.csv;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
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
}