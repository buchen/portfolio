package name.abuchen.portfolio.datatransfer.actions;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.datatransfer.DuplicatesWithinImport;
import name.abuchen.portfolio.datatransfer.Extractor;
import name.abuchen.portfolio.datatransfer.ImportAction;
import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.AccountTransferEntry;
import name.abuchen.portfolio.model.BuySellEntry;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.PortfolioTransferEntry;
import name.abuchen.portfolio.model.Transaction;
import name.abuchen.portfolio.model.Transaction.Unit;

public class DetectDuplicatesAction implements ImportAction
{
    /**
     * A transaction of the import together with the existing transactions it
     * is compared with.
     */
    private record Check(Transaction subject, List<? extends Transaction> transactions)
    {
    }

    /**
     * An item of the import which is matched one to one with the existing
     * transactions. The first check identifies the item when it is processed.
     */
    private record ImportedItem(Extractor.Item item, String sourceKey, int position, List<Check> checks)
    {
        Transaction key()
        {
            return checks.get(0).subject();
        }
    }

    /**
     * A possible assignment of an imported item to an existing transaction (or
     * the cross entry of an existing buy/sell or transfer).
     */
    private record Edge(ImportedItem item, Object existing, int sourceRank, int timeRank, String existingKey)
    {
    }

    /**
     * Order in which imported items are preferred: by input file, then by
     * position within the file. The order does not depend on the order in
     * which the files were read.
     */
    private static final Comparator<ImportedItem> IMPORTED_ITEM_ORDER = Comparator
                    .comparing(ImportedItem::sourceKey).thenComparingInt(ImportedItem::position);

    /**
     * Rank of an assignment: the same file name as the existing transaction
     * first, then the same time (rather than a transaction without time).
     */
    private static final Comparator<Edge> EDGE_RANK = Comparator.comparingInt(Edge::sourceRank) //
                    .thenComparingInt(Edge::timeRank);

    /**
     * Order in which assignments are preferred: by rank, then the fixed order
     * of the imported items and of the existing transactions.
     */
    private static final Comparator<Edge> EDGE_ORDER = EDGE_RANK //
                    .thenComparing(Edge::item, IMPORTED_ITEM_ORDER) //
                    .thenComparing(Edge::existingKey);

    /**
     * Records which existing transactions an item is compared with. It uses
     * the same accounts and portfolios as the later call to
     * {@link Extractor.Item#apply}.
     */
    private static class CheckCollector implements ImportAction
    {
        private List<Check> checks = List.of();

        /**
         * Returns the checks of the item, or an empty list if the item is no
         * transaction or cannot be applied (e.g. no matching account).
         */
        List<Check> collect(Extractor.Item item, Context context)
        {
            checks = List.of();
            try
            {
                item.apply(this, context);
            }
            catch (RuntimeException e)
            {
                // the item is compared with all existing transactions when it
                // is processed
                return List.of();
            }
            return checks;
        }

        @Override
        public Status process(AccountTransaction transaction, Account account)
        {
            checks = checksOf(transaction, account);
            return Status.OK_STATUS;
        }

        @Override
        public Status process(PortfolioTransaction transaction, Portfolio portfolio)
        {
            checks = checksOf(transaction, portfolio);
            return Status.OK_STATUS;
        }

        @Override
        public Status process(BuySellEntry entry, Account account, Portfolio portfolio)
        {
            checks = checksOf(entry, account, portfolio);
            return Status.OK_STATUS;
        }

        @Override
        public Status process(AccountTransferEntry entry, Account source, Account target)
        {
            checks = checksOf(entry, source);
            return Status.OK_STATUS;
        }

        @Override
        public Status process(PortfolioTransferEntry entry, Portfolio source, Portfolio target)
        {
            checks = checksOf(entry, source);
            return Status.OK_STATUS;
        }
    }

    private final Client client;

    /**
     * Result of the one to one assignment of imported items to existing
     * transactions, keyed by {@link ImportedItem#key()} (identity based):
     * {@code true} if the item is assigned to an existing transaction and
     * therefore a potential duplicate, {@code false} if not. Items without
     * entry are compared with all existing transactions.
     */
    private final Map<Transaction, Boolean> assignedToExisting;

    /**
     * Marks every imported transaction which matches an existing transaction.
     */
    public DetectDuplicatesAction(Client client)
    {
        this.client = client;
        this.assignedToExisting = Collections.emptyMap();
    }

    /**
     * Matches the imported items one to one with the existing transactions:
     * an existing transaction marks at most one imported item as potential
     * duplicate. Of n identical imported items, only as many are marked as
     * there are matching existing transactions.
     *
     * @param importedItems
     *            the items of the current import
     * @param context
     *            the context used to determine the account and portfolio of
     *            each item (as in {@link Extractor.Item#apply})
     * @param excluded
     *            items which do not take part in the assignment, e.g. items
     *            which cannot be imported because of errors, or duplicates
     *            within the import. They are marked if they match any existing
     *            transaction and do not use up an existing transaction.
     */
    public DetectDuplicatesAction(Client client, List<Extractor.Item> importedItems, Context context,
                    Predicate<Extractor.Item> excluded)
    {
        this.client = client;
        this.assignedToExisting = assignToExisting(importedItems, context, excluded);
    }

    /**
     * Assigns the imported items one to one to the existing transactions.
     * <p>
     * The assignment prefers an imported item with the same file name as the
     * existing transaction, then the same time, then the fixed order of input
     * file and position. It then assigns as many items as possible, so that no
     * existing transaction remains unused while an item matching it is not
     * marked. The result does not depend on the order of the items.
     */
    private static Map<Transaction, Boolean> assignToExisting(List<Extractor.Item> items, Context context,
                    Predicate<Extractor.Item> excluded)
    {
        var importedItems = importedItemsOf(items, context, excluded);

        Map<Object, String> existingKeys = new IdentityHashMap<>();
        List<Edge> edges = new ArrayList<>();
        for (var importedItem : importedItems)
            edges.addAll(edgesOf(importedItem, existingKeys));

        // the key of the existing transaction is only known once all edges
        // are collected (the smallest UUID of the transactions of a cross
        // entry)
        edges = edges.stream() //
                        .map(e -> new Edge(e.item(), e.existing(), e.sourceRank(), e.timeRank(),
                                        existingKeys.get(e.existing())))
                        .sorted(EDGE_ORDER) //
                        .toList();

        Map<ImportedItem, List<Object>> candidates = new IdentityHashMap<>();
        edges.forEach(e -> candidates.computeIfAbsent(e.item(), k -> new ArrayList<>()).add(e.existing()));

        Map<Object, ImportedItem> existingToItem = new IdentityHashMap<>();
        Set<ImportedItem> assigned = Collections.newSetFromMap(new IdentityHashMap<>());

        // first assign the preferred pairs
        for (var edge : edges)
        {
            if (assigned.contains(edge.item()) || existingToItem.containsKey(edge.existing()))
                continue;

            existingToItem.put(edge.existing(), edge.item());
            assigned.add(edge.item());
        }

        // then assign as many of the remaining items as possible by moving
        // already assigned items to other existing transactions
        importedItems.stream() //
                        .filter(item -> candidates.containsKey(item) && !assigned.contains(item)) //
                        .sorted(IMPORTED_ITEM_ORDER) //
                        .forEach(item -> {
                            if (reassign(item, candidates, existingToItem,
                                            Collections.newSetFromMap(new IdentityHashMap<>())))
                                assigned.add(item);
                        });

        Map<Transaction, Boolean> result = new IdentityHashMap<>();
        importedItems.forEach(item -> result.put(item.key(), assigned.contains(item)));
        return result;
    }

    /**
     * Collects the imported items which are matched with the existing
     * transactions.
     */
    private static List<ImportedItem> importedItemsOf(List<Extractor.Item> items, Context context,
                    Predicate<Extractor.Item> excluded)
    {
        var collector = new CheckCollector();
        Map<String, Integer> positions = new HashMap<>();
        List<ImportedItem> importedItems = new ArrayList<>();

        for (var item : items)
        {
            if (item.isFailure() || item.isSkipped() || excluded.test(item))
                continue;

            var checks = collector.collect(item, context);
            if (checks.isEmpty())
                continue;

            var sourceKey = Objects.requireNonNullElse(sourceKeyOf(item), ""); //$NON-NLS-1$
            var position = positions.merge(sourceKey, 1, Integer::sum);

            importedItems.add(new ImportedItem(item, sourceKey, position, checks));
        }

        return importedItems;
    }

    /**
     * Returns the possible assignments of the imported item: one per matching
     * existing transaction, with the best rank if the item matches the
     * existing transaction in several checks.
     */
    private static List<Edge> edgesOf(ImportedItem importedItem, Map<Object, String> existingKeys)
    {
        Map<Object, Edge> best = new IdentityHashMap<>();

        for (var check : importedItem.checks())
        {
            var subject = check.subject();

            for (var other : check.transactions())
            {
                if (!isEquivalentType(subject, other) || !isPotentialDuplicate(subject, other))
                    continue;

                var existing = other.getCrossEntry() != null ? other.getCrossEntry() : other;
                existingKeys.merge(existing, other.getUUID(), (a, b) -> a.compareTo(b) <= 0 ? a : b);

                var sourceRank = other.getSource() != null && other.getSource().equals(subject.getSource()) ? 0 : 1;
                var timeRank = hasTime(subject.getDateTime()) && hasTime(other.getDateTime()) ? 0 : 1;
                var edge = new Edge(importedItem, existing, sourceRank, timeRank, null);

                best.merge(existing, edge, (a, b) -> EDGE_RANK.compare(a, b) <= 0 ? a : b);
            }
        }

        return new ArrayList<>(best.values());
    }

    /**
     * Tries to assign the item to one of its existing transactions. If the
     * existing transaction is assigned already, tries to move that item to
     * another existing transaction (augmenting path).
     */
    private static boolean reassign(ImportedItem item, Map<ImportedItem, List<Object>> candidates,
                    Map<Object, ImportedItem> existingToItem, Set<Object> visited)
    {
        for (var existing : candidates.get(item))
        {
            if (!visited.add(existing))
                continue;

            var other = existingToItem.get(existing);
            if (other == null || reassign(other, candidates, existingToItem, visited))
            {
                existingToItem.put(existing, item);
                return true;
            }
        }

        return false;
    }

    /**
     * Returns the key identifying the input file of the item. If the item has
     * no {@link DuplicatesWithinImport#SOURCE_KEY}, the source (file name) is
     * used.
     */
    private static String sourceKeyOf(Extractor.Item item)
    {
        if (item.getData(DuplicatesWithinImport.SOURCE_KEY) instanceof String sourceKey)
            return sourceKey;

        return item.getSource();
    }

    private static List<Check> checksOf(AccountTransaction transaction, Account account)
    {
        return List.of(new Check(transaction, account.getTransactions()));
    }

    private static List<Check> checksOf(PortfolioTransaction transaction, Portfolio portfolio)
    {
        return List.of(new Check(transaction, portfolio.getTransactions()));
    }

    private static List<Check> checksOf(BuySellEntry entry, Account account, Portfolio portfolio)
    {
        return List.of(new Check(entry.getAccountTransaction(), account.getTransactions()),
                        new Check(entry.getPortfolioTransaction(), portfolio.getTransactions()));
    }

    private static List<Check> checksOf(AccountTransferEntry entry, Account source)
    {
        return List.of(new Check(entry.getSourceTransaction(), source.getTransactions()));
    }

    private static List<Check> checksOf(PortfolioTransferEntry entry, Portfolio source)
    {
        return List.of(new Check(entry.getTargetTransaction(), source.getTransactions()));
    }

    @Override
    public Status process(AccountTransaction transaction, Account account)
    {
        return checkExisting(checksOf(transaction, account));
    }

    @Override
    public Status process(PortfolioTransaction transaction, Portfolio portfolio)
    {
        return checkExisting(checksOf(transaction, portfolio));
    }

    @Override
    public Status process(BuySellEntry entry, Account account, Portfolio portfolio)
    {
        // search for a match in existing investment plan transactions
        var plans = client.getPlans();
        var i = plans.stream() //
                        .filter(p -> p.getSecurity() != null
                                        && p.getSecurity().equals(entry.getPortfolioTransaction().getSecurity()))
                        .iterator();
        while (i.hasNext())
        {
            var transactions = i.next().getTransactions();
            for (Transaction t : transactions)
            {
                // use portfolio transaction, because it contains the number of
                // shares
                if (isInvestmentPlanDuplicate(entry.getPortfolioTransaction(), t))
                    return new Status(Status.Code.WARNING, Messages.InvestmentPlanItemImportToolTip);
            }
        }

        return checkExisting(checksOf(entry, account, portfolio));
    }

    @Override
    public Status process(AccountTransferEntry entry, Account source, Account target)
    {
        return checkExisting(checksOf(entry, source));
    }

    @Override
    public Status process(PortfolioTransferEntry entry, Portfolio source, Portfolio target)
    {
        return checkExisting(checksOf(entry, source));
    }

    public Transaction findInvestmentPlanTransaction(Transaction subject, List<Transaction> transactions)
    {
        for (Transaction t : transactions)
        {
            // search investment plan transactions for potential duplicates
            if (isInvestmentPlanDuplicate(subject, t))
                return t;
        }
        return null;
    }

    /**
     * Checks the transactions against the existing transactions. Uses the one
     * to one assignment if the item was part of it, otherwise any matching
     * existing transaction marks the item as potential duplicate.
     */
    private Status checkExisting(List<Check> checks)
    {
        var assigned = assignedToExisting.get(checks.get(0).subject());
        if (assigned != null)
            return assigned.booleanValue() ? new Status(Status.Code.WARNING, Messages.LabelPotentialDuplicate)
                            : Status.OK_STATUS;

        for (var check : checks)
        {
            for (var other : check.transactions())
            {
                if (isEquivalentType(check.subject(), other) && isPotentialDuplicate(check.subject(), other))
                    return new Status(Status.Code.WARNING, Messages.LabelPotentialDuplicate);
            }
        }

        return Status.OK_STATUS;
    }

    /**
     * Returns true if both transactions have the same or an equivalent type
     * (e.g. buy and inbound delivery).
     */
    private static boolean isEquivalentType(Transaction subject, Transaction other)
    {
        if (subject instanceof AccountTransaction s && other instanceof AccountTransaction o)
            return equivalentTypesOf(s.getType()).contains(o.getType());
        else if (subject instanceof PortfolioTransaction s && other instanceof PortfolioTransaction o)
            return equivalentTypesOf(s.getType()).contains(o.getType());
        else
            return false;
    }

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

    private static boolean isPotentialDuplicate(Transaction subject, Transaction other)
    {
        // a transaction without date (see MissingTransactionDateCheck) is no
        // duplicate
        if (subject.getDateTime() == null || other.getDateTime() == null)
            return false;

        if (!other.getDateTime().toLocalDate().equals(subject.getDateTime().toLocalDate()))
            return false;

        if (!isSameTime(subject.getDateTime(), other.getDateTime()))
            return false;

        if (!other.getCurrencyCode().equals(subject.getCurrencyCode()))
            return false;

        if (other.getAmount() != subject.getAmount() && !hasEquivalentInterestAmount(subject, other))
            return false;

        if (other.getShares() != subject.getShares() && !hasMissingDividendShares(subject, other))
            return false;

        if (!Objects.equals(other.getSecurity(), subject.getSecurity())) // NOSONAR
            return false;

        return true;
    }

    /**
     * Returns true if both transactions have the same time with minute
     * precision (some documents state seconds, others do not) or if one of
     * them has no time. A time of midnight means that the document does not
     * state a time.
     */
    private static boolean isSameTime(LocalDateTime a, LocalDateTime b)
    {
        if (!hasTime(a) || !hasTime(b))
            return true;

        return a.truncatedTo(ChronoUnit.MINUTES).equals(b.truncatedTo(ChronoUnit.MINUTES));
    }

    /**
     * Returns true if the document states a time (i.e. the time is not
     * midnight).
     */
    private static boolean hasTime(LocalDateTime dateTime)
    {
        return !dateTime.toLocalTime().equals(LocalTime.MIDNIGHT);
    }

    private static boolean hasEquivalentInterestAmount(Transaction subject, Transaction other)
    {
        if (!(subject instanceof AccountTransaction accountTransaction)
                        || accountTransaction.getType() != AccountTransaction.Type.INTEREST)
            return false;

        long subjectTax = subject.getUnitSum(Unit.Type.TAX).getAmount();
        long otherTax = other.getUnitSum(Unit.Type.TAX).getAmount();
        return (subjectTax > 0 && otherTax == 0 && subject.getGrossValue().getAmount() == other.getAmount())
                        || (otherTax > 0 && subjectTax == 0 && other.getGrossValue().getAmount() == subject.getAmount());
    }

    private static boolean hasMissingDividendShares(Transaction subject, Transaction other)
    {
        return subject instanceof AccountTransaction accountTransaction
                        && accountTransaction.getType() == AccountTransaction.Type.DIVIDENDS
                        && (subject.getShares() == 0 || other.getShares() == 0);
    }

    /*
     * The other transaction is one generated by an investment plan, stored in
     * the client
     */
    private boolean isInvestmentPlanDuplicate(Transaction subject, Transaction other)
    {
        if (!other.getCurrencyCode().equals(subject.getCurrencyCode()))
            return false;

        if (!Objects.equals(other.getSecurity(), subject.getSecurity())) // NOSONAR
            return false;

        // amount might differ due to rounding - accept a difference of 1%
        long amount = subject.getAmount();
        if (amount * 1.01 < other.getAmount() || amount * 0.99 > other.getAmount())
            return false;

        LocalDateTime date = subject.getDateTime();
        // date can be up to five days after other's date (due to shifted
        // executions on weekends and holidays)
        if (date.isBefore(other.getDateTime()) || date.minusDays(5).isAfter(other.getDateTime()))
            return false;

        // number of shares might differ due to differing prices per share used
        // by investment plan
        // accept a difference of 10%
        long shares = subject.getShares();
        if (shares * 1.1 < other.getShares() || shares * 0.9 > other.getShares())
            return false;

        return true;
    }
}
