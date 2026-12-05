package name.abuchen.portfolio.datatransfer.csv;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.MathContext;
import java.net.URI;
import java.net.URISyntaxException;
import java.text.MessageFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.util.TextUtil;

/**
 * Reads the first visible worksheet of an Office Open XML workbook (.xlsx)
 * into rows of text so that the CSV import can process it like a CSV file.
 * <p/>
 * Uses only the JDK (java.util.zip and StAX). Cell values are converted to
 * text: numbers with the decimal separator of the system and without grouping
 * (rounded to the 15 significant digits Excel displays), dates as
 * <code>yyyy-MM-dd</code> or <code>yyyy-MM-dd'T'HH:mm</code>, times as
 * <code>HH:mm</code>, and formulas with their last calculated value. A
 * {@link CellFormatter} can write number and date cells in the format of their
 * column instead. Text cells are returned unchanged. Like the CSV parser, empty
 * rows are skipped.
 */
@SuppressWarnings("nls")
public class XLSXReader
{
    /**
     * Signals that the file is not a readable workbook. The message is already
     * translated.
     */
    public static class FormatException extends IOException
    {
        private static final long serialVersionUID = 1L;

        private FormatException(String detail, Throwable cause)
        {
            super(MessageFormat.format(Messages.CSVImportInvalidExcelFile, detail), cause);
        }

        private FormatException(String detail)
        {
            this(detail, null);
        }
    }

    /* package */ enum NumberKind
    {
        NUMBER, DATE, DATE_TIME, TIME
    }

    /**
     * Writes number and date cells as text. Text cells are not passed to the
     * formatter.
     */
    /* package */ interface CellFormatter
    {
        String format(int column, BigDecimal number);

        String format(int column, LocalDateTime dateTime, NumberKind kind);
    }

    /**
     * Writes numbers with the given decimal separator and dates in ISO format.
     */
    /* package */ static class DefaultCellFormatter implements CellFormatter
    {
        private final char decimalSeparator;

        /* package */ DefaultCellFormatter(char decimalSeparator)
        {
            this.decimalSeparator = decimalSeparator;
        }

        @Override
        public String format(int column, BigDecimal number)
        {
            return toPlainString(number, decimalSeparator);
        }

        @Override
        public String format(int column, LocalDateTime dateTime, NumberKind kind)
        {
            return switch (kind)
            {
                case DATE -> dateTime.format(DATE);
                case DATE_TIME -> dateTime.format(DATE_TIME);
                default -> dateTime.format(dateTime.getSecond() == 0 ? TIME : TIME_WITH_SECONDS);
            };
        }
    }

    /**
     * Protects against zip bombs: limit for each uncompressed part. 20 MB are
     * enough for about 50,000 rows of a typical export.
     */
    /* package */ static final int MAX_PART_SIZE = 20 * 1024 * 1024;

    /**
     * Protects against sheets with a few cells far to the right in many rows:
     * limit for the sum of all row lengths (about 80 MB of references). The
     * length of the cell texts is not limited by this.
     */
    /* package */ static final long MAX_CELLS = 20_000_000L;

    /** Excel supports at most 16384 columns (XFD) */
    private static final int MAX_COLUMNS = 16384;

    /** Excel supports dates up to 9999-12-31 (serial 2958465) */
    private static final double MAX_DATE_SERIAL = 2958466;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm", Locale.US);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.US);
    private static final DateTimeFormatter TIME_WITH_SECONDS = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US);

    private static final MathContext EXCEL_PRECISION = new MathContext(15);

    /**
     * Written for numbers that cannot be represented (the error value of
     * Excel). It is no valid number, so the row of the cell reports an error.
     */
    /* package */ static final String NUMBER_ERROR = "#NUM!";

    private final int maxPartSize;
    private final long maxCells;
    private final XMLInputFactory factory;

    public XLSXReader()
    {
        this(MAX_PART_SIZE, MAX_CELLS);
    }

    /**
     * Returns the decimal separator for numbers without a configured format:
     * the one of the system if it is a dot, otherwise a comma. This matches the
     * amount format the CSV import selects for the system.
     */
    /* package */ static char defaultDecimalSeparator()
    {
        return decimalSeparatorFor(TextUtil.DECIMAL_SEPARATOR);
    }

    /* package */ static char decimalSeparatorFor(char systemSeparator)
    {
        return systemSeparator == '.' ? '.' : ',';
    }

    /* package */ XLSXReader(int maxPartSize, long maxCells)
    {
        this.maxPartSize = maxPartSize;
        this.maxCells = maxCells;

        // the default factory of the JDK; no service lookup which might pick
        // up an arbitrary implementation in an OSGi environment
        this.factory = XMLInputFactory.newDefaultFactory();

        // prevent XML External Entity (XXE) attacks
        this.factory.setProperty(XMLInputFactory.SUPPORT_DTD, Boolean.FALSE);
        this.factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, Boolean.FALSE);

        // keep the limit of the JDK: PP lifts it for its own files, and an
        // element with millions of attributes takes minutes to parse
        this.factory.setProperty("jdk.xml.elementAttributeLimit", 10_000);
    }

    public static boolean isXLSXFile(File file)
    {
        return file != null && file.getName().toLowerCase(Locale.ROOT).endsWith(".xlsx");
    }

    /**
     * Reads the first visible worksheet. Like CSV records, rows end with their
     * last non-empty cell and can have different lengths.
     *
     * @throws FormatException
     *             if the file is not a readable workbook
     * @throws IOException
     *             if the file cannot be opened
     */
    public List<String[]> read(File file) throws IOException
    {
        return read(file, new DefaultCellFormatter(defaultDecimalSeparator()));
    }

    /**
     * Reads the first visible worksheet and writes number and date cells with
     * the given formatter.
     */
    /* package */ List<String[]> read(File file, CellFormatter formatter) throws IOException
    {
        try (var zip = new ZipFile(file))
        {
            return read(zip, formatter);
        }
        catch (ZipException | XMLStreamException e)
        {
            throw new FormatException(e.getMessage(), e);
        }
    }

    private List<String[]> read(ZipFile zip, CellFormatter formatter) throws IOException, XMLStreamException
    {
        var workbookPath = findOfficeDocument(zip);
        var workbookRelations = readRelationships(zip, relationshipsOf(workbookPath));

        var workbook = readWorkbook(zip, workbookPath, workbookRelations);
        if (workbook.sheet == null)
            throw new FormatException("no worksheet found");

        var sharedStrings = readSharedStrings(zip, partOf(workbookPath, workbookRelations, "/sharedStrings"));
        var styles = readStyles(zip, partOf(workbookPath, workbookRelations, "/styles"));

        return readSheet(zip, resolve(workbookPath, workbook.sheet.target), sharedStrings, styles,
                        workbook.date1904, formatter);
    }

    private record Relationship(String type, String target)
    {
    }

    private static class Workbook
    {
        Relationship sheet;
        boolean isSheetVisible;
        boolean date1904;
    }

    private String findOfficeDocument(ZipFile zip) throws IOException, XMLStreamException
    {
        var path = partOf("", readRelationships(zip, "_rels/.rels"), "/officeDocument");
        return path != null ? path : "xl/workbook.xml";
    }

    private Map<String, Relationship> readRelationships(ZipFile zip, String path)
                    throws IOException, XMLStreamException
    {
        // in the order of the document: the first relationship of a type is used
        var answer = new LinkedHashMap<String, Relationship>();
        if (zip.getEntry(path) == null)
            return answer;

        var reader = open(zip, path);
        while (reader.hasNext())
        {
            if (reader.next() == XMLStreamConstants.START_ELEMENT && "Relationship".equals(reader.getLocalName()))
            {
                var id = attribute(reader, "Id");
                var type = attribute(reader, "Type");
                var target = attribute(reader, "Target");
                var mode = attribute(reader, "TargetMode");

                if (id != null && type != null && target != null && !"External".equals(mode))
                    answer.put(id, new Relationship(type, target));
            }
        }

        return answer;
    }

    private Workbook readWorkbook(ZipFile zip, String path, Map<String, Relationship> relations)
                    throws IOException, XMLStreamException
    {
        var workbook = new Workbook();

        var reader = open(zip, path);
        while (reader.hasNext())
        {
            if (reader.next() != XMLStreamConstants.START_ELEMENT)
                continue;

            if ("workbookPr".equals(reader.getLocalName()))
            {
                var date1904 = attribute(reader, "date1904");
                workbook.date1904 = "1".equals(date1904) || "true".equals(date1904);
            }
            else if ("sheet".equals(reader.getLocalName()) && !workbook.isSheetVisible)
            {
                // only worksheets have cells (not chartsheets etc.)
                var relation = relations.get(attribute(reader, "id"));
                if (relation == null || !relation.type.endsWith("/worksheet"))
                    continue;

                var state = attribute(reader, "state");
                var isVisible = state == null || "visible".equals(state);

                // take the first visible sheet, otherwise the first sheet
                if (workbook.sheet == null || isVisible)
                {
                    workbook.sheet = relation;
                    workbook.isSheetVisible = isVisible;
                }
            }
        }

        return workbook;
    }

    private List<String> readSharedStrings(ZipFile zip, String path) throws IOException, XMLStreamException
    {
        var answer = new ArrayList<String>();
        if (path == null)
            return answer;

        var reader = open(zip, path);
        while (reader.hasNext())
        {
            if (reader.next() == XMLStreamConstants.START_ELEMENT && "si".equals(reader.getLocalName()))
                answer.add(readText(reader, "si"));
        }

        return answer;
    }

    private List<NumberKind> readStyles(ZipFile zip, String path) throws IOException, XMLStreamException
    {
        var answer = new ArrayList<NumberKind>();
        if (path == null)
            return answer;

        // a custom format is evaluated once, even if many cell formats use it
        var formats = new HashMap<Integer, NumberKind>();
        var inCellFormats = false;

        var reader = open(zip, path);
        while (reader.hasNext())
        {
            var event = reader.next();

            if (event == XMLStreamConstants.START_ELEMENT)
            {
                switch (reader.getLocalName())
                {
                    case "numFmt" -> {
                        var id = parseInt(attribute(reader, "numFmtId"), -1);
                        var code = attribute(reader, "formatCode");
                        if (id >= 0 && code != null)
                            formats.put(id, kindOf(code));
                    }
                    case "cellXfs" -> inCellFormats = true;
                    case "xf" -> {
                        if (inCellFormats)
                            answer.add(kindOf(parseInt(attribute(reader, "numFmtId"), 0), formats));
                    }
                    default -> {
                        // ignore other elements
                    }
                }
            }
            else if (event == XMLStreamConstants.END_ELEMENT && "cellXfs".equals(reader.getLocalName()))
            {
                inCellFormats = false;
            }
        }

        return answer;
    }

    private List<String[]> readSheet(ZipFile zip, String path, List<String> sharedStrings, List<NumberKind> styles,
                    boolean date1904, CellFormatter formatter) throws IOException, XMLStreamException
    {
        var rows = new ArrayList<String[]>();
        var cellCount = 0L;

        TreeMap<Integer, String> row = null;
        var column = -1;
        String type = null;
        var style = 0;
        String value = null;

        var reader = open(zip, path);
        while (reader.hasNext())
        {
            var event = reader.next();

            if (event == XMLStreamConstants.START_ELEMENT)
            {
                switch (reader.getLocalName())
                {
                    case "row" -> {
                        row = new TreeMap<>();
                        column = -1;
                    }
                    case "c" -> {
                        var reference = attribute(reader, "r");
                        column = reference != null ? columnIndex(reference) : column + 1;
                        if (column >= MAX_COLUMNS)
                            throw new FormatException("more than " + MAX_COLUMNS + " columns");
                        type = attribute(reader, "t");
                        style = parseInt(attribute(reader, "s"), 0);
                        value = null;
                    }
                    case "v" -> value = reader.getElementText();
                    case "is" -> value = readText(reader, "is");
                    default -> {
                        // ignore other elements, e.g. formulas
                    }
                }
            }
            else if (event == XMLStreamConstants.END_ELEMENT)
            {
                if ("c".equals(reader.getLocalName()) && row != null)
                {
                    var text = toText(type, value, style, column, sharedStrings, styles, date1904, formatter);
                    if (!text.isEmpty())
                        row.put(column, text);
                }
                else if ("row".equals(reader.getLocalName()) && row != null)
                {
                    // like the CSV parser, skip empty rows
                    if (!row.isEmpty())
                    {
                        cellCount += row.lastKey() + 1;
                        if (cellCount > maxCells)
                            throw new FormatException("sheet is too large");

                        var cells = new String[row.lastKey() + 1];
                        Arrays.fill(cells, "");
                        row.forEach((index, text) -> cells[index] = text);
                        rows.add(cells);
                    }
                    row = null;
                }
            }
        }

        return rows;
    }

    private String toText(String type, String value, int style, int column, List<String> sharedStrings,
                    List<NumberKind> styles, boolean date1904, CellFormatter formatter) throws FormatException
    {
        if (value == null)
            return "";

        if (type == null || "n".equals(type))
        {
            var kind = style >= 0 && style < styles.size() ? styles.get(style) : NumberKind.NUMBER;
            return formatNumber(value, kind, column, date1904, formatter);
        }

        return switch (type)
        {
            case "s" -> {
                var index = parseInt(value, -1);
                if (index < 0 || index >= sharedStrings.size())
                    throw new FormatException("invalid shared string " + value);
                yield sharedStrings.get(index);
            }
            case "b" -> "1".equals(value.trim()) ? "TRUE" : "FALSE";
            // inline strings, formula strings, errors (#N/A) and ISO dates:
            // parsed like CSV values
            default -> value;
        };
    }

    /**
     * Converts a number cell. Values that are no number are returned
     * unchanged, so that the import reports them for their row.
     */
    private String formatNumber(String value, NumberKind kind, int column, boolean date1904, CellFormatter formatter)
    {
        try
        {
            // Excel stores doubles; unlike BigDecimal, parsing a double stays
            // fast for texts with millions of digits
            var number = Double.parseDouble(value.trim());
            if (!Double.isFinite(number))
                return NUMBER_ERROR;

            if (kind == NumberKind.NUMBER)
                return formatter.format(column, BigDecimal.valueOf(number).round(EXCEL_PRECISION).stripTrailingZeros());

            // like Excel, only dates from 1900 to 9999
            if (number < 0 || number >= MAX_DATE_SERIAL)
                return NUMBER_ERROR;

            // only the day: rounding the time must not move the date
            var dateTime = toDateTime(kind == NumberKind.DATE ? Math.floor(number) : number, date1904);
            // the 1904 date system and rounded times can go beyond the year 9999
            if (dateTime.getYear() > 9999)
                return NUMBER_ERROR;
            return formatter.format(column, dateTime, kind);
        }
        catch (NumberFormatException e)
        {
            return value;
        }
    }

    /* package */ static String toPlainString(BigDecimal number, char decimalSeparator)
    {
        var text = number.signum() == 0 ? "0" : number.toPlainString();
        return decimalSeparator == '.' ? text : text.replace('.', decimalSeparator);
    }

    /* package */ static LocalDateTime toDateTime(double serial, boolean date1904)
    {
        // correct from March 1900 on: Excel counts a 29 February 1900
        var epoch = date1904 ? LocalDate.of(1904, 1, 1) : LocalDate.of(1899, 12, 30);

        var days = (long) Math.floor(serial);
        var seconds = Math.round((serial - days) * 86_400d);

        return epoch.plusDays(days).atStartOfDay().plusSeconds(seconds);
    }

    private static NumberKind kindOf(int formatId, Map<Integer, NumberKind> formats)
    {
        var kind = formats.get(formatId);
        if (kind != null)
            return kind;

        // built-in formats which are not stored in the workbook
        if (formatId == 22)
            return NumberKind.DATE_TIME;
        if ((formatId >= 14 && formatId <= 17) || (formatId >= 27 && formatId <= 36)
                        || (formatId >= 50 && formatId <= 58))
            return NumberKind.DATE;
        if ((formatId >= 18 && formatId <= 21) || (formatId >= 45 && formatId <= 47))
            return NumberKind.TIME;

        return NumberKind.NUMBER;
    }

    /* package */ static NumberKind kindOf(String formatCode)
    {
        var cleaned = new StringBuilder();

        for (var ii = 0; ii < formatCode.length(); ii++)
        {
            var c = formatCode.charAt(ii);
            switch (c)
            {
                case '"', '[' -> {
                    // quoted text, brackets with colors, conditions or locales
                    var end = formatCode.indexOf(c == '"' ? '"' : ']', ii + 1);
                    ii = end < 0 ? formatCode.length() : end;
                }
                case '\\', '_', '*' -> ii++; // escaped, padding, fill character
                case ';' -> ii = formatCode.length(); // only the first section is used for positive numbers
                default -> cleaned.append(Character.toLowerCase(c));
            }
        }

        var text = cleaned.toString().replace("am/pm", "").replace("a/p", "");
        var hasTime = text.indexOf('h') >= 0 || text.indexOf('s') >= 0;
        var hasDate = text.indexOf('y') >= 0 || text.indexOf('d') >= 0 || (text.indexOf('m') >= 0 && !hasTime);

        if (hasDate && hasTime)
            return NumberKind.DATE_TIME;
        if (hasDate)
            return NumberKind.DATE;
        if (hasTime)
            return NumberKind.TIME;
        return NumberKind.NUMBER;
    }

    /* package */ static int columnIndex(String reference) throws FormatException
    {
        var index = 0;
        var ii = 0;
        while (ii < reference.length() && Character.isLetter(reference.charAt(ii)))
        {
            index = index * 26 + (Character.toUpperCase(reference.charAt(ii)) - 'A' + 1);
            if (index > MAX_COLUMNS)
                throw new FormatException("invalid cell reference " + reference);
            ii++;
        }

        if (index == 0)
            throw new FormatException("invalid cell reference " + reference);

        return index - 1;
    }

    /**
     * Reads the text of a (rich) text element, without phonetic hints.
     */
    private static String readText(XMLStreamReader reader, String element) throws XMLStreamException
    {
        var text = new StringBuilder();
        var phoneticDepth = 0;

        while (reader.hasNext())
        {
            var event = reader.next();
            if (event == XMLStreamConstants.START_ELEMENT)
            {
                if ("rPh".equals(reader.getLocalName()))
                    phoneticDepth++;
                else if ("t".equals(reader.getLocalName()) && phoneticDepth == 0)
                    text.append(reader.getElementText());
            }
            else if (event == XMLStreamConstants.END_ELEMENT)
            {
                if ("rPh".equals(reader.getLocalName()))
                    phoneticDepth--;
                else if (element.equals(reader.getLocalName()))
                    break;
            }
        }

        return text.toString();
    }

    private static String attribute(XMLStreamReader reader, String localName)
    {
        // namespaces differ between transitional and strict format
        for (var ii = 0; ii < reader.getAttributeCount(); ii++)
        {
            if (localName.equals(reader.getAttributeLocalName(ii)))
                return reader.getAttributeValue(ii);
        }
        return null;
    }

    private static int parseInt(String value, int defaultValue)
    {
        if (value == null)
            return defaultValue;
        try
        {
            return Integer.parseInt(value.trim());
        }
        catch (NumberFormatException e)
        {
            return defaultValue;
        }
    }

    private static String relationshipsOf(String path)
    {
        var slash = path.lastIndexOf('/');
        return path.substring(0, slash + 1) + "_rels/" + path.substring(slash + 1) + ".rels";
    }

    /**
     * Resolves the target of a relationship against the part it belongs to.
     */
    private static String resolve(String sourcePath, String target) throws FormatException
    {
        String path;
        try
        {
            path = new URI(null, null, "/" + sourcePath, null).resolve(new URI(null, null, target, null)).getPath();
        }
        catch (URISyntaxException | IllegalArgumentException e)
        {
            throw new FormatException("invalid target " + target, e);
        }

        // no path for targets like "mailto:a"
        if (path == null)
            throw new FormatException("invalid target " + target);
        return path.startsWith("/") ? path.substring(1) : path;
    }

    /**
     * Returns the part of the first relationship with the given type, or null.
     * Other relationships of the type are ignored, so that a part is not read
     * again for each relationship pointing to it.
     */
    private static String partOf(String sourcePath, Map<String, Relationship> relations, String type)
                    throws FormatException
    {
        for (var relation : relations.values())
        {
            if (relation.type.endsWith(type))
                return resolve(sourcePath, relation.target);
        }
        return null;
    }

    /**
     * Opens a part. Protects against zip bombs: the size in the header might
     * be wrong, so at most one byte more than the limit is read.
     */
    private XMLStreamReader open(ZipFile zip, String path) throws IOException, XMLStreamException
    {
        var entry = zip.getEntry(path);
        if (entry == null)
            throw new FormatException("missing part " + path);

        try (var stream = zip.getInputStream(entry))
        {
            var bytes = stream.readNBytes(maxPartSize + 1);
            if (bytes.length > maxPartSize)
                throw new FormatException(path + " is larger than " + maxPartSize + " bytes");
            return factory.createXMLStreamReader(new ByteArrayInputStream(bytes));
        }
    }
}
