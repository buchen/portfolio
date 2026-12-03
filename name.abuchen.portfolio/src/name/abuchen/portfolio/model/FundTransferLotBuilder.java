package name.abuchen.portfolio.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import name.abuchen.portfolio.money.Money;

/**
 * Builds the carried acquisition lots for a tax-neutral fund transfer.
 * <p>
 * The transfer itself has a current market value, but the target fund must keep
 * the source fund's original acquisition basis. This helper reconstructs the
 * open source lots FIFO-style and then maps the consumed source shares to the
 * target shares entered by the user.
 */
public final class FundTransferLotBuilder
{
    public record AvailableLot(LocalDate acquisitionDate, long shares, Money acquisitionValue,
                    String sourceTransactionUUID)
    {
    }

    /* package */ static final Comparator<PortfolioTransaction> BY_DATE_AND_HOLDINGS_ORDER = Comparator
                    .<PortfolioTransaction, LocalDate>comparing(t -> t.getDateTime().toLocalDate())
                    .thenComparingInt(FundTransferLotBuilder::intraDayBucket)
                    .thenComparing(t -> t.getDateTime().toLocalTime())
                    .thenComparingInt(FundTransferLotBuilder::holdingsOrder);

    private static final class OpenLot
    {
        private final LocalDate acquisitionDate;
        private final String sourceTransactionUUID;
        private long shares;
        private Money acquisitionValue;

        private OpenLot(LocalDate acquisitionDate, long shares, Money acquisitionValue, String sourceTransactionUUID)
        {
            this.acquisitionDate = acquisitionDate;
            this.shares = shares;
            this.acquisitionValue = acquisitionValue;
            this.sourceTransactionUUID = sourceTransactionUUID;
        }
    }

    private FundTransferLotBuilder()
    {
    }

    public static List<AvailableLot> getAvailableLots(Client client, Portfolio sourcePortfolio, Security sourceSecurity,
                    LocalDateTime transferDate)
    {
        return getAvailableLots(client, sourcePortfolio, sourceSecurity, transferDate, null);
    }

    public static List<AvailableLot> getAvailableLots(Client client, Portfolio sourcePortfolio, Security sourceSecurity,
                    LocalDateTime transferDate, FundTransferEntry ignoredEntry)
    {
        Set<CrossEntry> ignoredEntries = ignoredEntry != null ? Set.of(ignoredEntry) : Set.of();
        return collectOpenLots(client, sourcePortfolio, sourceSecurity, transferDate, ignoredEntries, null).stream()
                        .map(lot -> new AvailableLot(lot.acquisitionDate, lot.shares, lot.acquisitionValue,
                                        lot.sourceTransactionUUID))
                        .toList();
    }

    public static List<FundTransferEntry.CarriedLot> build(Client client, Portfolio sourcePortfolio,
                    Security sourceSecurity, LocalDateTime transferDate, long sourceShares, long targetShares,
                    String currencyCode)
    {
        return build(client, sourcePortfolio, sourceSecurity, transferDate, sourceShares, targetShares, currencyCode,
                        (FundTransferEntry) null);
    }

    public static List<FundTransferEntry.CarriedLot> build(Client client, Portfolio sourcePortfolio,
                    Security sourceSecurity, LocalDateTime transferDate, long sourceShares, long targetShares,
                    String currencyCode, FundTransferEntry ignoredEntry)
    {
        return build(client, sourcePortfolio, sourceSecurity, transferDate, sourceShares, targetShares,
                        ignoredEntry != null ? Set.of(ignoredEntry) : Set.of());
    }

    private static List<FundTransferEntry.CarriedLot> build(Client client, Portfolio sourcePortfolio,
                    Security sourceSecurity, LocalDateTime transferDate, long sourceShares, long targetShares,
                    Set<CrossEntry> ignoredEntries)
    {
        if (sourceShares <= 0 || targetShares <= 0)
            throw new IllegalArgumentException("source and target shares must be positive"); //$NON-NLS-1$

        List<OpenLot> openLots = collectOpenLots(client, sourcePortfolio, sourceSecurity, transferDate, ignoredEntries,
                        null);
        List<OpenLot> consumedLots = consume(openLots, sourceShares, true);

        if (targetShares < consumedLots.size())
            throw new IllegalArgumentException("target shares cannot be distributed across all carried lots"); //$NON-NLS-1$

        long allocatedTargetShares = 0;

        List<FundTransferEntry.CarriedLot> result = new ArrayList<>();
        for (int index = 0; index < consumedLots.size(); index++)
        {
            OpenLot consumed = consumedLots.get(index);

            boolean isLast = index == consumedLots.size() - 1;
            long remainingTargetShares = targetShares - allocatedTargetShares;
            long remainingLotsAfterThis = consumedLots.size() - 1L - index;

            // Share and money values are integer-scaled. Each carried lot must
            // remain strictly positive, reserving at least one target-share
            // unit per remaining lot while letting the final carried lot absorb
            // rounding so the persisted transfer matches the entered totals.
            long lotTargetShares;
            if (isLast)
            {
                lotTargetShares = remainingTargetShares;
            }
            else
            {
                long desired = proportional(consumed.shares, sourceShares, targetShares);
                long maxAllowed = remainingTargetShares - remainingLotsAfterThis;
                lotTargetShares = Math.max(1L, Math.min(desired, maxAllowed));
            }

            result.add(new FundTransferEntry.CarriedLot(consumed.acquisitionDate, consumed.shares, lotTargetShares,
                            consumed.acquisitionValue, consumed.sourceTransactionUUID));

            allocatedTargetShares += lotTargetShares;
        }

        return result;
    }

    private static List<OpenLot> collectOpenLots(Client client, Portfolio sourcePortfolio, Security sourceSecurity,
                    LocalDateTime transferDate, Set<CrossEntry> ignoredEntries,
                    PortfolioTransaction stopBeforeTransaction)
    {
        List<OpenLot> openLots = new ArrayList<>();
        LocalDate transferLocalDate = transferDate.toLocalDate();
        LocalTime transferLocalTime = transferDate.toLocalTime();
        boolean transferHasTime = !transferLocalTime.equals(LocalTime.MIDNIGHT);

        List<PortfolioTransaction> transactions = new ArrayList<>(sourcePortfolio.getTransactions());
        transactions.sort(BY_DATE_AND_HOLDINGS_ORDER);

        for (PortfolioTransaction transaction : transactions)
        {
            if (stopBeforeTransaction != null)
            {
                if (transaction.equals(stopBeforeTransaction)
                                || BY_DATE_AND_HOLDINGS_ORDER.compare(transaction, stopBeforeTransaction) > 0)
                    break;
            }
            else
            {
                var txDateTime = transaction.getDateTime();
                // Statement of Assets and portfolio snapshots are date-based.
                // The fund transfer dialog defaults new transactions to 00:00,
                // so date-only transfers include all transactions on that date,
                // while timed transfers exclude later timed transactions.
                if (txDateTime.toLocalDate().isAfter(transferLocalDate))
                    break;

                if (transferHasTime && txDateTime.toLocalDate().equals(transferLocalDate))
                {
                    int bucket = intraDayBucket(transaction);
                    if (bucket > 1 || (bucket == 1 && txDateTime.toLocalTime().isAfter(transferLocalTime)))
                        break;
                }
            }

            // When editing an existing transfer, rebuild the preview from the
            // portfolio state as if that transfer had not been recorded yet.
            var crossEntry = transaction.getCrossEntry();
            if (crossEntry != null && ignoredEntries.contains(crossEntry))
                continue;

            if (!sourceSecurity.equals(transaction.getSecurity()))
                continue;

            switch (transaction.getType())
            {
                case BUY:
                case DELIVERY_INBOUND:
                    addOpenLot(openLots, transaction.getDateTime().toLocalDate(), transaction.getShares(),
                                    requireValidAcquisitionValue(transaction.getMonetaryAmount()),
                                    transaction.getUUID());
                    break;
                case FUND_TRANSFER_IN:
                    addCarriedFundTransferLots(openLots, transaction);
                    break;
                case TRANSFER_IN:
                    addTransferredLots(client, openLots, transaction, ignoredEntries);
                    break;
                case FUND_TRANSFER_OUT:
                    consumeCarriedLots(openLots, transaction);
                    break;
                case SELL:
                case DELIVERY_OUTBOUND:
                case TRANSFER_OUT:
                    consume(openLots, transaction.getShares(), false);
                    break;
                default:
                    throw new UnsupportedOperationException();
            }
        }

        return openLots;
    }

    private static int intraDayBucket(PortfolioTransaction transaction)
    {
        if (!transaction.getDateTime().toLocalTime().equals(LocalTime.MIDNIGHT))
            return 1;

        return holdingsOrder(transaction) <= 2 ? 0 : 2;
    }

    private static int holdingsOrder(PortfolioTransaction transaction)
    {
        return switch (transaction.getType())
        {
            case BUY, DELIVERY_INBOUND -> 1;
            case TRANSFER_IN, FUND_TRANSFER_IN -> 2;
            case TRANSFER_OUT, FUND_TRANSFER_OUT -> 3;
            case SELL, DELIVERY_OUTBOUND -> 4;
        };
    }

    private static void addCarriedFundTransferLots(List<OpenLot> openLots, PortfolioTransaction transaction)
    {
        if (!(transaction.getCrossEntry() instanceof FundTransferEntry entry))
            throw new UnsupportedOperationException();

        for (FundTransferEntry.CarriedLot lot : entry.getCarriedLots())
        {
            if (lot.getAcquisitionDate() == null)
                throw new IllegalArgumentException("fund transfer lot acquisition date is missing"); //$NON-NLS-1$

            addOpenLot(openLots, lot.getAcquisitionDate(), lot.getTargetShares(),
                            requireValidAcquisitionValue(lot.getAcquisitionValue()), lot.getSourceTransactionUUID());
        }
    }

    private static void addTransferredLots(Client client, List<OpenLot> openLots, PortfolioTransaction transaction,
                    Set<CrossEntry> ignoredEntries)
    {
        if (!(transaction.getCrossEntry().getCrossOwner(transaction) instanceof Portfolio sourcePortfolio)
                        || !(transaction.getCrossEntry()
                                        .getCrossTransaction(transaction) instanceof PortfolioTransaction sourceTransferOut))
            throw new UnsupportedOperationException();

        Set<CrossEntry> transferIgnoredEntries = new HashSet<>(ignoredEntries);
        transferIgnoredEntries.add(transaction.getCrossEntry());

        List<OpenLot> sourceOpenLots = collectOpenLots(client, sourcePortfolio, transaction.getSecurity(),
                        sourceTransferOut.getDateTime(), transferIgnoredEntries, sourceTransferOut);
        List<OpenLot> transferredLots = consume(sourceOpenLots, transaction.getShares(), true);

        for (OpenLot lot : transferredLots)
            addOpenLot(openLots, lot.acquisitionDate, lot.shares, lot.acquisitionValue, lot.sourceTransactionUUID);
    }

    private static void addOpenLot(List<OpenLot> openLots, LocalDate acquisitionDate, long shares,
                    Money acquisitionValue, String sourceTransactionUUID)
    {
        if (shares <= 0)
            return;

        OpenLot newLot = new OpenLot(acquisitionDate, shares, acquisitionValue, sourceTransactionUUID);
        int insertAt = openLots.size();
        while (insertAt > 0 && openLots.get(insertAt - 1).acquisitionDate.isAfter(acquisitionDate))
            insertAt--;

        openLots.add(insertAt, newLot);
    }

    private static void consumeCarriedLots(List<OpenLot> openLots, PortfolioTransaction transaction)
    {
        if (!(transaction.getCrossEntry() instanceof FundTransferEntry entry) || entry.getCarriedLots().isEmpty())
        {
            consume(openLots, transaction.getShares(), false);
            return;
        }

        long totalConsumed = 0;
        for (FundTransferEntry.CarriedLot carriedLot : entry.getCarriedLots())
        {
            long requestedShares = carriedLot.getSourceShares();
            if (requestedShares <= 0)
                continue;

            consumeMatchingLots(openLots, carriedLot.getSourceTransactionUUID(), carriedLot.getAcquisitionDate(),
                            requestedShares);
            totalConsumed += requestedShares;
        }

        if (totalConsumed < transaction.getShares())
            consume(openLots, transaction.getShares() - totalConsumed, false);
    }

    private static void consumeMatchingLots(List<OpenLot> openLots, String sourceTransactionUUID,
                    LocalDate acquisitionDate, long shares)
    {
        long remaining = shares;

        if (sourceTransactionUUID != null && acquisitionDate != null)
            remaining = consumeWhere(openLots, remaining, lot -> sourceTransactionUUID.equals(lot.sourceTransactionUUID)
                            && acquisitionDate.equals(lot.acquisitionDate));

        if (remaining > 0 && sourceTransactionUUID != null)
            remaining = consumeWhere(openLots, remaining,
                            lot -> sourceTransactionUUID.equals(lot.sourceTransactionUUID));

        if (remaining > 0 && acquisitionDate != null)
            remaining = consumeWhere(openLots, remaining, lot -> acquisitionDate.equals(lot.acquisitionDate));

        if (remaining > 0)
            remaining = consumeWhere(openLots, remaining, lot -> true);

        if (remaining > 0)
            throw new IllegalArgumentException("not enough source shares for fund transfer"); //$NON-NLS-1$
    }

    private static long consumeWhere(List<OpenLot> openLots, long shares, Predicate<OpenLot> matcher)
    {
        long remaining = shares;
        for (OpenLot lot : new ArrayList<>(openLots))
        {
            if (remaining == 0)
                break;

            if (!matcher.test(lot))
                continue;

            long consumedShares = Math.min(remaining, lot.shares);
            consumeFromLot(openLots, lot, consumedShares, null);
            remaining -= consumedShares;
        }

        return remaining;
    }

    private static List<OpenLot> consume(List<OpenLot> openLots, long shares, boolean collect)
    {
        long remaining = shares;
        List<OpenLot> consumedLots = collect ? new ArrayList<>() : null;

        for (OpenLot lot : new ArrayList<>(openLots))
        {
            if (remaining == 0)
                break;

            long consumedShares = Math.min(remaining, lot.shares);
            consumeFromLot(openLots, lot, consumedShares, consumedLots);
            remaining -= consumedShares;
        }

        if (remaining > 0)
            throw new IllegalArgumentException("not enough source shares for fund transfer"); //$NON-NLS-1$

        return consumedLots != null ? consumedLots : List.of();
    }

    private static void consumeFromLot(List<OpenLot> openLots, OpenLot lot, long consumedShares,
                    List<OpenLot> consumedLots)
    {
        long consumedAmount = consumedShares == lot.shares ? lot.acquisitionValue.getAmount()
                        : proportional(consumedShares, lot.shares, lot.acquisitionValue.getAmount());

        if (consumedLots != null)
            consumedLots.add(new OpenLot(lot.acquisitionDate, consumedShares,
                            Money.of(lot.acquisitionValue.getCurrencyCode(), consumedAmount),
                            lot.sourceTransactionUUID));

        lot.shares -= consumedShares;
        lot.acquisitionValue = Money.of(lot.acquisitionValue.getCurrencyCode(),
                        lot.acquisitionValue.getAmount() - consumedAmount);
        if (lot.shares == 0)
            openLots.remove(lot);
    }

    private static Money requireValidAcquisitionValue(Money money)
    {
        if (money == null || money.getCurrencyCode() == null || money.getCurrencyCode().isBlank())
            throw new IllegalArgumentException("fund transfer lot acquisition value is missing"); //$NON-NLS-1$

        return money;
    }

    private static long proportional(long numerator, long denominator, long value)
    {
        return BigDecimal.valueOf(value) //
                        .multiply(BigDecimal.valueOf(numerator)) //
                        .divide(BigDecimal.valueOf(denominator), 0, RoundingMode.HALF_UP) //
                        .longValueExact();
    }
}
