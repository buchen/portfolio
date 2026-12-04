package name.abuchen.portfolio.datatransfer.csv;

import static name.abuchen.portfolio.datatransfer.csv.CSVExtractorTestUtil.buildField2Column;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.collection.IsEmptyCollection.empty;

import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.JSONValue;
import org.json.simple.parser.ParseException;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.BuySellEntry;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.Transaction.Unit;
import name.abuchen.portfolio.money.Money;

@SuppressWarnings("nls")
public class ScalableCapitalCSVImportTest
{
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void testImportWithBuiltInTemplate() throws Exception
    {
        var file = folder.newFile("transactions.csv");
        Files.writeString(file.toPath(), """
                        date;time;status;reference;description;assetType;type;isin;shares;price;amount;fee;tax;currency
                        2026-01-02;10:00:00;Executed;1;SAP SE;Security;Buy;DE0007164600;1;100;-100;0,99;;EUR
                        2026-01-03;10:00:00;Executed;2;SAP SE;Security;Sell;DE0007164600;1;120;120;0,99;5,25;EUR
                        2026-01-04;10:00:00;Executed;3;SAP SE;Security;Savings plan;DE0007164600;0,5;100;-50;;;EUR
                        2026-01-05;10:00:00;Executed;4;SAP SE;Cash;Distribution;DE0007164600;;;8;0,25;2;EUR
                        2026-01-06;10:00:00;Executed;5;SAP SE;Security;Sell;DE0007164600;1;100;100;0,99;-5,25;EUR
                        """);

        var importer = new CSVImporter(new Client(), file);
        loadTemplate().writeTo(importer);
        importer.processFile(false);

        var errors = new ArrayList<Exception>();
        var items = importer.createItems(errors);
        assertThat(errors, empty());

        var trades = items.stream().map(item -> item.getSubject()).filter(BuySellEntry.class::isInstance)
                        .map(BuySellEntry.class::cast).toList();
        assertThat(trades.size(), is(4));
        assertTrade(trades.get(0), PortfolioTransaction.Type.BUY, 100_99L, 100_00L, 99L, 0L);
        assertTrade(trades.get(1), PortfolioTransaction.Type.SELL, 113_76L, 120_00L, 99L, 5_25L);
        assertTrade(trades.get(2), PortfolioTransaction.Type.BUY, 50_00L, 50_00L, 0L, 0L);
        assertTrade(trades.get(3), PortfolioTransaction.Type.SELL, 104_26L, 100_00L, 99L, -5_25L);

        var dividend = items.stream().map(item -> item.getSubject()).filter(AccountTransaction.class::isInstance)
                        .map(AccountTransaction.class::cast).findFirst().orElseThrow();
        assertThat(dividend.getType(), is(AccountTransaction.Type.DIVIDENDS));
        assertThat(dividend.getAmount(), is(5_75L));
        assertThat(dividend.getGrossValue().getAmount(), is(8_00L));
        assertThat(dividend.getUnitSum(Unit.Type.FEE).getAmount(), is(25L));
        assertThat(dividend.getUnitSum(Unit.Type.TAX).getAmount(), is(2_00L));
    }

    @Test
    public void testZeroAndNegativeProceeds() throws Exception
    {
        var file = folder.newFile("proceeds.csv");
        Files.writeString(file.toPath(), """
                        date;time;status;reference;description;assetType;type;isin;shares;price;amount;fee;tax;currency
                        2026-01-02;10:00:00;Executed;1;SAP SE;Security;Sell;DE0007164600;1;1;1;1;0;EUR
                        2026-01-03;10:00:00;Executed;2;SAP SE;Security;Sell;DE0007164600;1;1;1;2;0;EUR
                        2026-01-04;10:00:00;Executed;3;SAP SE;Cash;Distribution;DE0007164600;;;1;0;2;EUR
                        2026-01-05;10:00:00;Executed;4;SAP SE;Security;Sell;DE0007164600;1;100;-100;1;0;EUR
                        2026-01-06;10:00:00;Executed;5;SAP SE;Security;Sell;DE0007164600;1;100;-100;0;-150;EUR
                        2026-01-07;10:00:00;Executed;6;SAP SE;Security;Buy;DE0007164600;1;100;100;101;0;EUR
                        """);

        var importer = new CSVImporter(new Client(), file);
        loadTemplate().writeTo(importer);
        importer.processFile(false);

        var errors = new ArrayList<Exception>();
        var transactions = importer.createItems(errors).stream().filter(item -> item.getAmount() != null).toList();
        assertThat(errors.size(), is(5));
        assertThat(transactions.size(), is(1));
        assertTrade((BuySellEntry) transactions.getFirst().getSubject(), PortfolioTransaction.Type.SELL, 0L, 100L, 100L,
                        0L);
    }

    @Test
    public void testGrossValueWithoutExchangeRate()
    {
        var extractor = new CSVAccountTransactionExtractor(new Client());
        var columns = buildField2Column(extractor,
                        "date,type,isin,shares,value,fees,taxes,currency,gross,currencyGross".split(","));
        columns.get(FieldCode.VALUE).setGrossAmountBeforeCosts(true);
        var rows = List.of(
                        "2026-01-02,BUY,DE0007164600,1,-100,1,0,EUR,125,USD".split(","),
                        "2026-01-03,DIVIDENDS,DE0007164600,,100,1,2,EUR,125,USD".split(","));

        var errors = new ArrayList<Exception>();
        var transactions = extractor.extract(1, rows, columns, errors).stream()
                        .filter(item -> item.getAmount() != null).toList();
        assertThat(errors, empty());
        assertThat(transactions.size(), is(2));

        var buy = (BuySellEntry) transactions.get(0).getSubject();
        var dividend = (AccountTransaction) transactions.get(1).getSubject();
        assertThat(buy.getAccountTransaction().getAmount(), is(101_00L));
        assertThat(dividend.getAmount(), is(97_00L));

        var buyGross = buy.getPortfolioTransaction().getUnit(Unit.Type.GROSS_VALUE).orElseThrow();
        var dividendGross = dividend.getUnit(Unit.Type.GROSS_VALUE).orElseThrow();
        for (var gross : List.of(buyGross, dividendGross))
        {
            assertThat(gross.getAmount(), is(Money.of("EUR", 100_00L)));
            assertThat(gross.getForex(), is(Money.of("USD", 125_00L)));
            assertThat(gross.getExchangeRate(), is(new BigDecimal("0.8")));
        }
    }

    private CSVConfig loadTemplate() throws IOException, ParseException
    {
        try (var reader = new InputStreamReader(CSVImporter.class.getResourceAsStream("csv-config.json"),
                        StandardCharsets.UTF_8))
        {
            var templates = (JSONArray) JSONValue.parseWithException(reader);
            for (var entry : templates)
            {
                var template = (JSONObject) entry;
                if ("Scalable Capital".equals(template.get("label")))
                {
                    var config = new CSVConfig();
                    config.fromJSON(template);
                    return config;
                }
            }
        }
        throw new IllegalStateException("Scalable Capital template is missing");
    }

    private void assertTrade(BuySellEntry entry, PortfolioTransaction.Type type, long amount, long gross, long fee,
                    long tax)
    {
        var trade = entry.getPortfolioTransaction();
        assertThat(trade.getType(), is(type));
        assertThat(entry.getAccountTransaction().getAmount(), is(amount));
        assertThat(trade.getAmount(), is(amount));
        assertThat(trade.getGrossValue().getAmount(), is(gross));
        assertThat(trade.getUnitSum(Unit.Type.FEE).getAmount(), is(fee));
        assertThat(trade.getUnitSum(Unit.Type.TAX).getAmount(), is(tax));
    }
}
