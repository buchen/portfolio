package name.abuchen.portfolio.datatransfer.csv;

import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.dividend;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasAmount;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasDate;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasFees;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasGrossValue;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasIsin;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasNote;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasSecurity;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasShares;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasTaxes;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.purchase;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.sale;
import static name.abuchen.portfolio.datatransfer.ExtractorTestUtilities.countAccountTransactions;
import static name.abuchen.portfolio.datatransfer.ExtractorTestUtilities.countBuySell;
import static name.abuchen.portfolio.datatransfer.ExtractorTestUtilities.countSecurities;
import static org.hamcrest.CoreMatchers.hasItem;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.collection.IsEmptyCollection.empty;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.JSONValue;
import org.json.simple.parser.ParseException;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import name.abuchen.portfolio.datatransfer.Extractor.Item;
import name.abuchen.portfolio.datatransfer.ImportAction.Status.Code;
import name.abuchen.portfolio.datatransfer.actions.DetectDuplicatesAction;
import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.BuySellEntry;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.Transaction.Unit;

@SuppressWarnings("nls")
public class ScalableCapitalCSVImportTest
{
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void testBookingsAgainstStatementAmounts() throws Exception
    {
        var errors = new ArrayList<Exception>();
        var client = new Client();
        var results = importFile("ScalableCapitalTransactions01.csv", client, errors);
        assertThat(errors, empty());
        assertThat(countSecurities(results), is(3L));
        assertThat(countBuySell(results), is(4L));
        assertThat(countAccountTransactions(results), is(1L));
        assertThat(results.size(), is(8));

        // A purchase without fees or tax uses the signed amount as the cash debit.
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-01-02T16:18"), hasShares(5), //
                        hasSecurity(hasIsin("US68389X1054")), hasNote("Oracle"), //
                        hasAmount("EUR", 831.00), hasGrossValue("EUR", 831.00), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // A purchase fee increases the cash debit.
        assertThat(results, hasItem(purchase( //
                        hasDate("2026-07-20T12:05"), hasShares(8), //
                        hasSecurity(hasIsin("US81730H1095")), hasNote("Sentinelone"), //
                        hasAmount("EUR", 138.19), hasGrossValue("EUR", 137.20), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.99))));

        // Tax withheld on a sale reduces the cash credit.
        assertThat(results, hasItem(sale( //
                        hasDate("2026-11-05T16:03"), hasShares(50), //
                        hasSecurity(hasIsin("US45256X1037")), hasNote("ImmunityBio"), //
                        hasAmount("EUR", 364.46), hasGrossValue("EUR", 376.10), //
                        hasTaxes("EUR", 11.64), hasFees("EUR", 0.00))));

        // A negative tax on a sale increases the cash credit.
        assertThat(results, hasItem(sale( //
                        hasDate("2026-11-05T15:46"), hasShares(7), //
                        hasSecurity(hasIsin("US68389X1054")), hasNote("Oracle"), //
                        hasAmount("EUR", 782.15), hasGrossValue("EUR", 742.00), //
                        hasTaxes("EUR", -40.15), hasFees("EUR", 0.00))));

        // The CSV row contains the net distribution in amount and the total tax withheld in tax.
        assertThat(results, hasItem(dividend( //
                        hasDate("2026-10-23T02:00"), hasShares(0), //
                        hasSecurity(hasIsin("US68389X1054")), hasNote("Oracle"), //
                        hasAmount("EUR", 2.32), hasGrossValue("EUR", 3.12), //
                        hasTaxes("EUR", 0.80), hasFees("EUR", 0.00))));

        var refundedSale = refundedSale(results);
        var account = new Account("Scalable");
        account.setCurrencyCode("EUR");
        var portfolio = new Portfolio("Scalable");
        var duplicates = new DetectDuplicatesAction(new Client());
        assertThat(duplicates.process(refundedSale, account, portfolio).getCode(), is(Code.OK));
        account.addTransaction(refundedSale.getAccountTransaction());
        portfolio.addTransaction(refundedSale.getPortfolioTransaction());
        client.addSecurity(refundedSale.getPortfolioTransaction().getSecurity());
        var reimportErrors = new ArrayList<Exception>();
        var reimportedSale = refundedSale(importFile("ScalableCapitalTransactions01.csv", client, reimportErrors));
        assertThat(reimportErrors, empty());
        assertThat(duplicates.process(reimportedSale, account, portfolio).getCode(), is(Code.WARNING));
    }

    private BuySellEntry refundedSale(List<Item> items)
    {
        return items.stream().map(Item::getSubject).filter(BuySellEntry.class::isInstance)
                        .map(BuySellEntry.class::cast)
                        .filter(entry -> entry.getPortfolioTransaction().getUnitSum(Unit.Type.TAX).isNegative())
                        .findFirst().orElseThrow();
    }

    private List<Item> importFile(String resource, Client client, List<Exception> errors) throws Exception
    {
        return fixtureImporter(resource, client).createItems(errors);
    }

    private CSVImporter fixtureImporter(String resource, Client client) throws Exception
    {
        var file = Files.createTempFile(folder.getRoot().toPath(), "scalable-", ".csv").toFile();
        try (var in = Objects.requireNonNull(getClass().getResourceAsStream(resource), resource))
        {
            Files.copy(in, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        var importer = new CSVImporter(client, file);
        loadTemplate().writeTo(importer);
        importer.processFile(false);
        return importer;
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
}
