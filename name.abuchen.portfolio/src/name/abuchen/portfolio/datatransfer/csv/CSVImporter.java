package name.abuchen.portfolio.datatransfer.csv;

import static name.abuchen.portfolio.util.TextUtil.trim;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.DecimalFormat;
import java.text.FieldPosition;
import java.text.Format;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.text.ParseException;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.time.ZoneId;
import java.time.chrono.IsoChronology;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.PortfolioLog;
import name.abuchen.portfolio.datatransfer.Extractor.Item;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.util.Isin;
import name.abuchen.portfolio.util.TextUtil;

public final class CSVImporter
{
    public static final class Column
    {
        private final int columnIndex;
        private final String label;
        private Field field;
        private FieldFormat format;

        /* package */ Column(int columnIndex, String label)
        {
            this.columnIndex = columnIndex;
            this.label = label;
        }

        public int getColumnIndex()
        {
            return columnIndex;
        }

        public String getLabel()
        {
            return label;
        }

        public void setField(Field field)
        {
            this.field = field;
            this.format = null;
        }

        public Field getField()
        {
            return field;
        }

        public void setFormat(FieldFormat format)
        {
            this.format = format;
        }

        public FieldFormat getFormat()
        {
            return format;
        }
    }

    public static class FieldFormat
    {
        private final String code;
        private final String label;
        private final Format format;

        public FieldFormat(String code, String label, Format format)
        {
            this.code = code;
            this.label = label;
            this.format = format;
        }

        public FieldFormat(String label, Format format)
        {
            this(null, label, format);
        }

        public FieldFormat(String code, String label, Supplier<Format> supplier)
        {
            this(code, label, supplier.get());
        }

        public String getCode()
        {
            return code;
        }

        @Override
        public String toString()
        {
            return label;
        }

        public Format getFormat()
        {
            return format;
        }

        public String toPattern()
        {
            if (format instanceof SimpleDateFormat dateFormat)
                return dateFormat.toPattern();
            else if (format instanceof DecimalFormat decimalFormat)
                return decimalFormat.toPattern();
            else if (format instanceof ISINFormat)
                return Isin.PATTERN;
            else if (format instanceof EnumMapFormat)
                return ((EnumMapFormat<?>) format).map().toString();

            return null;
        }
    }

    public static class Field
    {
        /**
         * Unique code of the field which is used to identify the field in the
         * JSON configuration. The code is not translated, must be unique per
         * extractor, and must not change.
         */
        private final String code;

        private final String[] names;
        private final Set<String> normalizedNames;
        private boolean isOptional = false;

        public Field(String code, String... names)
        {
            if (names.length < 1)
                throw new IllegalArgumentException("no names provided"); //$NON-NLS-1$

            this.code = code;
            this.names = names;
            this.normalizedNames = new HashSet<>();
            for (int ii = 0; ii < names.length; ii++)
                this.normalizedNames.add(normalizeColumnName(names[ii]));
        }

        public String getCode()
        {
            return code;
        }

        public String getName()
        {
            return names[0];
        }

        public Set<String> getNormalizedNames()
        {
            return normalizedNames;
        }

        public Field setOptional(boolean isOptional)
        {
            this.isOptional = isOptional;
            return this;
        }

        public boolean isOptional()
        {
            return isOptional;
        }

        public List<FieldFormat> getAvailableFieldFormats()
        {
            return Collections.emptyList();
        }

        /**
         * Returns the initial format - optionally using Client and one value to
         * guess the best fitting format
         *
         * @param client
         *            target Client into which data will be imported
         * @param value
         *            example value from the current file; can be null
         */
        public FieldFormat guessFormat(Client client, String value) // NOSONAR
        {
            return null;
        }

        public String formatToText(FieldFormat fieldFormat)
        {
            throw new UnsupportedOperationException();
        }

        public FieldFormat textToFormat(String text)
        {
            throw new UnsupportedOperationException();
        }

        @Override
        public String toString()
        {
            return getName();
        }
    }

    private static class DateFieldFormat extends FieldFormat
    {
        public DateFieldFormat(String label, String pattern)
        {
            super(pattern, label, strict(new SimpleDateFormat(pattern)));
        }

        public DateFieldFormat(String label, String pattern, Locale locale)
        {
            super(pattern + ";" + locale.toString(), label, //$NON-NLS-1$
                            strict(new SimpleDateFormat(pattern, locale)));
        }

        // lenient parsing rolls over invalid dates ("31.02.2024" -> 2.3.2024)
        // and hides typos instead of reporting them
        private static SimpleDateFormat strict(SimpleDateFormat format)
        {
            format.setLenient(false);
            return format;
        }
    }

    public static class DateField extends CSVImporter.Field
    {
        private static final List<FieldFormat> FORMATS = Collections.unmodifiableList(Arrays.asList( //
                        new DateFieldFormat(Messages.CSVFormatYYYYMMDDTHHMM, "yyyy-MM-dd'T'HH:mm"), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatYYYYMMDD, "yyyy-MM-dd"), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatYYYYMMDDSlashes, "yyyy/MM/dd"), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatYYYYMMDDDot, "yyyy.MM.dd"), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatISO, "yyyyMMdd"), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatDDMMYYYY, "dd.MM.yyyy"), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatDDMMYY, "dd.MM.yy"), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatDDMMYYYY1, "dd/MM/yyyy"), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatDDMMYY1, "dd/MM/yy"), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatDDMMYYYY2, "dd-MM-yyyy"), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatDDMMYY2, "dd-MM-yy"), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatMMDDYYYY1, "MM/dd/yyyy"), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatMMDDYY1, "MM/dd/yy"), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatMMDDYY, "MM-dd-yy"), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatMMDDYYYY, "MM-dd-yyyy"), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatDDMMMYYYY, "dd-MMM-yyyy"), // NOSONAR //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatMMMDDYYYY, "MMM dd, yyyy"), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatDDMMMYYYY_German, "dd-MMM-yyyy", Locale.GERMAN), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatDDMMMYYYY_English, "dd-MMM-yyyy", Locale.US), //$NON-NLS-1$
                        new DateFieldFormat(Messages.CSVFormatYYYYMM, "yyyy-MM") //$NON-NLS-1$
        ));

        /* package */ DateField(String code, String name)
        {
            super(code, name);
        }

        @Override
        public List<FieldFormat> getAvailableFieldFormats()
        {
            return FORMATS;
        }

        /**
         * Guesses the used date format from the given value.
         * 
         * @param value
         *            value (can be null)
         * @return date format on success, else first date format
         */
        @Override
        public FieldFormat guessFormat(Client client, String value)
        {
            // for now, the list of supported data pattern is fixed. Therefore
            // we cannot easily select the locale-specific pattern. Instead, we
            // normalize the pattern and check if the pattern happens to exist

            String dateFormatPattern = getNormalizedLocalizedPattern();

            for (FieldFormat f : FORMATS)
            {
                if (dateFormatPattern.equals(f.getCode()))
                {
                    if (value == null)
                        return f;

                    // check if the first value matches
                    if (matches(f, value))
                        return f;
                }
            }

            if (value != null)
            {
                for (FieldFormat f : FORMATS)
                {
                    if (matches(f, value))
                        return f;
                }

                // an invalid first date ("31.02.2024") must not select a
                // format that rejects the valid dates of the column; guess
                // leniently as before, the date itself is still an error
                FieldFormat lenient = guessLeniently(dateFormatPattern, value);
                if (lenient != null)
                    return lenient;
            }
            // fallback
            return FORMATS.get(0);
        }

        private static FieldFormat guessLeniently(String dateFormatPattern, String value)
        {
            FieldFormat answer = null;
            for (FieldFormat f : FORMATS)
            {
                SimpleDateFormat format = (SimpleDateFormat) parserFor(f).clone();
                format.setLenient(true);
                if (format.parse(value, new ParsePosition(0)) == null)
                    continue;

                if (dateFormatPattern.equals(f.getCode()))
                    return f;
                if (answer == null)
                    answer = f;
            }
            return answer;
        }

        /**
         * The date formats are shared between the UI thread (column dialog,
         * guess) and background jobs (preview). SimpleDateFormat is not
         * thread safe, therefore every thread gets its own copies.
         */
        private static final ThreadLocal<IdentityHashMap<FieldFormat, SimpleDateFormat>> PARSERS = ThreadLocal
                        .withInitial(IdentityHashMap::new);

        private static SimpleDateFormat parserFor(FieldFormat fieldFormat)
        {
            if (!(fieldFormat.getFormat() instanceof SimpleDateFormat))
                return null;

            SimpleDateFormat copy = PARSERS.get().computeIfAbsent(fieldFormat, f -> (SimpleDateFormat) f.getFormat()
                            .clone());
            return copy;
        }

        /**
         * Parses the value with the given format and returns the date, or null
         * if the format does not match. The whole value must match and the
         * date must be valid ("31.02.2024" does not match). Patterns with a
         * four digit year reject two digit years, which would otherwise be
         * read as year 24.
         */
        public static Date parse(String value, FieldFormat fieldFormat) throws ParseException
        {
            if (fieldFormat != null)
            {
                Date date = parseStrictly(parserFor(fieldFormat), value);
                if (date != null)
                    return date;
            }

            // a column may mix forms of the same pattern ("24.12.2024" and
            // "24.12.24", with and without time) and unambiguous dates that
            // start with the year ("2024-12-24"). Other patterns are not
            // tried: "13/01/2024" in a MM/dd/yyyy column must not be read as
            // dd/MM/yyyy while "01/02/2024" is read as MM/dd/yyyy
            String family = fieldFormat != null ? familyOf(fieldFormat) : null;
            for (FieldFormat f : FORMATS)
            {
                String other = familyOf(f);
                if (family != null && !family.equals(other) && (other == null || !other.startsWith("yy"))) //$NON-NLS-1$
                    continue;

                Date date = parseStrictly(parserFor(f), value);
                if (date != null)
                    return date;
            }

            throw new ParseException(value, 0);
        }

        /**
         * Returns the order of day, month, and year of the pattern without
         * time and with a two digit year, e.g. "dd.MM.yy" for "dd.MM.yyyy".
         */
        private static String familyOf(FieldFormat fieldFormat)
        {
            String pattern = fieldFormat.toPattern();
            if (pattern == null)
                return null;

            return pattern.replace("'T'HH:mm", "").replace("yyyy", "yy"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        }

        /**
         * Returns true if one of the supported formats reads the value.
         */
        /* package */ static boolean isValid(String value)
        {
            for (FieldFormat f : FORMATS)
            {
                if (matches(f, value))
                    return true;
            }
            return false;
        }

        private static boolean matches(FieldFormat fieldFormat, String value)
        {
            return parseStrictly(parserFor(fieldFormat), value) != null;
        }

        private static Date parseStrictly(SimpleDateFormat format, String value)
        {
            if (format == null)
                return null;

            ParsePosition pos = new ParsePosition(0);
            Date date = (Date) format.parseObject(value, pos);

            if (date == null || pos.getErrorIndex() >= 0 || pos.getIndex() != value.length())
                return null;

            // the compact form has no separators: "2024111" could miss a zero
            // in the month or in the day
            if ("yyyyMMdd".equals(format.toPattern()) && value.length() != 8) //$NON-NLS-1$
                return null;

            // a year with less than four digits is read literally ("24" in a
            // yyyy pattern, "024" in a yy pattern is the year 24). Checked in
            // the ISO calendar, not in the calendar of the locale; before
            // 1583 the parser uses the Julian calendar ("31.12.999" would be
            // the ISO year 1000)
            if (date.toInstant().atZone(ZoneId.systemDefault()).getYear() < 1583)
                return null;

            return date;
        }

        private String getNormalizedLocalizedPattern()
        {
            String dateFormatPattern = DateTimeFormatterBuilder.getLocalizedDateTimePattern(FormatStyle.SHORT, null,
                            IsoChronology.INSTANCE, Locale.getDefault());

            // make sure d (day) and M (month) are at least two characters to
            // better match the predefined pattern

            dateFormatPattern = duplicateChar(dateFormatPattern, 'd');
            dateFormatPattern = duplicateChar(dateFormatPattern, 'M');
            return dateFormatPattern;
        }

        private String duplicateChar(String pattern, char character)
        {
            int count = 0;
            int position = -1;

            for (int i = 0; i < pattern.length(); i++)
            {
                if (pattern.charAt(i) == character)
                {
                    count++;
                    position = i;
                }
            }

            return count == 1 ? pattern.substring(0, position) + character + pattern.substring(position) : pattern;
        }

        @Override
        public String formatToText(FieldFormat fieldFormat)
        {
            return fieldFormat.getCode();
        }

        @Override
        public FieldFormat textToFormat(String text)
        {
            for (FieldFormat format : getAvailableFieldFormats())
            {
                if (format.getCode().equals(text))
                    return format;
            }

            return getAvailableFieldFormats().get(0);
        }
    }

    public static class AnnotatedParsePosition extends ParsePosition
    {
        private boolean isTrimmed = false;

        public AnnotatedParsePosition(int index)
        {
            super(index);
        }

        public boolean isTrimmed()
        {
            return isTrimmed;
        }

        public void setTrimmed(boolean isTrimmed)
        {
            this.isTrimmed = isTrimmed;
        }

        @Override
        public int hashCode()
        {
            return Objects.hash(getIndex(), getErrorIndex(), isTrimmed);
        }

        @Override
        public boolean equals(Object obj)
        {
            if (this == obj)
                return true;
            if (!super.equals(obj))
                return false;
            if (getClass() != obj.getClass())
                return false;
            AnnotatedParsePosition other = (AnnotatedParsePosition) obj;
            return isTrimmed == other.isTrimmed;
        }
    }

    public static class AmountFormat extends Format
    {
        private static final long serialVersionUID = 1L;

        // NumberFormat is not thread safe; the preview job and the UI thread
        // parse amounts at the same time
        private static final ThreadLocal<NumberFormat> NUMBER_FORMAT = ThreadLocal
                        .withInitial(() -> NumberFormat.getInstance(Locale.ENGLISH));

        private final char decimalSeparator;

        public AmountFormat(char decimalSeparator)
        {
            this.decimalSeparator = decimalSeparator;
        }

        @Override
        public StringBuffer format(Object obj, StringBuffer toAppendTo, FieldPosition pos)
        {
            return toAppendTo.append(NUMBER_FORMAT.get().format(obj));
        }

        @Override
        public Object parseObject(String source, ParsePosition pos)
        {
            if (source == null)
                throw new NullPointerException();
            if (pos == null)
                throw new NullPointerException();

            // track if we found a digit, because 'e' is okay after the first
            // digit ("2.12e-6") but must be stripped at the start ("EUR 42")
            boolean foundDigit = false;

            // track if we trimmed the string in a meaningful way, i.e.
            // something besides number-related characters and whitespace
            // in order to provide a color indicator to the user
            boolean isTrimmed = false;

            var input = new StringBuilder();

            for (int ii = 0; ii < source.length(); ii++)
            {
                var c = source.charAt(ii);

                if (c == decimalSeparator)
                {
                    input.append('.');
                }
                else if ((c == 'e' || c == 'E') && foundDigit)
                {
                    input.append('E');
                }
                else if ("0123456789-".indexOf(c) >= 0) //$NON-NLS-1$
                {
                    input.append(c);
                    foundDigit = true;
                }
                else if (",.' ".indexOf(c) >= 0 || TextUtil.isWhitespace(c)) //$NON-NLS-1$
                {
                    // do nothing
                }
                else
                {
                    isTrimmed = true;
                }
            }

            if (pos instanceof AnnotatedParsePosition annotated && isTrimmed)
            {
                annotated.setTrimmed(true);
            }

            if (input.isEmpty())
            {
                pos.setErrorIndex(0);
                return null;
            }

            var p = new ParsePosition(0);
            var number = NUMBER_FORMAT.get().parseObject(input.toString(), p);

            // the whole input must be a number: "12.345.678" or "1-2" are
            // silently cut short otherwise, and "1E400" saturates to infinity
            if (!(number instanceof Number num) || p.getErrorIndex() >= 0 || p.getIndex() != input.length()
                            || !Double.isFinite(num.doubleValue()))
            {
                pos.setErrorIndex(0);
                return null;
            }

            pos.setIndex(source.length());
            return number;

        }
    }

    public static class AmountField extends CSVImporter.Field
    {
        private static final List<FieldFormat> FORMATS = Collections.unmodifiableList(Arrays.asList( //
                        new FieldFormat("0.000,00", ",", new AmountFormat(',')), //$NON-NLS-1$ //$NON-NLS-2$
                        new FieldFormat("0,000.00", ".", new AmountFormat('.')) //$NON-NLS-1$ //$NON-NLS-2$
        ));

        /* package */ AmountField(String code, String... name)
        {
            super(code, name);
        }

        @Override
        public List<FieldFormat> getAvailableFieldFormats()
        {
            return FORMATS;
        }

        @Override
        public FieldFormat guessFormat(Client client, String value)
        {
            if (TextUtil.DECIMAL_SEPARATOR == ',')
                return FORMATS.get(0);
            if (TextUtil.DECIMAL_SEPARATOR == '.')
                return FORMATS.get(1);

            // fallback
            return FORMATS.get(0);
        }

        @Override
        public String formatToText(FieldFormat fieldFormat)
        {
            return fieldFormat.getCode();
        }

        @Override
        public FieldFormat textToFormat(String text)
        {
            for (FieldFormat format : getAvailableFieldFormats())
            {
                if (format.getCode().equals(text))
                    return format;
            }

            return getAvailableFieldFormats().get(0);
        }

    }

    public static class EnumField<M extends Enum<M>> extends CSVImporter.Field
    {
        private final Class<M> enumType;

        /* package */ EnumField(String code, String name, Class<M> enumType)
        {
            super(code, name);
            this.enumType = enumType;
        }

        public Class<M> getEnumType()
        {
            return enumType;
        }

        @Override
        public FieldFormat guessFormat(Client client, String value)
        {
            return new FieldFormat(null, new EnumMapFormat<>(enumType));
        }

        @Override
        public String formatToText(FieldFormat fieldFormat)
        {
            EnumMapFormat<?> f = (EnumMapFormat<?>) fieldFormat.getFormat();

            StringJoiner answer = new StringJoiner(";"); //$NON-NLS-1$
            f.map().forEach((e, t) -> answer.add(e.name() + "=" + t)); //$NON-NLS-1$

            return answer.toString();
        }

        @Override
        public FieldFormat textToFormat(String text)
        {
            EnumMapFormat<M> format = new EnumMapFormat<>(enumType);
            FieldFormat answer = new FieldFormat(null, format);

            String[] entries = text.split(";"); //$NON-NLS-1$
            for (String e : entries)
            {
                String[] entry = e.split("="); //$NON-NLS-1$
                if (entry.length != 2)
                    continue;

                try
                {
                    M key = Enum.valueOf(enumType, entry[0]);
                    String value = entry[1];

                    format.map().put(key, value);
                }
                catch (IllegalArgumentException | NullPointerException ignore)
                {
                    PortfolioLog.error(ignore);
                }
            }
            return answer;
        }

    }

    public static class EnumMapFormat<M extends Enum<M>> extends Format
    {
        private static final long serialVersionUID = 1L;

        // regex patterns from imported configurations may explode on some
        // inputs ("(a{1,9}){1,99}$"); matching is aborted after this time
        private static final long MATCH_TIMEOUT_NANOS = 100_000_000L;

        // a longer value is not a mapping pattern; using it as one would let
        // a prepared configuration burn CPU in Pattern.compile and matching
        private static final int MAX_PATTERN_LENGTH = 256;

        private EnumMap<M, String> enumMap;

        private final Class<M> enumType;

        /**
         * The compiled patterns together with the values they were compiled
         * from. The map can change in place (mapping editor), then the
         * patterns are rebuilt. Both are published as one snapshot.
         */
        private record CompiledPatterns<K extends Enum<K>>(Map<K, String> values, Map<K, Pattern> patterns)
        {
        }

        private transient volatile CompiledPatterns<M> compiled;

        public EnumMapFormat(Class<M> enumType)
        {
            this.enumType = enumType;
            enumMap = new EnumMap<>(enumType);
            for (M element : enumType.getEnumConstants())
            {
                // super hack: In January 2026 we changed the default label from
                // "Removal" to the (correct) "Withdrawal". This, however,
                // breaks the import of all previously exported CSV files. This
                // change allows to match both - the old and the new label. We
                // will remove this after some time.

                if (element == AccountTransaction.Type.REMOVAL && "Withdrawal".equals(element.toString())) //$NON-NLS-1$
                {
                    enumMap.put(element, "Withdrawal|Removal"); //$NON-NLS-1$
                }
                else
                {
                    enumMap.put(element, element.toString());
                }
            }
        }

        public EnumMap<M, String> map() // NOSONAR
        {
            return enumMap;
        }

        @Override
        public StringBuffer format(Object obj, StringBuffer toAppendTo, FieldPosition pos)
        {
            String s = enumMap.get(obj);
            if (s == null)
                throw new IllegalArgumentException("no enum found for object " + obj); //$NON-NLS-1$

            return toAppendTo.append(s);
        }

        @Override
        public M parseObject(String source, ParsePosition pos)
        {
            if (pos == null)
                throw new NullPointerException();

            // first: try exact matches (example: "Fees" vs. "Fees Refund")

            for (Map.Entry<M, String> entry : enumMap.entrySet())
            {
                if (source.equalsIgnoreCase(entry.getValue()))
                {
                    pos.setIndex(source.length());
                    return entry.getKey();
                }
            }

            // second: try as pattern

            long deadline = System.nanoTime() + MATCH_TIMEOUT_NANOS;

            for (Map.Entry<M, Pattern> entry : compiledPatterns().entrySet())
            {
                try
                {
                    if (entry.getValue().matcher(new TimeoutCharSequence(source, deadline)).find())
                    {
                        pos.setIndex(source.length());
                        return entry.getKey();
                    }
                }
                catch (IllegalStateException timeout)
                {
                    PortfolioLog.error(timeout);
                    break;
                }
            }

            return null;
        }

        /**
         * Returns the patterns compiled from the current values of the map.
         * They are compiled once and again only after the map was changed.
         */
        private Map<M, Pattern> compiledPatterns()
        {
            CompiledPatterns<M> snapshot = compiled;
            if (snapshot != null && snapshot.values().equals(enumMap))
                return snapshot.patterns();

            synchronized (this)
            {
                snapshot = compiled;
                if (snapshot == null || !snapshot.values().equals(enumMap))
                {
                    // compile a copy: the mapping editor may change the map
                    // while a background job compiles
                    Map<M, String> values = new EnumMap<>(enumMap);
                    Map<M, Pattern> patterns = new EnumMap<>(enumType);
                    for (Map.Entry<M, String> entry : values.entrySet())
                    {
                        if (entry.getValue().length() > MAX_PATTERN_LENGTH)
                            continue;

                        try
                        {
                            patterns.put(entry.getKey(), Pattern.compile(entry.getValue()));
                        }
                        catch (PatternSyntaxException e)
                        {
                            PortfolioLog.error(e);
                        }
                    }
                    snapshot = new CompiledPatterns<>(values, patterns);
                    compiled = snapshot;
                }
            }

            return snapshot.patterns();
        }

        /**
         * Aborts matching once the deadline is passed. Without it, a prepared
         * pattern could run for minutes on a single cell.
         */
        private static class TimeoutCharSequence implements CharSequence
        {
            private final CharSequence source;
            private final long deadline;
            private int counter;

            public TimeoutCharSequence(CharSequence source, long deadline)
            {
                this.source = source;
                this.deadline = deadline;
            }

            @Override
            public int length()
            {
                return source.length();
            }

            @Override
            public char charAt(int index)
            {
                if ((++counter & 0x3FF) == 0 && System.nanoTime() > deadline)
                    throw new IllegalStateException("matching took too long"); //$NON-NLS-1$

                return source.charAt(index);
            }

            @Override
            public CharSequence subSequence(int start, int end)
            {
                return source.subSequence(start, end);
            }
        }
    }

    public static class ISINField extends CSVImporter.Field
    {

        /* package */ ISINField(String code, String name)
        {
            super(code, name);
        }

        @Override
        public FieldFormat guessFormat(Client client, String value)
        {
            return new FieldFormat(null, new ISINFormat(client.getSecurities()));
        }

        @Override
        public String formatToText(FieldFormat fieldFormat)
        {
            return null;
        }

        @Override
        public FieldFormat textToFormat(String text)
        {
            return null;
        }
    }

    public static class ISINFormat extends Format
    {
        private static final long serialVersionUID = 1L;

        private static final Pattern ISIN_PATTERN = Pattern.compile("\\b(" + Isin.PATTERN + ")\\b"); //$NON-NLS-1$ //$NON-NLS-2$

        private Set<String> existingISINs;

        public ISINFormat(List<Security> securityList)
        {
            existingISINs = securityList.stream().map(Security::getIsin)
                            .filter(isin -> isin != null && !isin.trim().isEmpty()).collect(Collectors.toSet());
        }

        @Override
        public StringBuffer format(Object obj, StringBuffer toAppendTo, FieldPosition pos)
        {
            String s = (String) obj;
            if (s == null)
                throw new IllegalArgumentException("obj is null"); //$NON-NLS-1$

            return toAppendTo.append(s);
        }

        @Override
        public Object parseObject(String source, ParsePosition pos)
        {
            Objects.requireNonNull(pos);

            String isin = source.trim().toUpperCase(Locale.ROOT);

            // check for a partial match (ISIN maybe only part of the field:
            // "Zins/Dividende ISIN DE0007164600 SAP SE O."

            Matcher matcher = ISIN_PATTERN.matcher(isin);
            if (matcher.find())
                isin = matcher.group(1);

            // return ISIN as valid if a) it is a valid ISIN number, and b) it
            // is one of the existing ISIN

            if (Isin.isValid(isin) && existingISINs.contains(isin))
            {
                pos.setIndex(source.length());
                return isin;
            }
            else
            {
                return null;
            }
        }
    }

    private PropertyChangeSupport propertyChangeSupport = new PropertyChangeSupport(this);

    private final Client client;
    private final File inputFile;
    private final List<CSVExtractor> extractors;

    private CSVExtractor currentExtractor;

    private char delimiter = TextUtil.getListSeparatorChar();
    private Charset encoding = Charset.defaultCharset();
    private int skipLines = 0;
    private boolean isFirstLineHeader = true;

    /**
     * A file with more columns than this is rejected. The preview shows one
     * table column per file column; a prepared row with millions of
     * delimiters would otherwise freeze the wizard.
     */
    static final int MAX_COLUMNS = 1000;

    private static final long MAX_FILE_SIZE = 20L * 1024 * 1024;
    private static final String MAX_FILE_SIZE_TEXT = "20 MB"; //$NON-NLS-1$

    private Column[] columns;
    private List<String[]> values;

    // line of the file for each entry of values (empty lines are skipped)
    private List<Integer> lineNumbers = Collections.emptyList();

    // set when a read error replaced the columns; the next successful read
    // rebuilds the columns even without remap
    private boolean errorColumns = false;

    // header of the previous successful read of the file
    private String[] fileHeader;

    // message of the last failed read; the rows then only show the message
    // and must not be imported
    private String readError;

    public CSVImporter(Client client, File file)
    {
        this.client = client;
        this.inputFile = file;

        this.extractors = Collections.unmodifiableList(Arrays.asList(new CSVAccountTransactionExtractor(client),
                        new CSVPortfolioTransactionExtractor(client), new CSVSecurityExtractor(client),
                        new CSVSecurityPriceExtractor(), new CSVPortfolioExtractor(client)));
        this.currentExtractor = extractors.get(0);
    }

    public Client getClient()
    {
        return client;
    }

    public File getInputFile()
    {
        return inputFile;
    }

    public List<CSVExtractor> getExtractors()
    {
        return extractors;
    }

    public void setExtractor(CSVExtractor extractor)
    {
        propertyChangeSupport.firePropertyChange("extractor", this.currentExtractor, //$NON-NLS-1$
                        this.currentExtractor = extractor); // NOSONAR
    }

    public CSVExtractor getExtractor()
    {
        return currentExtractor;
    }

    public CSVExtractor getSecurityPriceExtractor()
    {
        return extractors.stream().filter(e -> e instanceof CSVSecurityPriceExtractor).findAny()
                        .orElseThrow(IllegalArgumentException::new);
    }

    public Optional<CSVExtractor> getExtractorByCode(String code)
    {
        return extractors.stream().filter(e -> code.equals(e.getCode())).findAny();
    }

    public void setDelimiter(char delimiter)
    {
        this.fileHeader = null; // changed settings, not a changed file
        propertyChangeSupport.firePropertyChange("delimiter", this.delimiter, this.delimiter = delimiter); //$NON-NLS-1$ //NOSONAR
    }

    public char getDelimiter()
    {
        return delimiter;
    }

    public void setEncoding(Charset encoding)
    {
        this.fileHeader = null; // changed settings, not a changed file
        propertyChangeSupport.firePropertyChange("encoding", this.encoding, this.encoding = encoding); //$NON-NLS-1$ //NOSONAR
    }

    public Charset getEncoding()
    {
        return encoding;
    }

    public void setSkipLines(int skipLines)
    {
        this.fileHeader = null; // changed settings, not a changed file
        propertyChangeSupport.firePropertyChange("skipLines", this.skipLines, this.skipLines = skipLines); //$NON-NLS-1$ //NOSONAR
    }

    public int getSkipLines()
    {
        return skipLines;
    }

    public void setFirstLineHeader(boolean isFirstLineHeader)
    {
        this.fileHeader = null; // changed settings, not a changed file
        propertyChangeSupport.firePropertyChange("firstLineHeader", this.isFirstLineHeader, //$NON-NLS-1$
                        this.isFirstLineHeader = isFirstLineHeader); // NOSONAR
    }

    public boolean isFirstLineHeader()
    {
        return isFirstLineHeader;
    }

    public List<String[]> getRawValues()
    {
        return values;
    }

    public Column[] getColumns()
    {
        return columns;
    }

    /* package */ void setColumns(Column[] columns)
    {
        this.columns = columns;
        // the columns come from a configuration (with its own skip lines and
        // header setting), not from the previous read of the file; they also
        // replace the error column of a failed read
        this.fileHeader = null;
        this.errorColumns = false;
    }

    private void processStream(InputStream stream, boolean remap) throws IOException
    {
        Reader reader = new BufferedReader(new InputStreamReader(stream, encoding));

        // a byte order mark in front of a quoted header ("Date") hides the
        // first column from the automatic mapping; drop it, push back every
        // other first character
        reader.mark(1);
        if (reader.read() != 0xFEFF)
            reader.reset();

        CSVFormat strategy = CSVFormat.DEFAULT.builder().setDelimiter(delimiter).setQuote('"')
                        .setRecordSeparator("\r\n").get(); //$NON-NLS-1$

        try
        {
            CSVParser parser = CSVParser.parse(reader, strategy);
            Iterator<CSVRecord> records = parser.iterator();
            for (int ii = 0; ii < skipLines && records.hasNext(); ii++)
                records.next();
            List<String[]> input = new ArrayList<>();
            List<Integer> inputLineNumbers = new ArrayList<>();
            String[] header = null;
            CSVRecord line = records.hasNext() ? records.next() : null;
            // no more data available after skipping lines
            if (line == null)
            {
                this.values = Collections.emptyList();
                this.lineNumbers = Collections.emptyList();
                this.readError = null;
                if (remap)
                    this.columns = new Column[0];
                return;
            }
            // check the width before the header or the generic labels of a
            // file without header are built
            if (line.size() > MAX_COLUMNS)
            {
                failStream(MessageFormat.format(Messages.CSVImportTooManyColumns, MAX_COLUMNS), remap);
                return;
            }

            if (isFirstLineHeader)
            {
                header = toStringArray(line);
            }
            else
            {
                header = new String[line.size()];
                for (int ii = 0; ii < header.length; ii++)
                    header[ii] = MessageFormat.format(Messages.CSVImportGenericColumnLabel, ii + 1);
                input.add(toStringArray(line));
                inputLineNumbers.add(firstLineOf(line, parser));
            }

            while (records.hasNext())
            {
                CSVRecord record = records.next();

                if (record.size() > MAX_COLUMNS)
                {
                    failStream(MessageFormat.format(Messages.CSVImportTooManyColumns, MAX_COLUMNS), remap);
                    return;
                }

                input.add(toStringArray(record));
                inputLineNumbers.add(firstLineOf(record, parser));
            }
            this.values = input;
            this.lineNumbers = inputLineNumbers;
            this.readError = null;

            // rebuild the columns after a read error, after a remap, or when
            // the file changed on disk and the header does not match anymore
            if (this.columns == null || remap || errorColumns || headerChanged(header))
            {
                this.columns = new CSVImporter.Column[header.length];
                for (int ii = 0; ii < header.length; ii++)
                    this.columns[ii] = new Column(ii, header[ii]);

                errorColumns = false;
                mapToImportDefinition();
            }

            this.fileHeader = header;
        }
        catch (IllegalStateException | UncheckedIOException e)
        {
            PortfolioLog.error(e);
            failStream(e.getMessage(), remap);
        }
    }

    /**
     * Returns true if the header differs from the header of the previous read
     * of the file, i.e. the file was changed on disk while the wizard is open.
     * The labels of the columns are not compared: a saved configuration keeps
     * its own labels and its mapping must survive a slightly different header.
     */
    private boolean headerChanged(String[] header)
    {
        return this.fileHeader != null && !Arrays.equals(this.fileHeader, header);
    }

    private void failStream(String message, boolean remap)
    {
        if (remap)
        {
            this.columns = new Column[] { new Column(0, Messages.LabelError) };
            errorColumns = true;
        }

        List<String[]> reply = new ArrayList<>();
        reply.add(new String[] { message });
        this.values = reply;
        this.lineNumbers = Collections.emptyList();
        this.readError = message;
    }

    /**
     * Returns the message of the last failed read, or null if the file was
     * read successfully.
     */
    public String getReadError()
    {
        return readError;
    }

    /**
     * Returns the line of the file in which the record starts. Empty lines
     * are skipped by the parser, therefore the line numbers cannot be counted
     * from the number of records.
     */
    private static int firstLineOf(CSVRecord record, CSVParser parser)
    {
        // after reading a record, the parser points to its last line; quoted
        // values may span several lines
        long line = parser.getCurrentLineNumber();
        for (String value : record)
        {
            if (value != null)
                line -= countLineBreaks(value);
        }
        return (int) Math.max(1, line);
    }

    // CRLF, a lone CR and a lone LF are one line break each
    private static int countLineBreaks(String value)
    {
        int count = 0;
        for (int ii = 0; ii < value.length(); ii++)
        {
            char c = value.charAt(ii);
            if (c == '\n' || (c == '\r' && (ii + 1 == value.length() || value.charAt(ii + 1) != '\n')))
                count++;
        }
        return count;
    }

    private String[] toStringArray(CSVRecord line)
    {
        String[] answer = new String[line.size()];
        for (int ii = 0; ii < answer.length; ii++)
            answer[ii] = line.get(ii);
        return answer;
    }

    public void processFile(boolean remap) throws IOException
    {
        // replace the rows of a previous read: the wizard must not continue
        // with the old preview
        if (inputFile.length() > MAX_FILE_SIZE)
        {
            failStream(MessageFormat.format(Messages.CSVImportFileTooLarge, MAX_FILE_SIZE_TEXT), remap);
            return;
        }

        try (FileInputStream stream = new FileInputStream(inputFile))
        {
            processStream(stream, remap);
        }
        catch (IOException e)
        {
            PortfolioLog.error(e);

            // if the file cannot be read at all, the rows of a previous read
            // are replaced by the error (failStream before each rethrow)

            // fallback for file names with umlaute on Linux: the file name
            // was decoded with a wrong system encoding; re-encode it so
            // that the path can be resolved (Java 21 rejects the old
            // "file://" URI workaround for non-ASCII names)
            byte[] ptext = inputFile.toString().getBytes(StandardCharsets.UTF_8);
            String str = new String(ptext, StandardCharsets.ISO_8859_1);

            Path path;
            try
            {
                path = Paths.get(str);
            }
            catch (IllegalArgumentException badPath)
            {
                PortfolioLog.error(badPath);
                failStream(e.getMessage() != null ? e.getMessage() : e.toString(), remap);
                throw e;
            }

            // the size limit also applies to the fallback path
            long size;
            try
            {
                size = Files.size(path);
            }
            catch (IOException | IllegalArgumentException ignore)
            {
                PortfolioLog.error(ignore);
                failStream(e.getMessage() != null ? e.getMessage() : e.toString(), remap);
                throw e;
            }

            if (size > MAX_FILE_SIZE)
            {
                failStream(MessageFormat.format(Messages.CSVImportFileTooLarge, MAX_FILE_SIZE_TEXT), remap);
                return;
            }

            try (InputStream stream = Files.newInputStream(path))
            {
                processStream(stream, remap);
            }
            catch (IOException readError)
            {
                PortfolioLog.error(readError);
                failStream(e.getMessage() != null ? e.getMessage() : e.toString(), remap);
                throw e;
            }
        }
    }

    private void mapToImportDefinition()
    {
        List<Field> list = new LinkedList<>(currentExtractor.getFields());

        for (Column column : columns)
        {
            column.setField(null);
            String normalizedColumnName = normalizeColumnName(trim(column.getLabel()));
            Iterator<Field> iter = list.iterator();
            while (iter.hasNext())
            {
                Field field = iter.next();

                if (field.getNormalizedNames().contains(normalizedColumnName))
                {
                    column.setField(field);

                    String value = getFirstNonEmptyValue(column);
                    column.setFormat(field.guessFormat(client, value));

                    iter.remove();
                    break;
                }

            }
        }
    }

    public List<Item> createItems(List<Exception> errors)
    {
        // the rows of a failed read only contain the message
        if (readError != null)
        {
            errors.add(new IOException(readError));
            return new ArrayList<>();
        }

        Map<String, Column> field2column = new HashMap<>();
        for (Column column : getColumns())
            if (column.getField() != null)
                field2column.put(column.getField().getCode(), column);

        return currentExtractor.extract(lineNumbers, values, field2column, errors);
    }

    /**
     * Finds the first value that is not empty for the given column.
     * 
     * @param column
     *            {@link Column}
     * @return value on success, else null
     */
    private static final int MAX_DATE_SAMPLES = 100;

    public String getFirstNonEmptyValue(Column column)
    {
        // for dates, prefer the first valid value: an invalid first date
        // ("31.02.2024") would otherwise guess a format that rejects the valid
        // dates of the column
        boolean isDate = column.getField() instanceof DateField;
        String first = null;
        // bounded: a column of placeholders ("N/A") must not be parsed for
        // every row of a large file
        int dateSamples = 0;

        int index = column.getColumnIndex();
        for (String[] rawValues : values)
        {
            // rows may be shorter than the header (or empty)
            if (index >= rawValues.length)
                continue;

            String value = rawValues[index];
            // check if value is set and is not empty (ignore whitespace)
            if ((value != null) && (!value.trim().isEmpty()))
            {
                // dates are trimmed like the import does
                if (!isDate)
                    return value;
                if (DateField.isValid(trim(value)))
                    return trim(value);
                if (first == null)
                    first = trim(value);
                if (++dateSamples >= MAX_DATE_SAMPLES)
                    break;
            }
        }
        return first;
    }

    /**
     * Normalizes the given column name for better matching to field names.
     * 
     * @param name
     *            name of the column
     * @return normalized name (upper case)
     */
    private static String normalizeColumnName(String name)
    {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < name.length(); i++)
        {
            // get uppercase character
            char c = Character.toUpperCase(name.charAt(i));
            // transform special characters (Ä->AE etc.)
            switch (c)
            {
                case 'Ä':
                    sb.append("AE"); //$NON-NLS-1$
                    break;
                case 'Ö':
                    sb.append("OE"); //$NON-NLS-1$
                    break;
                case 'Ü':
                    sb.append("UE"); //$NON-NLS-1$
                    break;
                case 'ß':
                    sb.append("SS"); //$NON-NLS-1$
                    break;
                case ' ':
                    // strip whitespace
                    break;
                default:
                    sb.append(c);
            }
        }
        return sb.toString();
    }

    public void addPropertyChangeListener(PropertyChangeListener listener)
    {
        propertyChangeSupport.addPropertyChangeListener(listener);
    }

    public void addPropertyChangeListener(String propertyName, PropertyChangeListener listener)
    {
        propertyChangeSupport.addPropertyChangeListener(propertyName, listener);
    }

    public void removePropertyChangeListener(PropertyChangeListener listener)
    {
        propertyChangeSupport.removePropertyChangeListener(listener);
    }
}
