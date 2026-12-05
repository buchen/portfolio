package name.abuchen.portfolio.datatransfer.csv;

import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.dividend;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasAmount;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasDate;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasFees;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasGrossValue;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasNote;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasShares;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.hasTaxes;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.purchase;
import static name.abuchen.portfolio.datatransfer.ExtractorMatchers.sale;
import static name.abuchen.portfolio.datatransfer.ExtractorTestUtilities.countAccountTransactions;
import static name.abuchen.portfolio.datatransfer.ExtractorTestUtilities.countBuySell;
import static name.abuchen.portfolio.datatransfer.ExtractorTestUtilities.countSecurities;
import static org.hamcrest.CoreMatchers.hasItem;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertThrows;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.MessageFormat;
import java.text.ParseException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.datatransfer.Extractor.Item;
import name.abuchen.portfolio.datatransfer.Extractor.SecurityItem;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.SecurityPrice;
import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.util.TextUtil;

/**
 * Most workbooks are built in the test with the structure Excel writes (shared
 * strings, styles, relationships). ExcelExport01.xlsx is a real workbook saved
 * by Excel (an export of Portfolio Performance, personal data anonymized).
 */
@SuppressWarnings("nls")
public class XLSXReaderTest
{
    private static final String MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    private static final String REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final String PKG_REL = "http://schemas.openxmlformats.org/package/2006/relationships";

    private static final String STYLES = """
                    <styleSheet xmlns="%s">
                    <numFmts count="3">
                    <numFmt numFmtId="164" formatCode="dd\\.mm\\.yyyy"/>
                    <numFmt numFmtId="165" formatCode="hh:mm"/>
                    <numFmt numFmtId="166" formatCode="#,##0.00\\ &quot;EUR&quot;"/>
                    </numFmts>
                    <cellStyleXfs count="1"><xf numFmtId="14"/></cellStyleXfs>
                    <cellXfs count="7">
                    <xf numFmtId="0"/><xf numFmtId="14"/><xf numFmtId="22"/><xf numFmtId="164"/>
                    <xf numFmtId="165"/><xf numFmtId="166"/><xf numFmtId="4"/>
                    </cellXfs>
                    </styleSheet>
                    """.formatted(MAIN);

    private static final String SHARED_STRINGS = """
                    <sst xmlns="%s" count="4" uniqueCount="4">
                    <si><t>Date</t></si>
                    <si><t>Amount</t></si>
                    <si><r><t>No</t></r><r><rPr><b/></rPr><t>te</t></r><rPh sb="0" eb="1"><t>X</t></rPh></si>
                    <si><t>x</t></si>
                    </sst>
                    """.formatted(MAIN);

    private static final String SHEET = """
                    <worksheet xmlns="%s"><sheetData>
                    <row r="1"><c r="A1" t="s"><v>0</v></c><c r="B1" t="s"><v>1</v></c><c r="C1" t="s"><v>2</v></c>\
                    <c r="D1" t="inlineStr"><is><t>Time</t></is></c></row>
                    <row r="2"><c r="A2" s="1"><v>45292</v></c><c r="B2" s="6"><v>1234.5</v></c>\
                    <c r="C2" t="str"><f>"a"&amp;"b"</f><v>ab</v></c><c r="D2" s="4"><v>0.5</v></c></row>
                    <row r="3"><c r="A3" s="1"/></row>
                    <row r="4"><c r="A4" s="2"><v>45293.75</v></c><c r="B4" s="5"><f>B2*2</f><v>2469</v></c>\
                    <c r="D4" t="b"><v>1</v></c></row>
                    <row r="5"><c r="A5" s="3"><v>45294</v></c><c r="B5"><v>0.30000000000000004</v></c>\
                    <c r="C5" t="e"><v>#N/A</v></c><c r="E5" t="s"><v>3</v></c></row>
                    <row r="6"><c><v>1</v></c><c><v>-2.5E-3</v></c></row>
                    </sheetData></worksheet>
                    """.formatted(MAIN);

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void testCellValuesWithCommaAsDecimalSeparator() throws IOException
    {
        var file = workbook(sheets(sheet("Sheet1", null)), SHEET, false);

        var rows = read(file, ',');

        // like CSV records, rows end with their last non-empty cell
        assertRows(rows, //
                        new String[] { "Date", "Amount", "Note", "Time" }, //
                        new String[] { "2024-01-01", "1234,5", "ab", "12:00" }, //
                        new String[] { "2024-01-02T18:00", "2469", "", "TRUE" }, //
                        new String[] { "2024-01-03", "0,3", "#N/A", "", "x" }, //
                        new String[] { "1", "-0,0025" });
    }

    @Test
    public void testExcelExport01() throws IOException
    {
        var rows = read(excelExport01(), ',');

        assertThat(rows.size(), is(23));

        assertThat(Arrays.asList(rows.get(0)), is(Arrays.asList("Datum", "Ex-Tag", "Typ", "Wertpapier",
                        "St\u00FCck", "Kurs", "Betrag", "Geb\u00FChren", "Steuern", "Gesamtpreis", "Konto",
                        "Gegenkonto", "Notiz", "Quelle")));

        // dividend: date with time format, ex-date with date format
        assertThat(Arrays.asList(rows.get(1)), is(Arrays.asList("2026-09-18T00:00", "2026-08-06", "Dividende",
                        "Unilever PLC", "44", "", "20,41", "", "5,38", "15,03", "Flatex Giro", "",
                        "Transaktion-Nr. : 1000000001", "20260918_Dividendeauslaend.WP_1234567890_100000001.pdf")));

        // sale: Excel stores the shares as 0.44444444
        assertThat(Arrays.asList(rows.get(4)), is(Arrays.asList("2025-12-10T00:00", "", "Verkauf", "Unilever PLC",
                        "0,44444444", "55,15", "24,51", "", "", "24,51", "Flatex", "Flatex Giro",
                        "Buchung 29.12 Flatex")));

        // purchase: Excel stores 22.222222219999999 and 1095.4000000000001
        assertThat(Arrays.asList(rows.get(14)), is(Arrays.asList("2023-12-18T09:19", "", "Kauf", "Unilever PLC",
                        "22,22222222", "48,94", "1087,5", "7,9", "", "1095,4", "Flatex", "Flatex Giro",
                        "Transaktion-Nr.: 1000000011")));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testImportOfExcelExport01AsAccountTransactions() throws IOException
    {
        var client = new Client();
        var importer = new CSVImporter(client, excelExport01());
        importer.setExtractor(importer.getExtractorByCode("account-transaction").orElseThrow());
        importer.processFile(true);

        // map the columns independent of the language of the test
        var columns = importer.getColumns();
        for (var column : columns)
            column.setField(null);

        var codes = new String[] { "date", null, "type", "name", "shares", null, null, "fees", "taxes", "value",
                        "account", "account2nd", "note", null };
        for (var ii = 0; ii < codes.length; ii++)
        {
            if (codes[ii] == null)
                continue;
            var code = codes[ii];
            var field = importer.getExtractor().getFields().stream().filter(f -> f.getCode().equals(code))
                            .findFirst().orElseThrow();
            columns[ii].setField(field);
            columns[ii].setFormat(field.guessFormat(client, importer.getFirstNonEmptyValue(columns[ii])));
        }

        var typeField = (CSVImporter.EnumField<AccountTransaction.Type>) columns[2].getField();
        var typeFormat = (CSVImporter.EnumMapFormat<AccountTransaction.Type>) typeField.guessFormat(client, null)
                        .getFormat();
        typeFormat.map().put(AccountTransaction.Type.DIVIDENDS, "Dividende");
        typeFormat.map().put(AccountTransaction.Type.BUY, "Kauf");
        typeFormat.map().put(AccountTransaction.Type.SELL, "Verkauf");
        columns[2].setFormat(new CSVImporter.FieldFormat(null, typeFormat));

        // read again with the mapping, as the wizard does
        importer.processFile(false);

        var errors = new ArrayList<Exception>();
        List<Item> results = importer.createItems(errors);

        assertThat(errors, empty());
        assertThat(countSecurities(results), is(1L));
        assertThat(countAccountTransactions(results), is(19L));
        assertThat(countBuySell(results), is(3L));
        assertThat(results.size(), is(23));

        // 20.41 - 5.38 = 15.03
        assertThat(results, hasItem(dividend( //
                        hasDate("2026-09-18"), hasShares(44.00), //
                        hasNote("Transaktion-Nr. : 1000000001"), //
                        hasAmount("EUR", 15.03), hasGrossValue("EUR", 20.41), //
                        hasTaxes("EUR", 5.38), hasFees("EUR", 0.00))));

        assertThat(results, hasItem(sale( //
                        hasDate("2025-12-10"), hasShares(0.44444444), //
                        hasNote("Buchung 29.12 Flatex"), //
                        hasAmount("EUR", 24.51), hasGrossValue("EUR", 24.51), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 0.00))));

        // 1087.50 + 7.90 = 1095.40
        assertThat(results, hasItem(purchase( //
                        hasDate("2023-12-18T09:19"), hasShares(22.22222222), //
                        hasNote("Transaktion-Nr.: 1000000011"), //
                        hasAmount("EUR", 1095.40), hasGrossValue("EUR", 1087.50), //
                        hasTaxes("EUR", 0.00), hasFees("EUR", 7.90))));
    }

    @Test
    public void testCellValuesWithDotAsDecimalSeparator() throws IOException
    {
        var file = workbook(sheets(sheet("Sheet1", null)), SHEET, false);

        var rows = read(file, '.');

        assertThat(rows.get(1)[1], is("1234.5"));
        assertThat(rows.get(3)[1], is("0.3"));
        assertThat(rows.get(4)[1], is("-0.0025"));
    }

    @Test
    public void testDate1904() throws IOException
    {
        var sheet = "<worksheet xmlns=\"" + MAIN + "\"><sheetData>"
                        + "<row r=\"1\"><c r=\"A1\" s=\"1\"><v>0</v></c></row></sheetData></worksheet>";
        var file = workbook(sheets(sheet("Sheet1", null)), sheet, true);

        var rows = read(file, ',');

        assertRows(rows, new String[] { "1904-01-01" });
    }

    @Test
    public void testFirstVisibleSheetIsRead() throws IOException
    {
        var parts = baseParts(sheets(sheet("Hidden", "hidden"), sheet("Visible", null)), false);
        parts.put("xl/_rels/workbook.xml.rels", workbookRelations(2));
        parts.put("xl/worksheets/sheet1.xml", "<worksheet xmlns=\"" + MAIN + "\"><sheetData>"
                        + "<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>hidden</t></is></c></row>"
                        + "</sheetData></worksheet>");
        parts.put("xl/worksheets/sheet2.xml", "<worksheet xmlns=\"" + MAIN + "\"><sheetData>"
                        + "<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>visible</t></is></c></row>"
                        + "</sheetData></worksheet>");
        var file = write(parts);

        var rows = read(file, ',');

        assertRows(rows, new String[] { "visible" });
    }

    @Test
    public void testDateIsNotRoundedToTheNextDay() throws IOException
    {
        var sheet = "<worksheet xmlns=\"" + MAIN + "\"><sheetData>"
                        + "<row r=\"1\"><c r=\"A1\" s=\"1\"><v>45292.999999</v></c>"
                        + "<c r=\"B1\" s=\"2\"><v>45292.999999</v></c></row></sheetData></worksheet>";
        var file = workbook(sheets(sheet("Sheet1", null)), sheet, false);

        var rows = read(file, ',');

        assertRows(rows, new String[] { "2024-01-01", "2024-01-02T00:00" });
    }

    @Test
    public void testChartsheetIsSkipped() throws IOException
    {
        var parts = baseParts(sheets(sheet("Chart", null), sheet("Data", null)), false);
        parts.put("xl/_rels/workbook.xml.rels", "<Relationships xmlns=\"" + PKG_REL + "\">"
                        + "<Relationship Id=\"rId1\" Type=\"" + REL
                        + "/chartsheet\" Target=\"chartsheets/sheet1.xml\"/>" //
                        + "<Relationship Id=\"rId2\" Type=\"" + REL
                        + "/worksheet\" Target=\"worksheets/sheet1.xml\"/>" //
                        + "</Relationships>");
        parts.put("xl/chartsheets/sheet1.xml", "<chartsheet xmlns=\"" + MAIN + "\"/>");
        parts.put("xl/worksheets/sheet1.xml", "<worksheet xmlns=\"" + MAIN + "\"><sheetData>"
                        + "<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>data</t></is></c></row>"
                        + "</sheetData></worksheet>");
        var file = write(parts);

        var rows = read(file, ',');

        assertRows(rows, new String[] { "data" });
    }

    @Test
    public void testRowsAreNotPaddedToTheWidestRow() throws IOException
    {
        // a single note in the last column must not widen all other rows
        var sheet = "<worksheet xmlns=\"" + MAIN + "\"><sheetData>"
                        + "<row r=\"1\"><c r=\"A1\"><v>1</v></c></row>"
                        + "<row r=\"2\"><c r=\"A2\"><v>2</v></c>"
                        + "<c r=\"XFD2\" t=\"inlineStr\"><is><t>note</t></is></c></row>"
                        + "</sheetData></worksheet>";
        var file = workbook(sheets(sheet("Sheet1", null)), sheet, false);

        var rows = read(file, ',');

        assertThat(rows.size(), is(2));
        assertThat(rows.get(0).length, is(1));
        assertThat(rows.get(1).length, is(16384));
        assertThat(rows.get(1)[16383], is("note"));
    }

    @Test
    public void testSheetWithTooManyCellsIsRejected() throws IOException
    {
        var file = workbook(sheets(sheet("Sheet1", null)), SHEET, false);

        // the rows of SHEET have 4 + 4 + 4 + 5 + 2 = 19 cells
        assertThat(new XLSXReader(XLSXReader.MAX_PART_SIZE, 19).read(file).size(), is(5));

        var reader = new XLSXReader(XLSXReader.MAX_PART_SIZE, 18);
        var exception = assertThrows(XLSXReader.FormatException.class, () -> reader.read(file));
        assertThat(exception.getMessage(), containsString("sheet is too large"));
    }

    @Test
    public void testExternalEntitiesAreNotResolved() throws IOException
    {
        var secret = folder.newFile("secret.txt");
        Files.writeString(secret.toPath(), "top-secret", StandardCharsets.UTF_8);

        var sheet = "<!DOCTYPE worksheet [<!ENTITY xxe SYSTEM \"" + secret.toURI() + "\">]>"
                        + "<worksheet xmlns=\"" + MAIN + "\"><sheetData>"
                        + "<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>&xxe;</t></is></c></row>"
                        + "</sheetData></worksheet>";
        var file = workbook(sheets(sheet("Sheet1", null)), sheet, false);

        var reader = new XLSXReader();
        var exception = assertThrows(XLSXReader.FormatException.class, () -> reader.read(file));
        assertThat(exception.getMessage(), not(containsString("top-secret")));
    }

    @Test
    public void testPartLargerThanLimitIsRejected() throws IOException
    {
        var file = workbook(sheets(sheet("Sheet1", null)), SHEET, false);

        var reader = new XLSXReader(500, XLSXReader.MAX_CELLS);
        var exception = assertThrows(XLSXReader.FormatException.class, () -> reader.read(file));
        assertThat(exception.getMessage(), containsString("is larger than 500 bytes"));
    }

    @Test
    public void testFileIsNoWorkbook() throws IOException
    {
        var file = folder.newFile("text.xlsx");
        Files.writeString(file.toPath(), "Date;Amount\n2024-01-01;1,00\n", StandardCharsets.UTF_8);

        var reader = new XLSXReader();
        assertThrows(XLSXReader.FormatException.class, () -> reader.read(file));
    }

    @Test
    public void testMissingWorksheet() throws IOException
    {
        var parts = baseParts(sheets(sheet("Sheet1", null)), false);
        var file = write(parts);

        var reader = new XLSXReader();
        var exception = assertThrows(XLSXReader.FormatException.class, () -> reader.read(file));
        assertThat(exception.getMessage(), containsString("missing part xl/worksheets/sheet1.xml"));
    }

    @Test
    public void testOnlyTheFirstPartOfEachTypeIsRead() throws IOException
    {
        // further relationships could point to a large part again and again
        var parts = baseParts(sheets(sheet("Sheet1", null)), false);
        parts.put("xl/_rels/workbook.xml.rels", workbookRelations(1).replace("</Relationships>",
                        "<Relationship Id=\"rId12\" Type=\"" + REL + "/sharedStrings\" Target=\"missing.xml\"/>"
                                        + "<Relationship Id=\"rId13\" Type=\"" + REL
                                        + "/styles\" Target=\"missing.xml\"/></Relationships>"));
        parts.put("xl/worksheets/sheet1.xml", SHEET);
        var file = write(parts);

        var rows = read(file, ',');

        assertThat(rows.get(0)[0], is("Date"));
        assertThat(rows.get(1)[0], is("2024-01-01"));
    }

    @Test
    public void testTargetWithoutPathIsRejected() throws IOException
    {
        var parts = baseParts(sheets(sheet("Sheet1", null)), false);
        parts.put("xl/_rels/workbook.xml.rels", "<Relationships xmlns=\"" + PKG_REL + "\">"
                        + "<Relationship Id=\"rId1\" Type=\"" + REL + "/worksheet\" Target=\"mailto:a\"/>"
                        + "</Relationships>");
        var file = write(parts);

        var reader = new XLSXReader();
        var exception = assertThrows(XLSXReader.FormatException.class, () -> reader.read(file));
        assertThat(exception.getMessage(), containsString("invalid target mailto:a"));
    }

    @Test(timeout = 10_000)
    public void testLongNumbersAreReadQuickly() throws IOException
    {
        // as BigDecimal, two million digits take minutes
        var sheet = "<worksheet xmlns=\"" + MAIN + "\"><sheetData><row r=\"1\">" //
                        + "<c r=\"A1\"><v>" + "1".repeat(2_000_000) + "</v></c>" //
                        + "<c r=\"B1\"><v>0." + "0".repeat(2_000_000) + "1</v></c>" //
                        + "</row></sheetData></worksheet>";
        var file = workbook(sheets(sheet("Sheet1", null)), sheet, false);

        // beyond the range of a double; below the smallest double
        assertRows(read(file, ','), new String[] { "#NUM!", "0" });
    }

    @Test(timeout = 10_000)
    public void testFormatCodeIsEvaluatedOnce() throws IOException
    {
        // evaluated for each of 20,000 cell formats, the code takes minutes
        var parts = baseParts(sheets(sheet("Sheet1", null)), false);
        parts.put("xl/styles.xml", "<styleSheet xmlns=\"" + MAIN + "\"><numFmts count=\"1\">" //
                        + "<numFmt numFmtId=\"164\" formatCode=\"yyyy" + "0".repeat(1_000_000) + "\"/></numFmts>"
                        + "<cellXfs count=\"20000\">" + "<xf numFmtId=\"164\"/>".repeat(20_000) + "</cellXfs>"
                        + "</styleSheet>");
        parts.put("xl/worksheets/sheet1.xml", "<worksheet xmlns=\"" + MAIN + "\"><sheetData>"
                        + "<row r=\"1\"><c r=\"A1\" s=\"19999\"><v>45292</v></c></row></sheetData></worksheet>");
        var file = write(parts);

        assertRows(read(file, ','), new String[] { "2024-01-01" });
    }

    @Test
    public void testCellsWithoutReferenceAreLimitedToTheColumnsOfExcel() throws IOException
    {
        // without the attribute r, each cell is the next column
        var sheet = "<worksheet xmlns=\"" + MAIN + "\"><sheetData><row>" + "<c/>".repeat(16_384)
                        + "<c><v>1</v></c></row></sheetData></worksheet>";
        var file = workbook(sheets(sheet("Sheet1", null)), sheet, false);

        var reader = new XLSXReader();
        var exception = assertThrows(XLSXReader.FormatException.class, () -> reader.read(file));
        assertThat(exception.getMessage(), containsString("more than 16384 columns"));
    }

    @Test
    public void testAttributeLimitOfTheJdkIsKept() throws IOException
    {
        // PP starts Java with -Djdk.xml.elementAttributeLimit=0 for its own files
        var previous = System.setProperty("jdk.xml.elementAttributeLimit", "0");
        try
        {
            var attributes = new StringBuilder();
            for (var ii = 0; ii <= 10_000; ii++)
                attributes.append(" a").append(ii).append("=\"\"");
            var sheet = "<worksheet xmlns=\"" + MAIN + "\"><sheetData><row><c" + attributes
                            + "><v>1</v></c></row></sheetData></worksheet>";
            var file = workbook(sheets(sheet("Sheet1", null)), sheet, false);

            var reader = new XLSXReader();
            assertThrows(XLSXReader.FormatException.class, () -> reader.read(file));
        }
        finally
        {
            if (previous == null)
                System.clearProperty("jdk.xml.elementAttributeLimit");
            else
                System.setProperty("jdk.xml.elementAttributeLimit", previous);
        }
    }

    @Test
    public void testDateBeyondTheYear9999BecomesError() throws IOException
    {
        // written in the saved date format, the year 550,000,000 overflows
        var sheet = "<worksheet xmlns=\"" + MAIN + "\"><sheetData>" //
                        + "<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>" + Messages.CSVColumn_Date
                        + "</t></is></c><c r=\"B1\" t=\"inlineStr\"><is><t>" + Messages.CSVColumn_Quote
                        + "</t></is></c></row>" //
                        + "<row r=\"2\"><c r=\"A2\" s=\"1\"><v>45292</v></c><c r=\"B2\" s=\"6\"><v>14.2</v></c></row>"
                        + "<row r=\"3\"><c r=\"A3\" s=\"1\"><v>200000000000</v></c>"
                        + "<c r=\"B3\" s=\"6\"><v>15</v></c></row>" //
                        + "</sheetData></worksheet>";
        var file = workbook(sheets(sheet("Sheet1", null)), sheet, false);

        var importer = new CSVImporter(new Client(), file);
        importer.setExtractor(importer.getExtractorByCode("investment-vehicle-price").orElseThrow());
        importer.processFile(true);

        // read again with the mapped column formats, as the wizard does
        importer.processFile(false);

        assertThat(importer.getRawValues().get(1)[0], is(XLSXReader.NUMBER_ERROR));

        var errors = new ArrayList<Exception>();
        importer.createItems(errors);
        assertThat(errors.size(), is(1));
    }

    @Test
    public void testDatesAfterTheYear9999BecomeErrors() throws IOException
    {
        // in the 1904 date system, the last serial of Excel is in the year 10003
        var sheet = "<worksheet xmlns=\"" + MAIN + "\"><sheetData>"
                        + "<row r=\"1\"><c r=\"A1\" s=\"1\"><v>2958465</v></c></row></sheetData></worksheet>";
        assertRows(read(workbook(sheets(sheet("Sheet1", null)), sheet, true), ','), new String[] { "#NUM!" });

        // the time rounds into the year 10000
        var rounded = "<worksheet xmlns=\"" + MAIN + "\"><sheetData>"
                        + "<row r=\"1\"><c r=\"A1\" s=\"2\"><v>2958465.999999</v></c></row></sheetData></worksheet>";
        assertRows(read(workbook(sheets(sheet("Sheet1", null)), rounded, false), ','), new String[] { "#NUM!" });
    }

    @Test
    public void testNumberFormats()
    {
        assertThat(XLSXReader.kindOf("General").name(), is("NUMBER"));
        assertThat(XLSXReader.kindOf("#,##0.00\\ \"EUR\"").name(), is("NUMBER"));
        assertThat(XLSXReader.kindOf("0.00%").name(), is("NUMBER"));
        assertThat(XLSXReader.kindOf("[$\u20AC-407]\\ #,##0.00;[Red]\\-#,##0.00").name(), is("NUMBER"));
        assertThat(XLSXReader.kindOf("dd\\.mm\\.yyyy").name(), is("DATE"));
        assertThat(XLSXReader.kindOf("[$-407]d/m/yy").name(), is("DATE"));
        assertThat(XLSXReader.kindOf("\"due;\"yyyy-mm-dd").name(), is("DATE"));
        assertThat(XLSXReader.kindOf("\\;yyyy-mm-dd;0.00").name(), is("DATE"));
        assertThat(XLSXReader.kindOf("mmm\\-yy").name(), is("DATE"));
        assertThat(XLSXReader.kindOf("dd/mm/yyyy\\ hh:mm").name(), is("DATE_TIME"));
        assertThat(XLSXReader.kindOf("h:mm\\ AM/PM").name(), is("TIME"));
        assertThat(XLSXReader.kindOf("[h]:mm:ss").name(), is("TIME"));
    }

    @Test
    public void testSerialToDateTime()
    {
        assertThat(XLSXReader.toDateTime(61, false), is(LocalDateTime.parse("1900-03-01T00:00")));
        assertThat(XLSXReader.toDateTime(45292.5, false), is(LocalDateTime.parse("2024-01-01T12:00")));
        assertThat(XLSXReader.toDateTime(45292.999988426, false), is(LocalDateTime.parse("2024-01-01T23:59:59")));
        assertThat(XLSXReader.toDateTime(45292.999999, false), is(LocalDateTime.parse("2024-01-02T00:00")));
        assertThat(XLSXReader.toDateTime(0, true), is(LocalDateTime.parse("1904-01-01T00:00")));
    }

    @Test
    public void testColumnIndex() throws IOException
    {
        assertThat(XLSXReader.columnIndex("A1"), is(0));
        assertThat(XLSXReader.columnIndex("Z9"), is(25));
        assertThat(XLSXReader.columnIndex("AA10"), is(26));
        assertThat(XLSXReader.columnIndex("XFD1"), is(16383));
        assertThrows(XLSXReader.FormatException.class, () -> XLSXReader.columnIndex("XFE1"));
        assertThrows(XLSXReader.FormatException.class, () -> XLSXReader.columnIndex("1"));
    }

    @Test
    public void testImportOfSecurityPricesLikeCSV() throws IOException
    {
        var file = pricesWorkbook();

        var importer = new CSVImporter(new Client(), file);
        assertThat(importer.isExcelFile(), is(true));
        importer.setExtractor(importer.getExtractorByCode("investment-vehicle-price").orElseThrow());
        importer.processFile(true);

        assertThat(importer.getColumns().length, is(2));
        assertThat(importer.getRawValues().get(1)[1], is("1234" + XLSXReader.defaultDecimalSeparator() + "56"));

        var errors = new ArrayList<Exception>();
        List<Item> results = importer.createItems(errors);

        assertThat(errors, empty());
        assertThat(results.size(), is(1));

        var prices = ((SecurityItem) results.get(0)).getSecurity().getPrices();
        assertThat(prices.size(), is(2));
        assertThat(prices.get(0), is(new SecurityPrice(LocalDate.parse("2024-01-01"), Values.Quote.factorize(14.2))));
        assertThat(prices.get(1),
                        is(new SecurityPrice(LocalDate.parse("2024-01-02"), Values.Quote.factorize(1234.56))));
    }

    @Test
    public void testNumberAndDateCellsFollowSavedFormats() throws IOException
    {
        var file = pricesWorkbook();

        var importer = new CSVImporter(new Client(), file);
        importer.setExtractor(importer.getExtractorByCode("investment-vehicle-price").orElseThrow());
        importer.processFile(true);

        // simulate a configuration saved for a CSV file with other formats
        for (var column : importer.getColumns())
        {
            if (column.getField() instanceof CSVImporter.AmountField field)
                column.setFormat(field.textToFormat(TextUtil.DECIMAL_SEPARATOR == ',' ? "0,000.00" : "0.000,00"));
            else if (column.getField() instanceof CSVImporter.DateField field)
                column.setFormat(field.textToFormat("dd.MM.yyyy"));
        }

        importer.processFile(false);

        // the cells are written in the saved formats (the date with the digits
        // of the default locale, e.g. Arabic-Indic digits)
        var dateColumn = Arrays.stream(importer.getColumns())
                        .filter(column -> column.getField() instanceof CSVImporter.DateField).findFirst().orElseThrow();
        var day = Date.from(LocalDate.parse("2024-01-02").atStartOfDay(ZoneId.systemDefault()).toInstant());
        var expectedDate = dateColumn.getFormat().getFormat().format(day);
        var otherSeparator = TextUtil.DECIMAL_SEPARATOR == ',' ? '.' : ',';
        assertThat(importer.getRawValues().get(1)[0], is(expectedDate));
        assertThat(importer.getRawValues().get(1)[1], is("1234" + otherSeparator + "56"));

        var errors = new ArrayList<Exception>();
        List<Item> results = importer.createItems(errors);

        assertThat(errors, empty());
        var prices = ((SecurityItem) results.get(0)).getSecurity().getPrices();
        assertThat(prices.size(), is(2));
        assertThat(prices.get(0), is(new SecurityPrice(LocalDate.parse("2024-01-01"), Values.Quote.factorize(14.2))));
        assertThat(prices.get(1),
                        is(new SecurityPrice(LocalDate.parse("2024-01-02"), Values.Quote.factorize(1234.56))));
    }

    @Test
    public void testTextCellsAreParsedWithSavedFormat() throws IOException
    {
        // quotes stored as text in the German format and one number cell
        var sheet = "<worksheet xmlns=\"" + MAIN + "\"><sheetData>" //
                        + "<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>" + Messages.CSVColumn_Date
                        + "</t></is></c><c r=\"B1\" t=\"inlineStr\"><is><t>" + Messages.CSVColumn_Quote
                        + "</t></is></c></row>" //
                        + "<row r=\"2\"><c r=\"A2\" t=\"inlineStr\"><is><t>01.01.2024</t></is></c>"
                        + "<c r=\"B2\" t=\"inlineStr\"><is><t>14,2</t></is></c></row>" //
                        + "<row r=\"3\"><c r=\"A3\" s=\"1\"><v>45293</v></c>"
                        + "<c r=\"B3\" t=\"inlineStr\"><is><t>1.234,56</t></is></c></row>" //
                        + "<row r=\"4\"><c r=\"A4\" s=\"1\"><v>45294</v></c>"
                        + "<c r=\"B4\" s=\"6\"><v>7.5</v></c></row>" //
                        + "</sheetData></worksheet>";
        var file = workbook(sheets(sheet("Sheet1", null)), sheet, false);

        var importer = new CSVImporter(new Client(), file);
        importer.setExtractor(importer.getExtractorByCode("investment-vehicle-price").orElseThrow());
        importer.processFile(true);

        // configuration saved for the German CSV format
        for (var column : importer.getColumns())
        {
            if (column.getField() instanceof CSVImporter.AmountField field)
                column.setFormat(field.textToFormat("0.000,00"));
            else if (column.getField() instanceof CSVImporter.DateField field)
                column.setFormat(field.textToFormat("dd.MM.yyyy"));
        }

        importer.processFile(false);

        var errors = new ArrayList<Exception>();
        List<Item> results = importer.createItems(errors);

        assertThat(errors, empty());
        var prices = ((SecurityItem) results.get(0)).getSecurity().getPrices();
        assertThat(prices.size(), is(3));
        assertThat(prices.get(0), is(new SecurityPrice(LocalDate.parse("2024-01-01"), Values.Quote.factorize(14.2))));
        assertThat(prices.get(1),
                        is(new SecurityPrice(LocalDate.parse("2024-01-02"), Values.Quote.factorize(1234.56))));
        assertThat(prices.get(2), is(new SecurityPrice(LocalDate.parse("2024-01-03"), Values.Quote.factorize(7.5))));
    }

    @Test
    public void testColumnsBeyondTheHeaderCanBeMapped() throws IOException
    {
        // B1 is empty, Excel omits it: the header row has one cell only
        var sheet = "<worksheet xmlns=\"" + MAIN + "\"><sheetData>" //
                        + "<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>Date</t></is></c></row>" //
                        + "<row r=\"2\"><c r=\"A2\" s=\"1\"><v>45292</v></c><c r=\"B2\"><v>14.2</v></c></row>"
                        + "</sheetData></worksheet>";
        var file = workbook(sheets(sheet("Sheet1", null)), sheet, false);

        var importer = new CSVImporter(new Client(), file);
        importer.processFile(true);

        assertThat(importer.getColumns().length, is(2));
        assertThat(importer.getColumns()[1].getLabel(),
                        is(MessageFormat.format(Messages.CSVImportGenericColumnLabel, 2)));
    }

    @Test
    public void testOutOfRangeNumbersBecomeErrors() throws IOException
    {
        // a huge exponent and a date serial beyond the supported years
        var sheet = "<worksheet xmlns=\"" + MAIN + "\"><sheetData>"
                        + "<row r=\"1\"><c r=\"A1\"><v>1E+1000000000</v></c>"
                        + "<c r=\"B1\" s=\"1\"><v>1000000000000</v></c><c r=\"C1\"><v>1E+3</v></c></row>"
                        + "</sheetData></worksheet>";
        var file = workbook(sheets(sheet("Sheet1", null)), sheet, false);

        var rows = read(file, ',');

        assertRows(rows, new String[] { "#NUM!", "#NUM!", "1000" });

        // the error value is no number, so the row reports an error
        var format = new CSVImporter.AmountFormat(',');
        assertThrows(ParseException.class, () -> format.parseObject(XLSXReader.NUMBER_ERROR));
    }

    @Test
    public void testIsoDateCellsAreReadAsText() throws IOException
    {
        // Excel does not write cells of type d; like CSV values, the import
        // parses their text with the format of the column
        var sheet = "<worksheet xmlns=\"" + MAIN + "\"><sheetData>"
                        + "<row r=\"1\"><c r=\"A1\" t=\"d\"><v>2024-01-02</v></c>"
                        + "<c r=\"B1\" t=\"d\"><v>2024-01-02T10:30:00Z</v></c>"
                        + "<c r=\"C1\" t=\"d\"><v>no date</v></c></row>" //
                        + "</sheetData></worksheet>";
        var file = workbook(sheets(sheet("Sheet1", null)), sheet, false);

        var rows = read(file, ',');

        assertRows(rows, new String[] { "2024-01-02", "2024-01-02T10:30:00Z", "no date" });
    }

    @Test
    public void testDefaultDecimalSeparator()
    {
        assertThat(XLSXReader.decimalSeparatorFor('.'), is('.'));
        assertThat(XLSXReader.decimalSeparatorFor(','), is(','));
        // e.g. Arabic: AmountField falls back to the comma format
        assertThat(XLSXReader.decimalSeparatorFor('\u066B'), is(','));
    }

    @Test
    public void testFailedReadAfterFormatChangeBlocksImport() throws IOException
    {
        var file = pricesWorkbook();

        var importer = new CSVImporter(new Client(), file);
        importer.setExtractor(importer.getExtractorByCode("investment-vehicle-price").orElseThrow());
        importer.processFile(true);

        // the workbook is gone when the column format changes
        Files.delete(file.toPath());
        importer.processFile(false);

        var errors = new ArrayList<Exception>();
        List<Item> results = importer.createItems(errors);

        assertThat(results, empty());
        assertThat(errors.size(), is(1));
    }

    @Test
    public void testReadErrorWithoutMapping() throws IOException
    {
        var file = folder.newFile("broken.xlsx");
        Files.writeString(file.toPath(), "no workbook", StandardCharsets.UTF_8);

        // a new importer without columns and without remapping
        var importer = new CSVImporter(new Client(), file);
        importer.processFile(false);

        assertThat(importer.getColumns().length, is(1));

        var errors = new ArrayList<Exception>();
        assertThat(importer.createItems(errors), empty());
        assertThat(errors.size(), is(1));
    }

    @Test
    public void testReadErrorIsNotExtractedWithSavedMapping() throws IOException
    {
        var sheet = "<worksheet xmlns=\"" + MAIN + "\"><sheetData>" //
                        + "<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>" + Messages.CSVColumn_SecurityName
                        + "</t></is></c></row>" //
                        + "<row r=\"2\"><c r=\"A2\" t=\"inlineStr\"><is><t>SAP SE</t></is></c></row>" //
                        + "</sheetData></worksheet>";
        var file = workbook(sheets(sheet("Sheet1", null)), sheet, false);

        var importer = new CSVImporter(new Client(), file);
        importer.setExtractor(importer.getExtractorByCode("investment-vehicle").orElseThrow());
        importer.processFile(true);
        assertThat(importer.createItems(new ArrayList<>()).size(), is(1));

        // the file breaks, the mapping is kept (remap = false)
        Files.writeString(file.toPath(), "no workbook", StandardCharsets.UTF_8);
        importer.processFile(false);

        assertThat(importer.getRawValues().size(), is(1));

        var errors = new ArrayList<Exception>();
        List<Item> results = importer.createItems(errors);

        assertThat(results, empty());
        assertThat(errors.size(), is(1));
    }

    @Test
    public void testImporterShowsErrorForInvalidWorkbook() throws IOException
    {
        var file = folder.newFile("broken.xlsx");
        Files.writeString(file.toPath(), "no workbook", StandardCharsets.UTF_8);

        var importer = new CSVImporter(new Client(), file);
        importer.processFile(true);

        assertThat(importer.getColumns().length, is(1));
        assertThat(importer.getColumns()[0].getLabel(), is(Messages.LabelError));
        assertThat(importer.getRawValues().size(), is(1));
        assertThat(importer.getRawValues().get(0)[0],
                        containsString(Messages.CSVImportInvalidExcelFile.replace("{0}", "").trim()));
    }

    @Test
    public void testCSVFileIsNotTreatedAsWorkbook() throws IOException
    {
        var file = folder.newFile("prices.csv");
        Files.writeString(file.toPath(), "a;b\n1;2\n", StandardCharsets.UTF_8);

        var importer = new CSVImporter(new Client(), file);
        importer.setDelimiter(';');
        importer.processFile(true);

        assertThat(importer.isExcelFile(), is(false));
        assertThat(importer.getColumns().length, is(2));
        assertRows(importer.getRawValues(), new String[] { "1", "2" });
    }

    private File excelExport01() throws IOException
    {
        // in the OSGi test runtime the resource is no file: copy it
        var file = folder.newFile("ExcelExport01.xlsx");
        try (var stream = getClass().getResourceAsStream("ExcelExport01.xlsx"))
        {
            Files.copy(stream, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        return file;
    }

    private File pricesWorkbook() throws IOException
    {
        // header with the field labels so that the columns are mapped
        var sheet = "<worksheet xmlns=\"" + MAIN + "\"><sheetData>" //
                        + "<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>" + Messages.CSVColumn_Date
                        + "</t></is></c><c r=\"B1\" t=\"inlineStr\"><is><t>" + Messages.CSVColumn_Quote
                        + "</t></is></c></row>" //
                        + "<row r=\"2\"><c r=\"A2\" s=\"1\"><v>45292</v></c>"
                        + "<c r=\"B2\" s=\"6\"><v>14.2</v></c></row>" //
                        + "<row r=\"3\"><c r=\"A3\" s=\"1\"><v>45293</v></c>"
                        + "<c r=\"B3\" s=\"6\"><v>1234.56</v></c></row>" //
                        + "</sheetData></worksheet>";
        return workbook(sheets(sheet("Sheet1", null)), sheet, false);
    }

    private static List<String[]> read(File file, char decimalSeparator) throws IOException
    {
        return new XLSXReader().read(file, new XLSXReader.DefaultCellFormatter(decimalSeparator));
    }

    private static void assertRows(List<String[]> actual, String[]... expected)
    {
        // compare lists of cells to keep the boundaries between cells
        var actualRows = actual.stream().map(Arrays::asList).toList();
        var expectedRows = Arrays.stream(expected).map(Arrays::asList).toList();
        assertThat(actualRows, is(expectedRows));
    }

    private static String sheet(String name, String state)
    {
        return name + "|" + (state == null ? "" : state);
    }

    private static String sheets(String... sheets)
    {
        var xml = new StringBuilder("<sheets>");
        for (var ii = 0; ii < sheets.length; ii++)
        {
            var nameAndState = sheets[ii].split("\\|", -1);
            xml.append("<sheet name=\"").append(nameAndState[0]).append("\" sheetId=\"").append(ii + 1).append('"');
            if (!nameAndState[1].isEmpty())
                xml.append(" state=\"").append(nameAndState[1]).append('"');
            xml.append(" r:id=\"rId").append(ii + 1).append("\"/>");
        }
        return xml.append("</sheets>").toString();
    }

    private File workbook(String sheets, String sheet, boolean date1904) throws IOException
    {
        var parts = baseParts(sheets, date1904);
        parts.put("xl/worksheets/sheet1.xml", sheet);
        return write(parts);
    }

    private static Map<String, String> baseParts(String sheets, boolean date1904)
    {
        var parts = new LinkedHashMap<String, String>();
        parts.put("[Content_Types].xml",
                        "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                                        + "<Default Extension=\"xml\" ContentType=\"application/xml\"/></Types>");
        parts.put("_rels/.rels", "<Relationships xmlns=\"" + PKG_REL + "\">"
                        + "<Relationship Id=\"rId1\" Type=\"" + REL + "/officeDocument\" Target=\"xl/workbook.xml\"/>"
                        + "</Relationships>");
        parts.put("xl/workbook.xml", "<workbook xmlns=\"" + MAIN + "\" xmlns:r=\"" + REL + "\">"
                        + (date1904 ? "<workbookPr date1904=\"1\"/>" : "<workbookPr/>") + sheets + "</workbook>");
        parts.put("xl/_rels/workbook.xml.rels", workbookRelations(1));
        parts.put("xl/styles.xml", STYLES);
        parts.put("xl/sharedStrings.xml", SHARED_STRINGS);
        return parts;
    }

    private static String workbookRelations(int sheetCount)
    {
        var xml = new StringBuilder("<Relationships xmlns=\"" + PKG_REL + "\">");
        for (var ii = 1; ii <= sheetCount; ii++)
            xml.append("<Relationship Id=\"rId").append(ii).append("\" Type=\"").append(REL)
                            .append("/worksheet\" Target=\"worksheets/sheet").append(ii).append(".xml\"/>");
        xml.append("<Relationship Id=\"rId10\" Type=\"").append(REL)
                        .append("/styles\" Target=\"styles.xml\"/>");
        xml.append("<Relationship Id=\"rId11\" Type=\"").append(REL)
                        .append("/sharedStrings\" Target=\"/xl/sharedStrings.xml\"/>");
        return xml.append("</Relationships>").toString();
    }

    private File write(Map<String, String> parts) throws IOException
    {
        var file = folder.newFile();
        try (var zip = new ZipOutputStream(new FileOutputStream(file)))
        {
            for (var part : parts.entrySet())
            {
                zip.putNextEntry(new ZipEntry(part.getKey()));
                zip.write(("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n" + part.getValue())
                                .getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }

        var xlsx = new File(file.getParentFile(), file.getName() + ".xlsx");
        if (!file.renameTo(xlsx))
            throw new IOException("rename failed");
        return xlsx;
    }
}
