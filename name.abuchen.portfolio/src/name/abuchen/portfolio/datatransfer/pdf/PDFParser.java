package name.abuchen.portfolio.datatransfer.pdf;

import java.text.MessageFormat;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.datatransfer.DocumentContext;
import name.abuchen.portfolio.datatransfer.Extractor.Item;
import name.abuchen.portfolio.datatransfer.Extractor.SkippedItem;
import name.abuchen.portfolio.datatransfer.ImportAction;
import name.abuchen.portfolio.datatransfer.ImportAction.Context;
import name.abuchen.portfolio.datatransfer.ImportAction.Status;
import name.abuchen.portfolio.model.Annotated;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.TypedMap;

/* package */ final class PDFParser
{
    /**
     * This class handles the parsing of the individual types of documents as
     * issued by a particular bank.
     * <p>
     * Keyword patterns for positive and negative matches will be provided
     * through the constructors. Blocks of data to be parsed can be defined via
     * calls to {@link #addBlock(Block) addBlock}.
     */
    /* package */ static class DocumentType
    {
        private List<Pattern> mustInclude = new ArrayList<>();
        private List<Pattern> mustNotInclude = new ArrayList<>();

        private List<Block> blocks = new ArrayList<>();
        private DocumentContext context = new DocumentContext();

        private BiConsumer<DocumentContext, String[]> contextProvider;
        private Consumer<Transaction<DocumentContext>> contextBuilder;
        private Block[] contextRanges;

        public DocumentType(String mustInclude)
        {
            this.mustInclude.add(Pattern.compile(mustInclude));
        }

        public DocumentType(String mustInclude, Consumer<Transaction<DocumentContext>> contextBuilder)
        {
            this.mustInclude.add(Pattern.compile(mustInclude));
            this.contextBuilder = contextBuilder;
        }

        public DocumentType(String mustInclude, Block... contextRanges)
        {
            this.mustInclude.add(Pattern.compile(mustInclude));
            this.contextRanges = contextRanges;
        }

        public DocumentType(String mustInclude, String mustNotInclude,
                        Consumer<Transaction<DocumentContext>> contextBuilder)
        {
            this.mustInclude.add(Pattern.compile(mustInclude));
            this.mustNotInclude.add(Pattern.compile(mustNotInclude));
            this.contextBuilder = contextBuilder;
        }

        public DocumentType(String mustInclude, String mustNotInclude)
        {
            this.mustInclude.add(Pattern.compile(mustInclude));
            this.mustNotInclude.add(Pattern.compile(mustNotInclude));
        }

        public DocumentType(String mustInclude, BiConsumer<DocumentContext, String[]> contextProvider)
        {
            this.mustInclude.add(Pattern.compile(mustInclude));
            this.contextProvider = contextProvider;
        }

        public DocumentType(String mustInclude, String mustNotInclude,
                        BiConsumer<DocumentContext, String[]> contextProvider)
        {
            this.mustInclude.add(Pattern.compile(mustInclude));
            this.mustNotInclude.add(Pattern.compile(mustNotInclude));
            this.contextProvider = contextProvider;
        }

        public boolean matches(String text)
        {
            // Check if the text matches the mustInclude patterns
            for (Pattern pattern : mustInclude)
            {
                if (!pattern.matcher(text).find())
                    return false;
            }

            // Check if matches mustNotInclude to skip processing
            for (Pattern pattern : mustNotInclude)
            {
                if (pattern.matcher(text).find())
                    return false;
            }

            return true;
        }

        public void addBlock(Block block)
        {
            blocks.add(block);
        }

        public List<Block> getBlocks()
        {
            return blocks;
        }

        /**
         * Gets the current context for this parse run.
         *
         * @return current context map
         */
        public DocumentContext getCurrentContext()
        {
            return context;
        }

        public void parse(String filename, List<Item> items, String text)
        {
            // strip all carriage returns (as the CreateTextFromPDFHandle does
            // as well) and split into lines

            var lines = text.replace("\r", "").split("\\n"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

            // reset context and parse it from this file
            context.clear();
            parseContext(filename, context, lines);

            for (Block block : blocks)
                block.parse(filename, context, items, lines);
        }

        /**
         * Parses the current context.
         *
         * @param context
         *            context map
         * @param lines
         *            content lines of the file
         */
        private void parseContext(String filename, DocumentContext context, String[] lines)
        {
            // if a context provider is given call it, else parse the current
            // context in a subclass
            if (contextProvider != null)
            {
                contextProvider.accept(context, lines);
            }

            if (contextBuilder != null)
            {
                var builder = new Transaction<DocumentContext>() //
                                .subject(() -> context).wrap(ctx -> null);
                contextBuilder.accept(builder);
                builder.parse(filename, context, Collections.emptyList(), lines, 0, lines.length - 1);
            }

            if (contextRanges != null)
            {
                var items = new ArrayList<Item>();

                for (Block block : contextRanges)
                {
                    block.parse(filename, context, items, lines);
                }

                context.putType(new RangeAttributes(items.stream().map(i -> ((RangeItem) i).properties).toList()));
            }
        }
    }

    /**
     * Represents a continuous section of lines within a document, defined by
     * inclusive start and end line numbers.
     */
    /* package */ record LineSpan(int startLineNo, int endLineNo)
    {
    }

    /**
     * Defines how a document's lines are split into blocks. The default
     * implementation uses regex patterns to identify block boundaries.
     */
    @FunctionalInterface
    /* package */interface SplittingStrategy
    {
        List<LineSpan> split(String[] lines);
    }

    private static class PatternSplittingStrategy implements SplittingStrategy
    {
        private Pattern startsWith;
        private Pattern endsWith;

        public PatternSplittingStrategy(String startsWith, String endsWith)
        {
            this.startsWith = Pattern.compile(Objects.requireNonNull(startsWith));

            if (endsWith != null)
                this.endsWith = Pattern.compile(endsWith);
        }

        @Override
        public List<LineSpan> split(String[] lines)
        {
            // first: find the start of the blocks
            var blockStarts = new ArrayList<Integer>();

            for (var ii = 0; ii < lines.length; ii++)
            {
                var matcher = startsWith.matcher(lines[ii]);
                if (matcher.matches())
                    blockStarts.add(ii);
            }

            // second: convert to line spans including using the end block
            // pattern
            var spans = new ArrayList<LineSpan>();
            for (var ii = 0; ii < blockStarts.size(); ii++)
            {
                int startLine = blockStarts.get(ii);
                var endLine = ii + 1 < blockStarts.size() ? blockStarts.get(ii + 1) - 1 : lines.length - 1;

                // if an "endsWith" pattern exists, check if the block might end
                // earlier

                if (endsWith != null)
                {
                    endLine = findBlockEnd(lines, startLine, endLine);
                    if (endLine == -1)
                        continue;
                }
                spans.add(new LineSpan(startLine, endLine));
            }

            return spans;
        }

        private int findBlockEnd(String[] lines, int startLine, int endLine)
        {
            for (var lineNo = startLine; lineNo <= endLine; lineNo++)
            {
                var matcher = endsWith.matcher(lines[lineNo]);
                if (matcher.matches())
                    return lineNo;
            }

            return -1;
        }
    }

    /**
     * A Block defines a possibly-repeated region containing Sections of
     * information to be parsed. The start of a Block will be denoted through a
     * regular expression. The parser will search for occurrences of the Block
     * line-by-line until the end of the document is reached.
     */
    /* package */static class Block
    {
        private final SplittingStrategy strategy;
        private int maxSize = -1;
        private Transaction<?> transaction;

        /**
         * Creates a block that represents the whole file.
         */
        public Block()
        {
            this(lines -> List.of(new LineSpan(0, lines.length - 1)));
        }

        public Block(String startsWith)
        {
            this(Objects.requireNonNull(startsWith), null);
        }

        public Block(String startsWith, String endsWith)
        {
            this(new PatternSplittingStrategy(startsWith, endsWith));
        }

        public Block(SplittingStrategy strategy)
        {
            this.strategy = strategy;
        }

        /**
         * Sets the maximum number of lines matched to this block
         */
        public void setMaxSize(int maxSize)
        {
            this.maxSize = maxSize;
        }

        public void set(Transaction<?> transaction)
        {
            // validate transaction only after it has been constructed
            transaction.validate();

            this.transaction = transaction;
        }

        public Block asRange(Consumer<Section<Map<String, Object>>> builder)
        {
            var tx = new Transaction<Map<String, Object>>();
            tx.subject(() -> new HashMap<String, Object>());
            tx.wrap((t, c) -> new RangeItem(t));

            var section = tx.section();
            builder.accept(section);
            section.assign((t, v) -> {
                t.putAll(v);

                // we need to remember the start and end line numbers of the
                // block, but those are only available within the assign method.
                // Therefore we save them in the map as well.
                t.put(RangeAttributes.START, v.getStartLineNumber());
                t.put(RangeAttributes.END, v.getEndLineNumber());
            });

            this.transaction = tx;
            return this;
        }

        public void parse(String filename, DocumentContext documentContext, List<Item> items, String[] lines)
        {
            var blocks = strategy.split(lines);

            for (var block : blocks)
            {
                var startLine = block.startLineNo();
                var endLine = block.endLineNo();

                if (maxSize >= 0)
                {
                    // the endLine is included in the parsing -> remove one
                    // number
                    endLine = Math.min(endLine, startLine + maxSize - 1);
                }

                transaction.parse(filename, documentContext, items, lines, startLine, endLine);
            }
        }
    }

    /* package */ static class TransactionContext extends TypedMap
    {
        private static final long serialVersionUID = 1L;

        private String failureReason;
        private String skipReason;

        public String getFailureReason()
        {
            return failureReason;
        }

        public void markAsFailure(String reason)
        {
            this.failureReason = reason;
        }

        public String getSkipReason()
        {
            return skipReason;
        }

        public void skipTransaction(String reason)
        {
            this.skipReason = reason;
        }
    }

    /* package */static class Transaction<T>
    {
        private Supplier<T> supplier;
        private BiFunction<T, TransactionContext, Item> wrapper;
        private List<Section<T>> sections = new ArrayList<>();
        private List<Consumer<T>> concludes = new ArrayList<>();

        public Transaction<T> subject(Supplier<T> supplier)
        {
            this.supplier = supplier;
            return this;
        }

        public Section<T> section(String... attributes)
        {
            var section = new Section<>(this, attributes);
            sections.add(section);
            return section;
        }

        /**
         * The document must contain one of the sections. The sections are
         * matched in order of the definition and the first matching section is
         * used. If no section is matching, the parsing is aborted.
         */
        @SafeVarargs
        public final Transaction<T> oneOf(Function<Section<T>, Transaction<T>>... alternatives)
        {
            return internalOneOf(false, alternatives);
        }

        /**
         * The document must contain at most one of the sections. The sections
         * are matched in order of the definition and the first matching section
         * is used. If no section is matching, parsing continues with the next
         * sections.
         */
        @SafeVarargs
        public final Transaction<T> optionalOneOf(Function<Section<T>, Transaction<T>>... alternatives)
        {
            return internalOneOf(true, alternatives);
        }

        @SafeVarargs
        private final Transaction<T> internalOneOf(boolean isOptional,
                        Function<Section<T>, Transaction<T>>... alternatives)
        {
            List<Section<T>> subSections = new ArrayList<>();
            for (Function<Section<T>, Transaction<T>> function : alternatives)
            {
                var s = new Section<>(this, null);
                function.apply(s);
                subSections.add(s);
            }

            sections.add(new Section<>(this, null)
            {
                @Override
                /* package */ List<String> getIds()
                {
                    return subSections.stream().filter(s -> s.id != null).map(s -> s.id).toList();
                }

                @Override
                public void parse(String filename, DocumentContext documentContext, String[] lines, int lineNo,
                                int lineNoEnd, TransactionContext ctx, T target)
                {
                    List<String> errors = new ArrayList<>();

                    for (Section<T> section : subSections)
                    {
                        try
                        {
                            section.parse(filename, documentContext, lines, lineNo, lineNoEnd, ctx, target);

                            // if parsing was successful, then return
                            return;
                        }
                        catch (IllegalArgumentException ignore)
                        {
                            // try next sub-section
                            errors.add(ignore.getMessage());
                        }
                    }

                    if (!isOptional)
                        throw new IllegalArgumentException(MessageFormat.format(
                                        Messages.MsgErrorNoneOfSubSectionsMatched, String.valueOf(subSections.size()),
                                        String.join(";\n", errors), lineNo + 1, //$NON-NLS-1$
                                        lineNoEnd + 1));
                }
            });
            return this;
        }

        public Transaction<T> conclude(Consumer<T> conclude)
        {
            this.concludes.add(conclude);
            return this;
        }

        public Transaction<T> wrap(Function<T, Item> wrapper)
        {
            return wrap((t, c) -> wrapper.apply(t));
        }

        public Transaction<T> wrap(BiFunction<T, TransactionContext, Item> wrapper)
        {
            this.wrapper = wrapper;
            return this;
        }

        /* package */ void validate()
        {
            var sectionIds = new HashSet<String>();

            for (Section<T> section : this.sections)
            {
                for (String id : section.getIds())
                {
                    if (!sectionIds.add(id))
                        throw new IllegalArgumentException("duplicate section id " + id); //$NON-NLS-1$
                }
            }
        }

        public void parse(String filename, DocumentContext documentContext, List<Item> items, String[] lines,
                        int lineNoStart, int lineNoEnd)
        {
            var txContext = new TransactionContext();

            var target = supplier.get();

            for (Section<T> section : sections)
                section.parse(filename, documentContext, lines, lineNoStart, lineNoEnd, txContext, target);

            for (Consumer<T> conclude : concludes)
                conclude.accept(target);

            if (wrapper == null)
                throw new IllegalArgumentException("Wrapping function missing"); //$NON-NLS-1$

            var item = wrapper.apply(target, txContext);
            if (item != null)
            {
                // propagate failure marked on the context to the item
                var failureReason = txContext.getFailureReason();
                if (failureReason != null && item.getFailureMessage() == null)
                    item.setFailureMessage(failureReason);

                // if a skip reason was given, create a skipped item if needed
                var skipReason = txContext.getSkipReason();
                if (skipReason != null && !(item instanceof SkippedItem))
                    item = new SkippedItem(item, skipReason);

                items.add(item);
            }
        }
    }

    /* package */static class ParsedData implements Map<String, String>
    {
        private final Map<String, String> base;
        private final int startLineNumber;
        private final int endLineNumber;
        private final String fileName;
        private final TransactionContext txContext;

        private ParsedData(Map<String, String> base, int startLineNumber, int endLineNumber, String fileName,
                        TransactionContext txContext)
        {
            this.base = base;
            this.startLineNumber = startLineNumber;
            this.endLineNumber = endLineNumber;
            this.fileName = fileName;
            this.txContext = txContext;
        }

        public int getStartLineNumber()
        {
            return startLineNumber;
        }

        public int getEndLineNumber()
        {
            return endLineNumber;
        }

        public String getFileName()
        {
            return fileName;
        }

        /**
         * Returns the transactions context, a hash map that exist for as long
         * as one transaction is parsed. It can be used to exchange data between
         * sections.
         */
        public TransactionContext getTransactionContext()
        {
            return txContext;
        }

        public void skipTransaction(String reason)
        {
            txContext.skipTransaction(reason);
        }

        public void markAsFailure(String reason)
        {
            txContext.markAsFailure(reason);
        }

        @Override
        public String put(String key, String value)
        {
            return base.put(key, value);
        }

        @Override
        public int size()
        {
            return base.size();
        }

        @Override
        public boolean isEmpty()
        {
            return base.isEmpty();
        }

        @Override
        public boolean containsKey(Object key)
        {
            return base.containsKey(key);
        }

        @Override
        public boolean containsValue(Object value)
        {
            return base.containsValue(value);
        }

        @Override
        public String get(Object key)
        {
            return base.get(key);
        }

        @Override
        public String remove(Object key)
        {
            return base.remove(key);
        }

        @Override
        public void putAll(Map<? extends String, ? extends String> m)
        {
            base.putAll(m);
        }

        @Override
        public void clear()
        {
            base.clear();
        }

        @Override
        public Set<String> keySet()
        {
            return base.keySet();
        }

        @Override
        public Collection<String> values()
        {
            return base.values();
        }

        @Override
        public Set<Entry<String, String>> entrySet()
        {
            return base.entrySet();
        }
    }

    /* package */static class Section<T>
    {
        private String id;
        private boolean isOptional = false;
        private boolean isMultipleTimes = false;
        private Transaction<T> transaction;
        /** attributes extracted from regular pattern */
        private String[] attributes;
        /** attributes mixed in from the document context */
        private String[] documentAttributes;
        /** attributes mixed in from the document context optionally */
        private String[] documentAttributesOptionally;
        /** attributes mixed in from the document matched in the given range */
        private String[] rangeAttributes;

        private List<Pattern> pattern = new ArrayList<>();
        private BiConsumer<T, ParsedData> assignment;
        private UnaryOperator<String> linePreparation;

        public Section(Transaction<T> transaction, String[] attributes)
        {
            this.transaction = transaction;
            this.attributes = attributes;
        }

        public Section<T> id(String id)
        {
            this.id = id;
            return this;
        }

        /* package */ List<String> getIds()
        {
            return id != null ? List.of(id) : Collections.emptyList();
        }

        public Section<T> attributes(String... attributes)
        {
            this.attributes = attributes;
            return this;
        }

        public Section<T> documentContext(String... documentAttributes)
        {
            this.documentAttributes = documentAttributes;
            return this;
        }

        public Section<T> documentContextOptionally(String... documentAttributesOptionally)
        {
            this.documentAttributesOptionally = documentAttributesOptionally;
            return this;
        }

        public Section<T> documentRange(String... rangeAttributes)
        {
            this.rangeAttributes = rangeAttributes;
            return this;
        }

        public Section<T> optional()
        {
            this.isOptional = true;
            return this;
        }

        public Section<T> multipleTimes()
        {
            this.isMultipleTimes = true;
            return this;
        }

        public Section<T> find(String string)
        {
            pattern.add(Pattern.compile("^" + string + "$")); //$NON-NLS-1$ //$NON-NLS-2$
            return this;
        }

        public Section<T> match(String regex)
        {
            pattern.add(Pattern.compile(regex));
            return this;
        }

        public Section<T> prepareLine(UnaryOperator<String> function)
        {
            this.linePreparation = function;
            return this;
        }

        public Transaction<T> assign(BiConsumer<T, ParsedData> assignment)
        {
            this.assignment = assignment;
            return transaction;
        }

        public void parse(String filename, DocumentContext documentContext, String[] lines, int lineNo, int lineNoEnd,
                        TransactionContext txContext, T target)
        {
            if (assignment == null)
                throw new IllegalArgumentException("Assignment function missing"); //$NON-NLS-1$

            Map<String, String> values = new HashMap<>();

            var patternNo = 0;
            var sectionFoundAtLeastOnce = false;
            for (var ii = lineNo; ii <= lineNoEnd; ii++)
            {
                var p = pattern.get(patternNo);
                var line = lines[ii];
                if (linePreparation != null)
                    line = linePreparation.apply(line);
                var m = p.matcher(line);

                if (m.matches())
                {

                    // extract attributes
                    extractAttributes(values, p, m);

                    // next pattern?
                    patternNo++;
                    if (patternNo >= pattern.size())
                    {
                        // all pattern matched:

                        if (values.size() != attributes.length)
                            throw new IllegalArgumentException(MessageFormat.format(
                                            Messages.MsgErrorMissingValueMatches, values.keySet().toString(),
                                            Arrays.toString(attributes), filename, lineNo + 1, lineNoEnd + 1));

                        // enrich extracted values with context values
                        if (documentAttributes != null)
                        {
                            for (String attribute : documentAttributes)
                            {
                                if (!documentContext.containsKey(attribute))
                                {
                                    throw new IllegalArgumentException(MessageFormat.format(
                                                    Messages.MsgErrorMissingValueMatches, values.keySet().toString(),
                                                    attribute, filename, lineNo + 1, lineNoEnd + 1));
                                }

                                values.put(attribute, documentContext.get(attribute));
                            }
                        }

                        // enrich extracted values with context values
                        // (Optionally)
                        if (documentAttributesOptionally != null)
                        {
                            for (String attribute : documentAttributesOptionally)
                            {
                                if (documentContext.containsKey(attribute))
                                    values.put(attribute, documentContext.get(attribute));
                            }
                        }

                        // enrich extracted values with range values
                        if (rangeAttributes != null)
                        {
                            var ranges = documentContext.getType(RangeAttributes.class)
                                            .orElseThrow(() -> new IllegalArgumentException(
                                                            "In order to use range attribute, you must add range blocks to the document type")); //$NON-NLS-1$

                            // if the section is marked as optional, then also
                            // do not require all range attributes to be
                            // available
                            var allAvailable = true;
                            for (String attribute : rangeAttributes)
                            {
                                var value = ranges.find(attribute, lineNo);
                                if (value.isEmpty())
                                {
                                    if (isOptional)
                                        allAvailable = false;
                                    else
                                        // if the section is not optional, then
                                        // fail early with the missing attribute
                                        throw new IllegalArgumentException(
                                                        MessageFormat.format(Messages.MsgErrorMissingValueMatches,
                                                                        values.keySet().toString(), attribute, filename,
                                                                        lineNo + 1, lineNoEnd + 1));
                                }
                                else
                                {
                                    values.put(attribute, value.get());
                                }
                            }

                            if (!allAvailable)
                                break;
                        }

                        assignment.accept(target, new ParsedData(values, lineNo, lineNoEnd, filename, txContext));

                        // if there might be multiple occurrences that match,
                        // the found values need to be added and the search
                        // continues through all lines with the same patterns
                        if (isMultipleTimes)
                        {
                            // continue searching with first pattern
                            sectionFoundAtLeastOnce = true;
                            patternNo = 0;
                        }
                        else
                        {
                            break;
                        }
                    }
                }
            }

            if (patternNo < pattern.size() && !sectionFoundAtLeastOnce && !isOptional) //
                throw new IllegalArgumentException( //
                                Arrays.toString(attributes) + " " + MessageFormat.format( //$NON-NLS-1$
                                                Messages.MsgErrorNotAllPatternMatched, //
                                                patternNo, pattern.size(), id != null ? id : pattern.toString(), //
                                                filename, //
                                                lineNo + 1, lineNoEnd + 1));
        }

        private void extractAttributes(Map<String, String> values, Pattern p, Matcher m)
        {
            for (String attribute : attributes)
            {
                if (p.pattern().contains("<" + attribute + ">")) //$NON-NLS-1$ //$NON-NLS-2$
                {
                    var v = m.group(attribute);
                    if (v != null)
                        values.put(attribute, v);
                }
            }
        }
    }

    /**
     * Helper class injected into the document context that keeps a list of
     * attribute maps including the start and end line number. Used to find
     * attributes which are valid in the given range.
     */
    private static class RangeAttributes
    {
        private static final String START = "$start"; //$NON-NLS-1$
        private static final String END = "$end"; //$NON-NLS-1$

        private List<Map<String, Object>> items;

        public RangeAttributes(List<Map<String, Object>> items)
        {
            this.items = items;
        }

        public Optional<String> find(String property, int lineNumber)
        {
            for (Map<String, Object> item : items)
            {
                var value = item.get(property);
                if (value == null)
                    continue;

                var start = (int) item.get(START);
                var end = (int) item.get(END);

                if (lineNumber >= start && lineNumber <= end)
                    return Optional.of(value.toString());
            }

            return Optional.empty();
        }

    }

    private static class RangeItem extends Item
    {
        private Map<String, Object> properties;

        public RangeItem(Map<String, Object> properties)
        {
            this.properties = properties;
        }

        @Override
        public Annotated getSubject()
        {
            throw new UnsupportedOperationException();
        }

        @Override
        public Security getSecurity()
        {
            throw new UnsupportedOperationException();
        }

        @Override
        public void setSecurity(Security security)
        {
            throw new UnsupportedOperationException();
        }

        @Override
        public String getTypeInformation()
        {
            throw new UnsupportedOperationException();
        }

        @Override
        public LocalDateTime getDate()
        {
            throw new UnsupportedOperationException();
        }

        @Override
        public void setNote(String note)
        {
            throw new UnsupportedOperationException();
        }

        @Override
        public Status apply(ImportAction action, Context context)
        {
            throw new UnsupportedOperationException();
        }

    }

    private PDFParser()
    {

    }
}
