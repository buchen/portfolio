package name.abuchen.portfolio.snapshot;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;

import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.money.CurrencyConverter;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.Values;

/**
 * Values a position in a security with a multiplier other than 1 at the
 * capital invested plus the profit or loss of the leveraged exposure:
 * <p/>
 * equity = capital + multiplier x shares x (price - entry price)
 * <p/>
 * The capital of a purchase is its gross value, i.e. the recorded amount
 * without fees and taxes (as for every other security). The entry price is the
 * historical quote of the security on the day of the purchase. Lots are
 * consumed first in, first out: a (partial) sale releases the capital of the
 * sold shares; the realized profit or loss is part of the sale amount.
 */
/* package */ final class EquityValuation
{
    private static final class Lot
    {
        private long shares;
        private BigDecimal capital;
        private final long entryPrice;

        /**
         * cost basis for the capital gains of a reporting period (in the term
         * currency); null until known
         */
        private BigDecimal basis;

        private Lot(long shares, BigDecimal capital, long entryPrice, BigDecimal basis)
        {
            this.shares = shares;
            this.capital = capital;
            this.entryPrice = entryPrice;
            this.basis = basis;
        }

        private BigDecimal equity(Security security, long price)
        {
            BigDecimal profitLoss = BigDecimal.valueOf(shares) //
                            .movePointLeft(Values.Share.precision())
                            .multiply(BigDecimal.valueOf(price - entryPrice), Values.MC)
                            .movePointLeft(Values.Quote.precisionDeltaToMoney())
                            .multiply(security.getMultiplier(), Values.MC);

            return capital.add(profitLoss);
        }
    }

    private EquityValuation()
    {
    }

    /* package */ static boolean isLeveraged(Security security)
    {
        return security != null && security.getMultiplier().compareTo(BigDecimal.ONE) != 0;
    }

    /**
     * Returns the equity of the position in the currency of the security.
     *
     * @param transactions
     *            the portfolio transactions that make up the position
     * @param price
     *            the price used for the valuation
     * @param converter
     *            converter with the currency of the security as term currency
     */
    /* package */ static long calculate(Security security, List<PortfolioTransaction> transactions, long price,
                    CurrencyConverter converter)
    {
        Deque<Lot> lots = new ArrayDeque<>();
        Deque<Lot> transferred = new ArrayDeque<>();

        for (PortfolioTransaction t : sort(transactions))
            apply(security, t, lots, transferred, converter);

        BigDecimal equity = BigDecimal.ZERO;

        for (Lot lot : lots)
            equity = equity.add(lot.equity(security, price));

        return equity.setScale(0, RoundingMode.HALF_UP).longValue();
    }

    /**
     * Returns the cost basis of the lots that are still open at the end of a
     * reporting period, in the term currency of the converter. Lots opened up
     * to the start of the period count with their equity at the start, lots
     * opened within the period with their capital.
     *
     * @param transactions
     *            the portfolio transactions up to the end of the period
     * @param start
     *            the start of the period
     * @param startPrice
     *            the price used for the valuation at the start
     */
    /* package */ static long calculateOpenBasis(Security security, List<PortfolioTransaction> transactions,
                    LocalDate start, long startPrice, CurrencyConverter converter)
    {
        CurrencyConverter securityConverter = converter.with(security.getCurrencyCode());

        Deque<Lot> lots = new ArrayDeque<>();
        Deque<Lot> transferred = new ArrayDeque<>();
        boolean rebased = false;

        for (PortfolioTransaction t : sort(transactions))
        {
            if (!rebased && t.getDateTime().toLocalDate().isAfter(start))
            {
                rebase(security, lots, start, startPrice, converter);
                rebased = true;
            }

            apply(security, t, lots, transferred, securityConverter);

            if (rebased)
            {
                for (Lot lot : lots)
                {
                    if (lot.basis == null)
                        lot.basis = BigDecimal.valueOf(Money.of(security.getCurrencyCode(),
                                        lot.capital.setScale(0, RoundingMode.HALF_UP).longValue())
                                        .with(converter.at(t.getDateTime())).getAmount());
                }
            }
        }

        if (!rebased)
            rebase(security, lots, start, startPrice, converter);

        BigDecimal basis = BigDecimal.ZERO;
        for (Lot lot : lots)
            basis = basis.add(lot.basis);

        return basis.setScale(0, RoundingMode.HALF_UP).longValue();
    }

    private static List<PortfolioTransaction> sort(List<PortfolioTransaction> transactions)
    {
        List<PortfolioTransaction> sorted = new ArrayList<>(transactions);
        sorted.sort(Comparator.comparing(PortfolioTransaction::getDateTime).thenComparingInt(EquityValuation::rank));
        return sorted;
    }

    /**
     * Purchases come first, then transfers out, then transfers in, then sales
     * if the transactions have the same date and time.
     */
    private static int rank(PortfolioTransaction t)
    {
        return switch (t.getType())
        {
            case BUY, DELIVERY_INBOUND -> 0;
            case TRANSFER_OUT -> 1;
            case TRANSFER_IN -> 2;
            default -> 3;
        };
    }

    private static void apply(Security security, PortfolioTransaction t, Deque<Lot> lots, Deque<Lot> transferred,
                    CurrencyConverter converter)
    {
        switch (t.getType())
        {
            case BUY, DELIVERY_INBOUND -> lots.add(open(security, t, t.getShares(), converter));
            case TRANSFER_OUT -> transferred.addAll(take(lots, t.getShares()));
            case TRANSFER_IN -> {
                List<Lot> moved = take(transferred, t.getShares());
                lots.addAll(moved);

                long missing = t.getShares() - moved.stream().mapToLong(l -> l.shares).sum();
                if (missing > 0)
                    lots.add(open(security, t, missing, converter));
            }
            case SELL, DELIVERY_OUTBOUND -> take(lots, t.getShares());
            default -> throw new UnsupportedOperationException();
        }
    }

    private static void rebase(Security security, Deque<Lot> lots, LocalDate start, long startPrice,
                    CurrencyConverter converter)
    {
        for (Lot lot : lots)
        {
            long equity = lot.equity(security, startPrice).setScale(0, RoundingMode.HALF_UP).longValue();
            lot.basis = BigDecimal.valueOf(
                            Money.of(security.getCurrencyCode(), equity).with(converter.at(start)).getAmount());
        }
    }

    private static Lot open(Security security, PortfolioTransaction t, long shares, CurrencyConverter converter)
    {
        BigDecimal capital = BigDecimal.valueOf(t.getGrossValue(converter).getAmount());
        if (shares != t.getShares())
            capital = capital.multiply(BigDecimal.valueOf(shares)).divide(BigDecimal.valueOf(t.getShares()),
                            Values.MC);

        long entryPrice = security.getSecurityPrice(t.getDateTime().toLocalDate()).getValue();
        if (entryPrice == 0L)
            entryPrice = t.getGrossPricePerShare(converter).getAmount();

        return new Lot(shares, capital, entryPrice, null);
    }

    private static List<Lot> take(Deque<Lot> lots, long shares)
    {
        List<Lot> taken = new ArrayList<>();
        long remaining = shares;

        while (remaining > 0 && !lots.isEmpty())
        {
            Lot lot = lots.peekFirst();

            if (lot.shares <= remaining)
            {
                lots.removeFirst();
                taken.add(lot);
                remaining -= lot.shares;
            }
            else
            {
                BigDecimal capital = lot.capital.multiply(BigDecimal.valueOf(remaining))
                                .divide(BigDecimal.valueOf(lot.shares), Values.MC);
                BigDecimal basis = lot.basis == null ? null
                                : lot.basis.multiply(BigDecimal.valueOf(remaining))
                                                .divide(BigDecimal.valueOf(lot.shares), Values.MC);
                taken.add(new Lot(remaining, capital, lot.entryPrice, basis));

                lot.shares -= remaining;
                lot.capital = lot.capital.subtract(capital);
                if (basis != null)
                    lot.basis = lot.basis.subtract(basis);
                remaining = 0;
            }
        }

        return taken;
    }
}
