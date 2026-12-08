package name.abuchen.portfolio.datatransfer.csv.exporter;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import org.junit.Test;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.datatransfer.Extractor.Item;
import name.abuchen.portfolio.datatransfer.Extractor.SecurityUpdateItem;
import name.abuchen.portfolio.datatransfer.Extractor.TransactionItem;
import name.abuchen.portfolio.datatransfer.csv.CSVImporter;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.AttributeType;
import name.abuchen.portfolio.model.AttributeType.PercentConverter;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.money.CurrencyUnit;
import name.abuchen.portfolio.util.TextUtil;

@SuppressWarnings("nls")
public class CSVExporterTest
{
    @Test
    public void testAttributeRoundTrip() throws Exception
    {
        var client = new Client();
        var ter = new AttributeType("ter2");
        ter.setName("TER2");
        ter.setColumnLabel("TER2");
        ter.setTarget(Security.class);
        ter.setType(Double.class);
        ter.setConverter(PercentConverter.class);
        client.getSettings().addAttributeType(ter);

        var security = new Security("SAP SE", CurrencyUnit.EUR);
        security.setIsin("DE0007164600");
        security.getAttributes().put(ter, 0.125d); // 12.5 %
        client.addSecurity(security);

        var file = File.createTempFile("export", ".csv");
        file.deleteOnExit();
        new CSVExporter().exportSecurityMasterData(client, file, client.getSecurities());

        // re-import: values identical -> no update items
        var importer = new CSVImporter(client, file);
        importer.setEncoding(StandardCharsets.UTF_8);
        importer.setExtractor(importer.getExtractorByCode("investment-vehicle").orElseThrow());
        importer.processFile(true); // remap columns to fields
        var errors = new ArrayList<Exception>();
        List<Item> results = importer.createItems(errors);

        assertThat(errors, empty());
        assertThat(results.stream().filter(SecurityUpdateItem.class::isInstance).count(), is(0L));

        // now change the TER value in the file and re-import -> one update
        // (derive the exact old/new tokens from the converter itself rather than
        // hard-coding "12.5"/"20" -- PercentConverter formatting is locale-dependent,
        // e.g. "12,50%" under a locale using a comma decimal separator)
        var oldToken = ter.getConverter().toString(0.125d);
        var newToken = ter.getConverter().toString(0.20d);
        var text = Files.readString(file.toPath()).replace(oldToken, newToken);
        Files.writeString(file.toPath(), text);

        var importer2 = new CSVImporter(client, file);
        importer2.setEncoding(StandardCharsets.UTF_8);
        importer2.setExtractor(importer2.getExtractorByCode("investment-vehicle").orElseThrow());
        importer2.processFile(true); // remap columns to fields
        var errors2 = new ArrayList<Exception>();
        List<Item> results2 = importer2.createItems(errors2);

        assertThat(errors2, empty());
        assertThat(results2.stream().filter(SecurityUpdateItem.class::isInstance).count(), is(1L));
    }

    @Test
    public void testExportsExDateForAccountTransactions() throws Exception
    {
        var transaction = new AccountTransaction();
        transaction.setType(AccountTransaction.Type.DIVIDENDS);
        transaction.setDateTime(LocalDateTime.parse("2026-04-01T00:00"));
        transaction.setExDate(LocalDateTime.parse("2026-03-30T00:00"));
        transaction.setAmount(123_45);
        transaction.setCurrencyCode("EUR");

        var file = Files.createTempFile("csv-exporter-", ".csv");

        try
        {
            new CSVExporter().exportTransactions(file.toFile(), new ArrayList<>(List.of(transaction)));

            var lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            assertThat(lines.size(), is(2));

            var separator = Pattern.quote(String.valueOf(TextUtil.getListSeparatorChar()));
            var header = lines.get(0).split(separator, -1);
            var row = lines.get(1).split(separator, -1);

            var exDateColumn = IntStream.range(0, header.length)
                            .filter(i -> Messages.CSVColumn_ExDate.equals(header[i])).findFirst().orElseThrow();
            assertThat(row[exDateColumn], is("2026-03-30T00:00"));
        }
        finally
        {
            Files.deleteIfExists(file);
        }
    }

    @Test
    public void testExDateRoundTrip() throws Exception
    {
        var transaction = new AccountTransaction();
        transaction.setType(AccountTransaction.Type.DIVIDENDS);
        transaction.setDateTime(LocalDateTime.parse("2026-04-01T00:00"));
        transaction.setExDate(LocalDateTime.parse("2026-03-30T00:00"));
        transaction.setAmount(123_45);
        transaction.setCurrencyCode("EUR");
        var security = new Security("SAP SE", CurrencyUnit.EUR);
        security.setIsin("DE0007164600");
        transaction.setSecurity(security);

        Path file = Files.createTempFile("csv-exporter-", ".csv");

        try
        {
            new CSVExporter().exportTransactions(file.toFile(), new ArrayList<>(List.of(transaction)));

            var client = new Client();
            var importer = new CSVImporter(client, file.toFile());
            importer.setEncoding(StandardCharsets.UTF_8);
            importer.setExtractor(importer.getExtractorByCode("account-transaction").orElseThrow());
            importer.processFile(true);
            var errors = new ArrayList<Exception>();
            var results = importer.createItems(errors);

            assertThat(errors, empty());
            var importedTransaction = results.stream().filter(TransactionItem.class::isInstance)
                            .map(TransactionItem.class::cast)
                            .map(item -> (AccountTransaction) item.getSubject()).findFirst().orElseThrow();
            assertThat(importedTransaction.getExDate(), is(LocalDateTime.parse("2026-03-30T00:00")));
        }
        finally
        {
            Files.deleteIfExists(file);
        }
    }

    @Test
    public void testLeavesExDateEmptyForPortfolioTransactions() throws Exception
    {
        var transaction = new PortfolioTransaction();
        transaction.setType(PortfolioTransaction.Type.BUY);
        transaction.setDateTime(LocalDateTime.parse("2026-04-01T00:00"));
        transaction.setAmount(123_45);
        transaction.setCurrencyCode("EUR");

        Path file = Files.createTempFile("csv-exporter-", ".csv");

        try
        {
            new CSVExporter().exportTransactions(file.toFile(), new ArrayList<>(List.of(transaction)));

            var lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            assertThat(lines.size(), is(2));

            var separator = Pattern.quote(String.valueOf(TextUtil.getListSeparatorChar()));
            var header = lines.get(0).split(separator, -1);
            var row = lines.get(1).split(separator, -1);

            var exDateColumn = IntStream.range(0, header.length)
                            .filter(i -> Messages.CSVColumn_ExDate.equals(header[i])).findFirst().orElseThrow();
            assertThat(row[exDateColumn], is(""));
        }
        finally
        {
            Files.deleteIfExists(file);
        }
    }
}
