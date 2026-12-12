package name.abuchen.portfolio.datatransfer;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.AccountTransferEntry;
import name.abuchen.portfolio.model.BuySellEntry;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.PortfolioTransferEntry;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.Transaction;
import name.abuchen.portfolio.model.Transaction.Unit;

/**
 * Detects duplicates between the input files of one import, e.g. the same
 * document imported twice with different file names, or an account statement
 * and a purchase document describing the same transaction.
 * <p>
 * The detection consists of three parts:
 * <ul>
 * <li>Matching: which items describe the same transaction (see
 * {@link DuplicateKey}). Transactions with different times are different
 * transactions (see {@link #markDuplicates}).</li>
 * <li>Which copy to keep: a copy without import errors first, then the more
 * detailed document (see {@link #BY_DETAIL}), then a fixed order of input
 * file and position.</li>
 * <li>How many copies to keep: as many as the input file with the most
 * occurrences contains.</li>
 * </ul>
 * The result depends only on the set of items, not on the order in which the
 * files were read.
 */
public final class DuplicatesWithinImport
{
    /**
     * Key of the {@link Extractor.Item#getData(String) item data} holding a
     * value which uniquely identifies the input file the item was extracted
     * from (e.g. the absolute path). The file name stored as source of the
     * transaction is not unique if files with the same name from different
     * folders or archives are imported.
     */
    public static final String SOURCE_KEY = "sourceKey"; //$NON-NLS-1$

    /**
     * Prefers the more detailed document: more fee and tax units first, then a
     * gross value unit (forex). For example, a purchase document with fees and
     * taxes is kept rather than the account statement which only lists the
     * total. Amount and shares are equal within a group (see
     * {@link DuplicateKey}).
     */
    public static final Comparator<Extractor.Item> BY_DETAIL = Comparator
                    .comparingLong((Extractor.Item item) -> feeAndTaxUnitsOf(item)).reversed()
                    .thenComparing(item -> hasGrossValueUnit(item) ? 0 : 1);

    /**
     * Transactions which are compared with each other: same kind of
     * transaction (incl. equivalent types), date, currency, amount, shares and
     * security.
     * <p>
     * Amount and shares are compared exactly. The relaxed rules applied when
     * comparing with existing transactions (dividends without number of shares,
     * interest with and without taxes) do not apply within the import, because
     * they do not form distinct groups of identical transactions.
     */
    private record DuplicateKey(Set<?> types, LocalDate date, String currencyCode, long amount, long shares,
                    Security security)
    {
    }

    /**
     * An item of the import together with the input file it stems from, its
     * position within that file, the date and time of its transaction and
     * whether the import actions reported an error for it.
     */
    private record Candidate(Extractor.Item item, String sourceKey, int position, LocalDateTime dateTime,
                    boolean hasErrors)
    {
        /**
         * Returns true if the document states a time. A time of midnight means
         * that the document does not state a time.
         */
        boolean hasTime()
        {
            return !dateTime.toLocalTime().equals(LocalTime.MIDNIGHT);
        }

        /**
         * Returns the time with minute precision, because some documents state
         * seconds and others do not.
         */
        LocalDateTime timeInMinutes()
        {
            return dateTime.truncatedTo(ChronoUnit.MINUTES);
        }
    }

    /**
     * Fixed order of the candidates by input file and position within the
     * file.
     */
    private static final Comparator<Candidate> FILE_ORDER = Comparator.comparing(Candidate::sourceKey)
                    .thenComparingInt(Candidate::position);

    /**
     * Order in which the copies are kept: a copy without import errors first
     * (otherwise a usable copy could be marked as duplicate of a copy which
     * cannot be imported), then the more detailed document, then by input file
     * and position within the file.
     */
    private static final Comparator<Candidate> KEEP_ORDER = Comparator
                    .comparing(Candidate::hasErrors) //
                    .thenComparing(Candidate::item, BY_DETAIL) //
                    .thenComparing(Candidate::sourceKey) //
                    .thenComparingInt(Candidate::position);

    private static final DuplicatesWithinImport NONE = new DuplicatesWithinImport(Collections.emptyMap());

    /**
     * Duplicates (identity based) mapped to the kept copy from another input
     * file.
     */
    private final Map<Extractor.Item, Extractor.Item> duplicates;

    private DuplicatesWithinImport(Map<Extractor.Item, Extractor.Item> duplicates)
    {
        this.duplicates = duplicates;
    }

    /**
     * Returns an instance without any duplicates (e.g. if the import does not
     * identify the input files).
     */
    public static DuplicatesWithinImport none()
    {
        return NONE;
    }

    /**
     * Determines the duplicates within the given items. Items without input
     * file (neither {@link #SOURCE_KEY} nor source), items which are no
     * transactions and transactions without date are ignored.
     * <ul>
     * <li>If all occurrences of a transaction stem from the same input file,
     * none of them is a duplicate (a document can legitimately contain
     * identical transactions).</li>
     * <li>The input file with the most occurrences of a transaction determines
     * how many of them are kept - but not which ones.</li>
     * <li>Which ones are kept is determined by {@link #KEEP_ORDER}. Therefore
     * the kept transactions can stem from different input files, and
     * occurrences in the input file with the most occurrences can be marked as
     * duplicates.</li>
     * <li>Transactions with different times (minute precision) are different
     * transactions; a transaction without time can be the same as any other
     * one (see {@link #markDuplicates}).</li>
     * </ul>
     * All items are treated as importable, see
     * {@link #of(List, Predicate)}.
     */
    public static DuplicatesWithinImport of(List<Extractor.Item> items)
    {
        return of(items, item -> false);
    }

    /**
     * Determines the duplicates within the given items like {@link #of(List)},
     * but prefers to keep copies without import errors: if the more detailed
     * copy cannot be imported (e.g. because of an invalid gross value), the
     * other copy is kept. The number of kept copies does not change.
     *
     * @param hasErrors
     *            returns true if the import actions reported an error for the
     *            item
     */
    public static DuplicatesWithinImport of(List<Extractor.Item> items, Predicate<Extractor.Item> hasErrors)
    {
        Map<DuplicateKey, List<Candidate>> groups = new HashMap<>();
        Map<String, Integer> positions = new HashMap<>();

        for (var item : items)
        {
            // transactions without date are reported by the import actions
            // (CheckTransactionDateAction)
            var transaction = representativeTransactionOf(item);
            if (transaction == null || transaction.getDateTime() == null)
                continue;

            var sourceKey = sourceKeyOf(item);
            if (sourceKey == null)
                continue;

            var position = positions.merge(sourceKey, 1, Integer::sum);

            groups.computeIfAbsent(duplicateKeyOf(transaction), k -> new ArrayList<>())
                            .add(new Candidate(item, sourceKey, position, transaction.getDateTime(),
                                            hasErrors.test(item)));
        }

        Map<Extractor.Item, Extractor.Item> duplicates = new IdentityHashMap<>();

        for (var group : groups.values())
            markDuplicates(group, duplicates);

        return duplicates.isEmpty() ? NONE : new DuplicatesWithinImport(duplicates);
    }

    /**
     * Marks the duplicates within a group of identical transactions of the same
     * day.
     * <p>
     * Transactions with different times (compared with minute precision) are
     * different transactions. A transaction without time (midnight) can be the
     * same transaction as any other one.
     * <ul>
     * <li>Without times, the group keeps as many copies as the input file with
     * the most occurrences contains (see {@link #keepCopies}).</li>
     * <li>With times only, the same applies to each time.</li>
     * <li>If only some transactions have a time, see
     * {@link #keepCopiesOfExecutions}.</li>
     * </ul>
     */
    private static void markDuplicates(List<Candidate> group, Map<Extractor.Item, Extractor.Item> duplicates)
    {
        if (group.size() < 2)
            return;

        var withoutTime = group.stream().filter(c -> !c.hasTime()).toList();
        if (withoutTime.size() == group.size())
        {
            keepCopies(group, duplicates);
            return;
        }

        var byTime = group.stream().filter(Candidate::hasTime) //
                        .collect(Collectors.groupingBy(Candidate::timeInMinutes, TreeMap::new, Collectors.toList()));

        if (withoutTime.isEmpty())
            byTime.values().forEach(sameTime -> keepCopies(sameTime, duplicates));
        else
            keepCopiesOfExecutions(byTime.values(), withoutTime, maxOccurrencesPerSource(group), duplicates);
    }

    /**
     * Keeps as many candidates as the input file with the most occurrences
     * contains and maps the others to a kept copy from another input file.
     */
    private static void keepCopies(List<Candidate> candidates, Map<Extractor.Item, Extractor.Item> duplicates)
    {
        if (candidates.size() < 2)
            return;

        var numberToKeep = maxOccurrencesPerSource(candidates);

        var sorted = candidates.stream().sorted(KEEP_ORDER).toList();
        var kept = sorted.subList(0, numberToKeep);

        var index = 0;
        for (var duplicate : sorted.subList(numberToKeep, sorted.size()))
        {
            var others = kept.stream().filter(c -> !c.sourceKey().equals(duplicate.sourceKey())).toList();

            // at least one kept copy stems from another input file, otherwise
            // the input file of the duplicate would contain more occurrences
            // than are kept
            duplicates.put(duplicate.item(), others.get(index++ % others.size()).item());
        }
    }

    /**
     * Keeps one copy per execution if only some transactions of the group have
     * a time, e.g. an account statement without times and purchase documents
     * with times:
     * <ul>
     * <li>Each time is executed as often as the input file with the most
     * occurrences of that time contains. The n-th occurrence of an input file
     * belongs to the n-th execution of that time.</li>
     * <li>The group has at least as many executions as the input file with the
     * most occurrences in the whole group contains.</li>
     * <li>A transaction without time belongs to the first execution which has
     * no transaction from the same input file yet - executions with a time
     * first.</li>
     * </ul>
     * Each execution keeps its first copy by {@link #KEEP_ORDER}, e.g. the
     * more detailed document even if it does not state a time.
     */
    private static void keepCopiesOfExecutions(Collection<List<Candidate>> byTime, List<Candidate> withoutTime,
                    int numberOfExecutions, Map<Extractor.Item, Extractor.Item> duplicates)
    {
        List<List<Candidate>> executions = new ArrayList<>();

        for (var sameTime : byTime)
        {
            var first = executions.size();
            for (var i = 0; i < maxOccurrencesPerSource(sameTime); i++)
                executions.add(new ArrayList<>());

            Map<String, Integer> occurrences = new HashMap<>();
            sameTime.stream().sorted(FILE_ORDER).forEach(c -> {
                var index = occurrences.merge(c.sourceKey(), 1, Integer::sum) - 1;
                executions.get(first + index).add(c);
            });
        }

        while (executions.size() < numberOfExecutions)
            executions.add(new ArrayList<>());

        for (var candidate : withoutTime.stream().sorted(FILE_ORDER).toList())
        {
            // there is always such an execution: the input file contains at
            // most as many transactions as there are executions
            var execution = executions.stream()
                            .filter(e -> e.stream().noneMatch(c -> c.sourceKey().equals(candidate.sourceKey())))
                            .findFirst().orElseThrow();
            execution.add(candidate);
        }

        for (var execution : executions)
        {
            var sorted = execution.stream().sorted(KEEP_ORDER).toList();
            sorted.stream().skip(1).forEach(c -> duplicates.put(c.item(), sorted.get(0).item()));
        }
    }

    /**
     * Returns the largest number of candidates which stem from the same input
     * file.
     */
    private static int maxOccurrencesPerSource(List<Candidate> candidates)
    {
        Map<String, Integer> occurrencesPerSource = new HashMap<>();
        candidates.forEach(c -> occurrencesPerSource.merge(c.sourceKey(), 1, Integer::sum));
        return Collections.max(occurrencesPerSource.values());
    }

    /**
     * Returns the kept copy (from another input file) if the item is a
     * duplicate within the import.
     */
    public Optional<Extractor.Item> keptCopyOf(Extractor.Item item)
    {
        return Optional.ofNullable(duplicates.get(item));
    }

    /**
     * Returns true if the item is a duplicate of an item from another input
     * file of the import.
     */
    public boolean isDuplicate(Extractor.Item item)
    {
        return duplicates.containsKey(item);
    }

    /**
     * Returns the transaction of the item which is compared within the import
     * - the same transaction which is checked against the existing
     * transactions.
     */
    private static Transaction representativeTransactionOf(Extractor.Item item)
    {
        var subject = item.getSubject();

        if (subject instanceof AccountTransaction transaction)
            return transaction;
        else if (subject instanceof PortfolioTransaction transaction)
            return transaction;
        else if (subject instanceof BuySellEntry entry)
            return entry.getPortfolioTransaction();
        else if (subject instanceof AccountTransferEntry entry)
            return entry.getSourceTransaction();
        else if (subject instanceof PortfolioTransferEntry entry)
            return entry.getTargetTransaction();
        else
            return null;
    }

    /**
     * Returns the key identifying the input file of the item. If the item has
     * no {@link #SOURCE_KEY}, the source (file name) is used.
     */
    private static String sourceKeyOf(Extractor.Item item)
    {
        if (item.getData(SOURCE_KEY) instanceof String sourceKey)
            return sourceKey;

        return item.getSource();
    }

    /**
     * Returns the key which groups identical transactions (see
     * {@link DuplicateKey}).
     */
    private static DuplicateKey duplicateKeyOf(Transaction transaction)
    {
        Set<?> types;
        if (transaction instanceof AccountTransaction t)
            types = equivalentTypesOf(t.getType());
        else if (transaction instanceof PortfolioTransaction t)
            types = equivalentTypesOf(t.getType());
        else
            throw new IllegalArgumentException(transaction.getClass().getName());

        return new DuplicateKey(types, transaction.getDateTime().toLocalDate(), transaction.getCurrencyCode(),
                        transaction.getAmount(), transaction.getShares(), transaction.getSecurity());
    }

    /**
     * Returns the number of fee and tax units of the item.
     */
    private static long feeAndTaxUnitsOf(Extractor.Item item)
    {
        var transaction = representativeTransactionOf(item);
        if (transaction == null)
            return 0;

        return transaction.getUnits() //
                        .filter(u -> u.getType() == Unit.Type.FEE || u.getType() == Unit.Type.TAX) //
                        .count();
    }

    /**
     * Returns true if the item has a gross value unit (forex).
     */
    private static boolean hasGrossValueUnit(Extractor.Item item)
    {
        var transaction = representativeTransactionOf(item);
        return transaction != null && transaction.getUnit(Unit.Type.GROSS_VALUE).isPresent();
    }

    /**
     * Returns the account transaction types which are considered equivalent
     * (as in the comparison with existing transactions): deposit and inbound
     * transfer, removal and outbound transfer.
     */
    private static EnumSet<AccountTransaction.Type> equivalentTypesOf(AccountTransaction.Type type)
    {
        return switch (type)
        {
            case DEPOSIT, TRANSFER_IN -> EnumSet.of(AccountTransaction.Type.DEPOSIT,
                            AccountTransaction.Type.TRANSFER_IN);
            case REMOVAL, TRANSFER_OUT -> EnumSet.of(AccountTransaction.Type.REMOVAL,
                            AccountTransaction.Type.TRANSFER_OUT);
            default -> EnumSet.of(type);
        };
    }

    /**
     * Returns the portfolio transaction types which are considered equivalent
     * (as in the comparison with existing transactions): buy and inbound
     * delivery, sell and outbound delivery.
     */
    private static EnumSet<PortfolioTransaction.Type> equivalentTypesOf(PortfolioTransaction.Type type)
    {
        return switch (type)
        {
            case BUY, DELIVERY_INBOUND -> EnumSet.of(PortfolioTransaction.Type.BUY,
                            PortfolioTransaction.Type.DELIVERY_INBOUND);
            case SELL, DELIVERY_OUTBOUND -> EnumSet.of(PortfolioTransaction.Type.SELL,
                            PortfolioTransaction.Type.DELIVERY_OUTBOUND);
            default -> EnumSet.of(type);
        };
    }
}
