package name.abuchen.portfolio.snapshot.trades;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

import name.abuchen.portfolio.math.IRR;
import name.abuchen.portfolio.model.Adaptable;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.CostMethod;
import name.abuchen.portfolio.model.Named;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.TaxesAndFees;
import name.abuchen.portfolio.model.TransactionPair;
import name.abuchen.portfolio.money.CurrencyConverter;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.MoneyCollectors;
import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.snapshot.filter.ClientTransactionFilter;
import name.abuchen.portfolio.snapshot.filter.ReadOnlyPortfolio;
import name.abuchen.portfolio.snapshot.security.LazySecurityPerformanceSnapshot;
import name.abuchen.portfolio.snapshot.security.SnapshotCache;
import name.abuchen.portfolio.util.Dates;
import name.abuchen.portfolio.util.Interval;
import name.abuchen.portfolio.util.LazyValue;

public class Trade implements Adaptable
{
    private static LocalDateTime getEffectiveEntryDateTime(TransactionPair<PortfolioTransaction> pair)
    {
        PortfolioTransaction transaction = pair.getTransaction();
        if (transaction instanceof FundTransferCarriedTransaction carried)
            return carried.getAcquisitionDate().atStartOfDay();

        return transaction.getDateTime();
    }

    private static final class CollateralLot
    {
        private long shares;
        private double amount;

        private CollateralLot(long shares, double amount)
        {
            this.shares = shares;
            this.amount = amount;
        }
    }

    private final Security security;
    private final Portfolio portfolio;
    private LocalDateTime start;
    private LocalDateTime end;
    private final long shares;

    /**
     * Real closing transaction, or null for open trades. Set by the collector
     * because transaction type alone is ambiguous for short trades, and
     * {@link ClientTransactionFilter} requires the original object.
     */
    private PortfolioTransaction realClosingTransaction;

    private List<TransactionPair<PortfolioTransaction>> transactions = new ArrayList<>();

    private Money entryValue;
    private Money entryValueWithoutTaxesAndFees;
    private Money exitValue;
    private Money exitValueWithoutTaxesAndFees;
    private long holdingPeriod;
    private double irr;

    private LazyValue<Money> entryValueMovingAverage;
    private LazyValue<Money> entryValueMovingAverageWithoutTaxesAndFees;

    public Trade(Security security, Portfolio portfolio, long shares)
    {
        this.security = security;
        this.shares = shares;
        this.portfolio = portfolio;
    }

    public boolean isLong()
    {
        return transactions.get(0).getTransaction().getType().isPurchase();
    }

    /* package */ void calculate(Client client, CurrencyConverter converter, SnapshotCache snapshotCache)
    {
        boolean isLong = this.isLong();

        // for purchases, getMonetaryAmount() returns the value including taxes
        // and fees paid. Passing the converter applies the exchange rate
        // recorded on the transaction (if applicable) instead of the historical
        // rate of that day
        this.entryValue = transactions.stream() //
                        .filter(t -> t.getTransaction().getType().isPurchase() == isLong)
                        .map(t -> t.getTransaction().getMonetaryAmount(converter))
                        .collect(MoneyCollectors.sum(converter.getTermCurrency()));

        // for purchases, getGrossValue() returns the value without taxes and
        // fees paid
        this.entryValueWithoutTaxesAndFees = transactions.stream() //
                        .filter(t -> t.getTransaction().getType().isPurchase() == isLong)
                        .map(t -> t.getTransaction().getGrossValue(converter))
                        .collect(MoneyCollectors.sum(converter.getTermCurrency()));

        if (end != null)
        {
            // for sales, getMonetaryAmount() returns the sales proceeds with
            // (after) taxes and fees deducted
            this.exitValue = transactions.stream() //
                            .filter(t -> t.getTransaction().getType().isLiquidation() == isLong)
                            .map(t -> t.getTransaction().getMonetaryAmount(converter))
                            .collect(MoneyCollectors.sum(converter.getTermCurrency()));

            // for sales, getGrossValue() returns the sales proceeds without
            // (before) taxes and fees deducted
            this.exitValueWithoutTaxesAndFees = transactions.stream() //
                            .filter(t -> t.getTransaction().getType().isLiquidation() == isLong)
                            .map(t -> t.getTransaction().getGrossValue(converter))
                            .collect(MoneyCollectors.sum(converter.getTermCurrency()));

            this.holdingPeriod = Math.round(transactions.stream() //
                            .filter(t -> t.getTransaction().getType().isPurchase() == isLong)
                            .mapToLong(t -> t.getTransaction().getShares() * Dates.daysBetween(
                                            getEffectiveEntryDateTime(t).toLocalDate(), end.toLocalDate()))
                            .sum() / (double) shares);
        }
        else
        {
            LocalDate now = LocalDate.now();

            long marketValue = BigDecimal.valueOf(shares) //
                            .movePointLeft(Values.Share.precision()) //
                            .multiply(BigDecimal.valueOf(security.getSecurityPrice(now).getValue()), Values.MC)
                            .movePointLeft(Values.Quote.precisionDeltaToMoney()) //
                            .setScale(0, RoundingMode.HALF_UP).longValue();

            this.exitValue = converter.at(now).apply(Money.of(security.getCurrencyCode(), marketValue));
            this.exitValueWithoutTaxesAndFees = exitValue;

            this.holdingPeriod = Math.round(transactions.stream() //
                            .filter(t -> t.getTransaction().getType().isPurchase() == isLong)
                            .mapToLong(t -> t.getTransaction().getShares()
                                            * Dates.daysBetween(getEffectiveEntryDateTime(t).toLocalDate(), now))
                            .sum() / (double) shares);
        }

        // let's sort again because the list might not be sorted anymore due to
        // transfers
        Collections.sort(transactions, TransactionPair.BY_DATE);

        // Fund transfers display synthetic carried lots on the transfer date,
        // but trade start and holding period inherit the source lot's original
        // acquisition date.
        this.setStart(transactions.stream() //
                        .filter(t -> t.getTransaction().getType().isPurchase() == isLong)
                        .map(Trade::getEffectiveEntryDateTime).min(LocalDateTime::compareTo)
                        .orElse(transactions.get(0).getTransaction().getDateTime()));

        calculateIRR(converter);

        this.entryValueMovingAverage = new LazyValue<>(
                        () -> getMovingAverageCost(client, converter, snapshotCache, TaxesAndFees.INCLUDED));
        this.entryValueMovingAverageWithoutTaxesAndFees = new LazyValue<>(
                        () -> getMovingAverageCost(client, converter, snapshotCache, TaxesAndFees.NOT_INCLUDED));
    }

    private void calculateIRR(CurrencyConverter converter)
    {
        List<LocalDate> dates = new ArrayList<>();
        List<Double> values = new ArrayList<>();

        // need mutable variable within lambda below, using array workaround
        double[] totalCollateral = { 0 };
        double[] remainingCollateral = { 0 };
        Deque<CollateralLot> collateralLots = new ArrayDeque<>();

        transactions.stream() //
                        .sorted(Comparator.comparing(Trade::getEffectiveEntryDateTime)) //
                        .forEach(t -> {
            LocalDateTime effectiveDateTime = getEffectiveEntryDateTime(t);
            dates.add(effectiveDateTime.toLocalDate());

            double amount = t.getTransaction().getMonetaryAmount(converter).getAmount() / Values.Amount.divider();

            if (t.getTransaction().getType().isPurchase() == isLong())
            {
                if (!isLong())
                {
                    collateralLots.addLast(new CollateralLot(t.getTransaction().getShares(), amount));
                    totalCollateral[0] += amount;
                    remainingCollateral[0] += amount;
                }
                amount = -amount;
            }
            else if (!isLong())
            {
                double collateralReleased = releaseCollateral(collateralLots, t.getTransaction().getShares());
                remainingCollateral[0] = Math.max(0, remainingCollateral[0] - collateralReleased);

                // for short trade, for the closing transaction, we look
                // how much collateral we should return
                amount = collateralReleased - amount;
            }

            values.add(amount);
        });

        if (end == null)
        {
            dates.add(LocalDate.now());
            double amount = exitValue.getAmount() / Values.Amount.divider();
            if (!isLong())
                amount = remainingCollateral[0] - amount;
            values.add(amount);
        }

        if (!isLong())
        {
            LocalDate endDate;
            if (end == null)
                endDate = LocalDate.now();
            else
                endDate = end.toLocalDate();
            dates.add(endDate);
            values.add(totalCollateral[0]);
        }

        this.irr = IRR.calculate(dates, values);
    }

    private static double releaseCollateral(Deque<CollateralLot> lots, long sharesToCover)
    {
        double released = 0;
        long remainingShares = sharesToCover;

        while (remainingShares > 0 && !lots.isEmpty())
        {
            CollateralLot lot = lots.peekFirst();
            if (lot == null)
                break;

            if (remainingShares >= lot.shares)
            {
                released += lot.amount;
                remainingShares -= lot.shares;
                lots.removeFirst();
            }
            else if (lot.shares > 0)
            {
                double fraction = (double) remainingShares / (double) lot.shares;
                double partialAmount = lot.amount * fraction;
                released += partialAmount;
                lot.amount -= partialAmount;
                lot.shares -= remainingShares;
                remainingShares = 0;
            }
            else
            {
                lots.removeFirst();
            }
        }

        return released;
    }

    public Security getSecurity()
    {
        return security;
    }

    public Portfolio getPortfolio()
    {
        return portfolio instanceof ReadOnlyPortfolio p ? p.unwrap() : portfolio;
    }

    public Optional<LocalDateTime> getEnd()
    {
        return Optional.ofNullable(end);
    }

    /* package */ void setEnd(LocalDateTime end)
    {
        this.end = end;
    }

    /** Sets the original transaction that closed this trade. */
    /* package */ void setRealClosingTransaction(PortfolioTransaction transaction)
    {
        this.realClosingTransaction = transaction;
    }

    /**
     * Returns the original closing transaction, unlike
     * {@link #getClosingTransaction()}, which may return a split copy.
     */
    public Optional<PortfolioTransaction> getRealClosingTransaction()
    {
        return Optional.ofNullable(realClosingTransaction);
    }

    public LocalDateTime getStart()
    {
        return start;
    }

    /* package */ void setStart(LocalDateTime start)
    {
        this.start = start;
    }

    public long getShares()
    {
        return shares;
    }

    public List<TransactionPair<PortfolioTransaction>> getTransactions()
    {
        return transactions;
    }

    public TransactionPair<PortfolioTransaction> getLastTransaction()
    {
        // transactions have been sorted by calculate(), which is called once
        // after creation
        return transactions.get(transactions.size() - 1);
    }

    /**
     * Returns the transaction that closed the trade (if the trade is closed)
     */
    public Optional<TransactionPair<PortfolioTransaction>> getClosingTransaction()
    {
        return isClosed() ? Optional.of(transactions.get(transactions.size() - 1)) : Optional.empty();
    }

    public Money getEntryValue()
    {
        return entryValue;
    }

    /**
     * The moving average acquisition cost of the shares, or null when the
     * trade has none: a short position was never acquired. Every moving
     * average value of the trade is null together with this one.
     */
    public Money getEntryValueMovingAverage()
    {
        return entryValueMovingAverage.get();
    }

    public Money getEntryValueWithoutTaxesAndFees()
    {
        return entryValueWithoutTaxesAndFees;
    }

    /** @see #getEntryValueMovingAverage() for when this is null */
    public Money getEntryValueMovingAverageWithoutTaxesAndFees()
    {
        return entryValueMovingAverageWithoutTaxesAndFees.get();
    }

    public Money getExitValue()
    {
        return exitValue;
    }

    /**
     * The exit value without the taxes and fees of the closing transactions.
     * For an open trade this is identical to {@link #getExitValue()}: the exit
     * is a valuation at the current market price, and no charges have been
     * incurred.
     */
    public Money getExitValueWithoutTaxesAndFees()
    {
        return exitValueWithoutTaxesAndFees;
    }

    public Money getProfitLoss()
    {
        if (isLong())
            return exitValue.subtract(entryValue);
        else
            return entryValue.subtract(exitValue);
    }

    /** @see #getEntryValueMovingAverage() for when this is null */
    public Money getProfitLossMovingAverage()
    {
        var entry = entryValueMovingAverage.get();
        return entry != null ? exitValue.subtract(entry) : null;
    }

    public Money getProfitLossWithoutTaxesAndFees()
    {
        if (isLong())
            return exitValueWithoutTaxesAndFees.subtract(entryValueWithoutTaxesAndFees);
        else
            return entryValueWithoutTaxesAndFees.subtract(exitValueWithoutTaxesAndFees);
    }

    /** @see #getEntryValueMovingAverage() for when this is null */
    public Money getProfitLossMovingAverageWithoutTaxesAndFees()
    {
        var entry = entryValueMovingAverageWithoutTaxesAndFees.get();
        return entry != null ? exitValueWithoutTaxesAndFees.subtract(entry) : null;
    }

    public long getHoldingPeriod()
    {
        return holdingPeriod;
    }

    public double getIRR()
    {
        return irr;
    }

    public double getReturn()
    {
        if (isLong())
            return (exitValue.getAmount() / (double) entryValue.getAmount()) - 1;
        else
            return 1 - (exitValue.getAmount() / (double) entryValue.getAmount());
    }

    /**
     * @return NaN when the moving average acquisition cost is undefined
     * @see #getEntryValueMovingAverage()
     */
    public double getReturnMovingAverage()
    {
        var entry = entryValueMovingAverage.get();
        if (entry == null)
            return Double.NaN;
        return (exitValue.getAmount() / (double) entry.getAmount()) - 1;
    }

    /**
     * @brief Checks if the trade is closed
     * @return True if the trade has been closed, false otherwise
     */
    public boolean isClosed()
    {
        return this.getEnd().isPresent();
    }

    /**
     * @brief Checks if the trade made a net loss
     * @return True if the trade resulted in a net loss
     */
    public boolean isLoss()
    {
        return this.getProfitLoss().isNegative();
    }

    /**
     * @brief Check if the trade made a gross gross
     * @return True if the trade result in a gross loss
     */
    public boolean isGrossLoss()
    {
        return this.getProfitLossWithoutTaxesAndFees().isNegative();
    }

    @Override
    public <T> T adapt(Class<T> type)
    {
        if (type == Security.class || type == Named.class)
            return type.cast(security);
        else
            return null;
    }

    @Override
    public String toString()
    {
        return String.format("<Trade sh=%s %s %s -> %s %s>", //$NON-NLS-1$
                        shares, start, entryValue, end, exitValue);
    }

    private Money getMovingAverageCost(Client client, CurrencyConverter converter, SnapshotCache snapshotCache,
                    TaxesAndFees taxesAndFees)
    {
        // a position that was never acquired has no acquisition cost: for a
        // short trade the answer is "undefined", not a number the caller has
        // to know is meaningless

        if (!isLong())
            return null;

        var interval = Interval.of(LocalDate.MIN, realClosingTransaction != null
                        ? realClosingTransaction.getDateTime().toLocalDate()
                        : LocalDate.now());

        // open trades share one unfiltered snapshot across all securities

        var snapshot = snapshotCache.lookup(client, realClosingTransaction, converter, interval, () -> {

            // if a closing transaction is present, we need to calculate the
            // moving average costs based on all transactions before the closing
            // transaction

            Client filteredClient = realClosingTransaction != null
                            ? new ClientTransactionFilter(security, realClosingTransaction).filter(client)
                            : client;

            // the closing transaction may be dated after today
            return LazySecurityPerformanceSnapshot.createUncapped(filteredClient, converter, interval);
        });

        var r = snapshot.getRecord(security);
        if (r.isEmpty())
            return null;

        // the trade might be a partial liquidation, so we have to calculate
        // the moving average purchase value based on the number of shares
        // sold

        Money totalCosts = r.get().getCost(CostMethod.MOVING_AVERAGE, taxesAndFees);
        var totalShares = r.get().getSharesHeld();

        if (totalShares <= 0)
            return Money.of(totalCosts.getCurrencyCode(), 0);

        var cost = BigDecimal.valueOf(shares / (double) totalShares) //
                        .multiply(BigDecimal.valueOf(totalCosts.getAmount())) //
                        .setScale(0, RoundingMode.HALF_DOWN).longValue();

        return Money.of(totalCosts.getCurrencyCode(), cost);
    }
}
