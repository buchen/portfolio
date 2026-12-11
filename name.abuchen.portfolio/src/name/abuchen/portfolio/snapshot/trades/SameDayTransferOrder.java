package name.abuchen.portfolio.snapshot.trades;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.Function;

import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.PortfolioTransferEntry;
import name.abuchen.portfolio.model.Transaction;
import name.abuchen.portfolio.model.TransactionOwner;

/**
 * Moves a sale out of a portfolio in front of a transfer out of the same
 * portfolio on the same day. Typical case: the bank sells fractional shares
 * (for example to pay fees) and then transfers the remaining shares to another
 * depot. Otherwise the transfer takes the oldest lots by FIFO and the sale
 * consumes the newest ones.
 * <p>
 * The list must already be sorted by {@link TradeCollector.ByDateAndType} or
 * an equivalent comparator. This is a separate step because a comparator that
 * looks at the portfolios is not transitive.
 */
public final class SameDayTransferOrder
{
    private SameDayTransferOrder()
    {
    }

    /**
     * @param transaction
     *            returns the transaction of an item, or null for items without
     *            transaction (they are never moved and nothing is moved across
     *            them)
     */
    public static <T> void apply(List<T> items, Function<T, Transaction> transaction,
                    Function<T, TransactionOwner<?>> owner)
    {
        var start = 0;
        while (start < items.size())
        {
            var first = transaction.apply(items.get(start));
            if (first == null)
            {
                start++;
                continue;
            }

            var end = start + 1;
            while (end < items.size())
            {
                var tx = transaction.apply(items.get(end));
                if (tx == null || !isSameDay(first.getDateTime(), tx.getDateTime()))
                    break;
                end++;
            }

            if (end - start > 1)
                reorderDay(items.subList(start, end), transaction, owner);

            start = end;
        }
    }

    private static <T> void reorderDay(List<T> day, Function<T, Transaction> transaction,
                    Function<T, TransactionOwner<?>> owner)
    {
        var sources = new HashSet<Portfolio>();
        var targets = new HashSet<Portfolio>();

        for (var item : day)
        {
            var transfer = transferOf(transaction.apply(item));
            if (transfer != null)
            {
                sources.add(transfer.getSourcePortfolio());
                targets.add(transfer.getTargetPortfolio());
            }
        }

        // with chains or round trips (A to B and B to A) on one day, the order
        // cannot be derived from the portfolios
        if (sources.isEmpty() || sources.stream().anyMatch(targets::contains))
            return;

        var result = new ArrayList<>(day);

        for (var item : day)
        {
            var tx = transaction.apply(item);
            if (!(tx instanceof PortfolioTransaction ptx) || !isOutbound(ptx))
                continue;

            var portfolio = owner.apply(item);
            if (!sources.contains(portfolio))
                continue;

            // walk back to the earliest transfer out of the portfolio, but
            // never across an inbound into the portfolio: it may provide the
            // shares for the sale
            var index = result.indexOf(item);
            var target = -1;
            for (var ii = index - 1; ii >= 0; ii--)
            {
                var other = result.get(ii);
                var otherTx = transaction.apply(other);

                if (otherTx instanceof PortfolioTransaction otherPtx && isInbound(otherPtx)
                                && portfolio.equals(owner.apply(other)))
                    break;

                var transfer = transferOf(otherTx);
                if (transfer == null || !transfer.getSourcePortfolio().equals(portfolio))
                    continue;

                // if both have a time, the time decides and the transfer
                // stays in front of the sale
                if (hasTime(tx.getDateTime()) && hasTime(otherTx.getDateTime()))
                    break;

                target = ii;
            }

            if (target >= 0)
            {
                result.remove(index);
                result.add(target, item);
            }
        }

        for (var ii = 0; ii < result.size(); ii++)
            day.set(ii, result.get(ii));
    }

    private static PortfolioTransferEntry transferOf(Transaction tx)
    {
        if (tx instanceof PortfolioTransaction ptx
                        && (ptx.getType() == PortfolioTransaction.Type.TRANSFER_IN
                                        || ptx.getType() == PortfolioTransaction.Type.TRANSFER_OUT)
                        && ptx.getCrossEntry() instanceof PortfolioTransferEntry entry)
            return entry;

        return null;
    }

    private static boolean isOutbound(PortfolioTransaction tx)
    {
        return tx.getType() == PortfolioTransaction.Type.SELL
                        || tx.getType() == PortfolioTransaction.Type.DELIVERY_OUTBOUND;
    }

    private static boolean isInbound(PortfolioTransaction tx)
    {
        return tx.getType() == PortfolioTransaction.Type.BUY
                        || tx.getType() == PortfolioTransaction.Type.DELIVERY_INBOUND;
    }

    private static boolean isSameDay(LocalDateTime dt1, LocalDateTime dt2)
    {
        return dt1.toLocalDate().equals(dt2.toLocalDate());
    }

    private static boolean hasTime(LocalDateTime dt)
    {
        return dt.getHour() != 0 || dt.getMinute() != 0;
    }
}
