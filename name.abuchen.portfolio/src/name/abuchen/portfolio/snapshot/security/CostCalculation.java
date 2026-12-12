package name.abuchen.portfolio.snapshot.security;

import java.text.MessageFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.PortfolioLog;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.CostMethod;
import name.abuchen.portfolio.model.FundTransferEntry;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.TaxesAndFees;
import name.abuchen.portfolio.model.Transaction.Unit;
import name.abuchen.portfolio.model.TransactionOwner;
import name.abuchen.portfolio.money.CurrencyConverter;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.snapshot.SecurityPosition;
import name.abuchen.portfolio.snapshot.trail.TrailRecord;

/* package */class CostCalculation extends Calculation
{
    public record CostCalculationResult(long sharesHeld, Money fifoCost, TrailRecord fifoCostTrail, Money netFifoCost,
                    Money movingAverageCost, Money netMovingAverageCost, Money fees, Money taxes)
    {
    }

    private static class LineItem
    {
        private TransactionOwner<?> owner;
        private long shares;
        private long grossAmount;
        private long netAmount;

        private final TrailRecord trail;

        /**
         * Holds the original number of shares (of the transaction). The
         * original shares are needed to calculate fractions if the transaction
         * is split up multiple times
         */
        private final long originalShares;

        private final LocalDate fifoDate;
        private final LocalDate acquisitionDate;
        private final String sourceTransactionUUID;

        public LineItem(TransactionOwner<?> owner, long shares, long grossAmount, long netAmount, TrailRecord trail,
                        LocalDate fifoDate, LocalDate acquisitionDate, String sourceTransactionUUID)
        {
            this.owner = owner;
            this.shares = shares;
            this.grossAmount = grossAmount;
            this.netAmount = netAmount;
            this.trail = trail;
            this.originalShares = shares;
            this.fifoDate = fifoDate;
            this.acquisitionDate = acquisitionDate;
            this.sourceTransactionUUID = sourceTransactionUUID;
        }
    }

    private List<LineItem> fifo = new ArrayList<>();

    private long movingRelativeCost = 0;
    private long movingRelativeNetCost = 0;
    private long heldShares = 0;

    private long fees;
    private long taxes;

    @Override
    public void visit(CurrencyConverter converter, CalculationLineItem.ValuationAtStart item)
    {
        Money valuation = item.getValue();
        SecurityPosition position = item.getSecurityPosition().orElseThrow(IllegalArgumentException::new);

        long amount = converter.convert(item.getDateTime(), valuation).getAmount();

        TrailRecord trail = TrailRecord.ofPosition(item.getDateTime().toLocalDate(), (Portfolio) item.getOwner(),
                        position);

        if (!getTermCurrency().equals(valuation.getCurrencyCode()))
            trail = trail.convert(Money.of(getTermCurrency(), amount),
                            converter.getRate(item.getDateTime(), valuation.getCurrencyCode()));

        fifo.add(new LineItem(item.getOwner(), position.getShares(), amount, amount, trail,
                        item.getDateTime().toLocalDate(), null, null));
        movingRelativeCost += amount;
        movingRelativeNetCost += amount;
        heldShares += position.getShares();
    }

    @Override
    public void visit(CurrencyConverter converter, CalculationLineItem.TransactionItem item, PortfolioTransaction t)
    {
        long fee = t.getUnitSum(Unit.Type.FEE, converter).getAmount();
        long tax = t.getUnitSum(Unit.Type.TAX, converter).getAmount();
        fees += fee;
        taxes += tax;

        switch (t.getType())
        {
            case BUY:
            case DELIVERY_INBOUND:
                long grossAmount = t.getMonetaryAmount(converter).getAmount();
                long netAmount = t.getGrossValue(converter).getAmount();

                TrailRecord trail = TrailRecord.ofTransaction(t);
                if (!getTermCurrency().equals(t.getCurrencyCode()))
                    trail = trail.convert(Money.of(getTermCurrency(), grossAmount),
                                    converter.getRate(t.getDateTime(), t.getCurrencyCode()));

                LocalDate purchaseDate = t.getDateTime().toLocalDate();
                insertIntoFifo(new LineItem(item.getOwner(), t.getShares(), grossAmount, netAmount, trail, purchaseDate,
                                purchaseDate, t.getUUID()));
                movingRelativeCost += grossAmount;
                movingRelativeNetCost += netAmount;
                heldShares += t.getShares();
                break;

            case SELL:
            case DELIVERY_OUTBOUND:
                reduceMovingAverage(t.getShares());

                long sold = consumeFifoShares(item.getOwner(), t.getShares(), null, null);
                if (sold > 0)
                {
                    // FIXME Oops. More sold than bought.
                    PortfolioLog.warning(MessageFormat.format(Messages.MsgNegativeHoldingsDuringFIFOCostCalculation,
                                    Values.Share.format(sold), t.getSecurity().getName(),
                                    Values.DateTime.format(t.getDateTime())));
                }

                break;

            case FUND_TRANSFER_OUT:
                reduceMovingAverage(t.getShares());

                long missing = removeFifoForFundTransferOut(item.getOwner(), t);
                if (missing > 0)
                {
                    // FIXME Oops. More moved than available.
                    PortfolioLog.warning(MessageFormat.format(Messages.MsgNegativeHoldingsDuringFIFOCostCalculation,
                                    Values.Share.format(missing), t.getSecurity().getName(),
                                    Values.DateTime.format(t.getDateTime())));
                }

                break;

            case FUND_TRANSFER_IN:
                // Fund transfer amounts are market values at conversion time.
                // The target FIFO cost must use carried acquisition lots so no
                // taxable gain is realized during the transfer.
                if (!(t.getCrossEntry() instanceof FundTransferEntry entry))
                    throw new UnsupportedOperationException();

                for (FundTransferEntry.CarriedLot lot : entry.getCarriedLots())
                {
                    LocalDate acquisitionDate = lot.getAcquisitionDate();
                    LocalDate effectiveDate = acquisitionDate != null ? acquisitionDate : t.getDateTime().toLocalDate();

                    long carriedAmount = converter.convert(effectiveDate.atStartOfDay(), lot.getAcquisitionValue())
                                    .getAmount();

                    TrailRecord lotTrail = TrailRecord.ofTransaction(t);
                    if (!getTermCurrency().equals(lot.getAcquisitionValue().getCurrencyCode()))
                        lotTrail = lotTrail.convert(Money.of(getTermCurrency(), carriedAmount),
                                        converter.getRate(effectiveDate.atStartOfDay(),
                                                        lot.getAcquisitionValue().getCurrencyCode()));

                    insertIntoFifo(new LineItem(item.getOwner(), lot.getTargetShares(), carriedAmount, carriedAmount,
                                    lotTrail, effectiveDate, acquisitionDate, lot.getSourceTransactionUUID()));
                    movingRelativeCost += carriedAmount;
                    movingRelativeNetCost += carriedAmount;
                    heldShares += lot.getTargetShares();
                }
                break;

            case TRANSFER_IN:
                long moved = t.getShares();

                TransactionOwner<?> source = t.getCrossEntry().getCrossOwner(t);

                // iterate on copy b/c underlying list can be changed
                for (LineItem entry : new ArrayList<>(fifo))
                {
                    if (moved <= 0)
                        break;

                    if (!entry.owner.equals(source))
                        continue;

                    if (entry.shares == 0)
                        continue;

                    long n = Math.min(moved, entry.shares);

                    if (n == entry.shares)
                    {
                        // if all shares are moved, simply re-assign owner of
                        // the shares
                        entry.owner = item.getOwner();
                    }
                    else
                    {
                        long transferredGrossAmount = Math.round(n / (double) entry.shares * entry.grossAmount);
                        long transferredNetAmount = Math.round(n / (double) entry.shares * entry.netAmount);

                        LineItem transfer = new LineItem(item.getOwner(), //
                                        n, //
                                        transferredGrossAmount, //
                                        transferredNetAmount, //
                                        entry.trail.fraction(Money.of(getTermCurrency(), transferredGrossAmount), n,
                                                        entry.originalShares) //
                                                        .transfer(item.getDateTime().toLocalDate(), entry.owner,
                                                                        item.getOwner()),
                                        entry.fifoDate, entry.acquisitionDate, entry.sourceTransactionUUID);

                        entry.grossAmount -= transferredGrossAmount;
                        entry.netAmount -= transferredNetAmount;
                        entry.shares -= n;

                        fifo.add(fifo.indexOf(entry) + 1, transfer);
                    }

                    moved -= n;
                }

                if (moved > 0)
                {
                    // FIXME Oops. More moved than available.
                    PortfolioLog.warning(MessageFormat.format(Messages.MsgNegativeHoldingsDuringFIFOCostCalculation,
                                    Values.Share.format(moved), t.getSecurity().getName(),
                                    Values.DateTime.format(t.getDateTime())));
                }

                break;

            case TRANSFER_OUT:
                // ignore -> handled via TRANSFER_IN
                break;
            default:
                throw new UnsupportedOperationException();
        }
    }

    private void insertIntoFifo(LineItem newItem)
    {
        if (newItem.fifoDate == null || fifo.isEmpty())
        {
            fifo.add(newItem);
            return;
        }

        LocalDate tailDate = fifo.get(fifo.size() - 1).fifoDate;
        if (tailDate != null && !tailDate.isAfter(newItem.fifoDate))
        {
            fifo.add(newItem);
            return;
        }

        for (int index = 0; index < fifo.size(); index++)
        {
            LocalDate existingDate = fifo.get(index).fifoDate;
            if (existingDate != null && existingDate.isAfter(newItem.fifoDate))
            {
                fifo.add(index, newItem);
                return;
            }
        }

        fifo.add(newItem);
    }

    private void reduceMovingAverage(long sharesRemoved)
    {
        long remaining = heldShares - sharesRemoved;
        if (remaining <= 0)
        {
            movingRelativeCost = 0;
            movingRelativeNetCost = 0;
            heldShares = 0;
        }
        else
        {
            movingRelativeCost = Math.round(movingRelativeCost / (double) heldShares * remaining);
            movingRelativeNetCost = Math.round(movingRelativeNetCost / (double) heldShares * remaining);
            heldShares = remaining;
        }
    }

    private long removeFifoForFundTransferOut(TransactionOwner<?> owner, PortfolioTransaction t)
    {
        long totalToRemove = t.getShares();
        if (!(t.getCrossEntry() instanceof FundTransferEntry entry) || entry.getCarriedLots().isEmpty())
            return consumeFifoShares(owner, totalToRemove, null, null);

        List<FundTransferEntry.CarriedLot> carriedLots = entry.getCarriedLots();
        long[] remainingPerLot = new long[carriedLots.size()];
        long assignedShares = 0;

        for (int i = 0; i < carriedLots.size(); i++)
        {
            long lotShares = Math.max(0, carriedLots.get(i).getSourceShares());
            long capped = Math.min(lotShares, totalToRemove - assignedShares);
            remainingPerLot[i] = capped;
            assignedShares += capped;
        }

        // Phase 1a: match by sourceTransactionUUID and acquisitionDate
        for (int i = 0; i < carriedLots.size(); i++)
        {
            if (remainingPerLot[i] <= 0)
                continue;

            String uuid = carriedLots.get(i).getSourceTransactionUUID();
            LocalDate acquisitionDate = carriedLots.get(i).getAcquisitionDate();
            if (uuid != null && !uuid.isEmpty() && acquisitionDate != null)
                remainingPerLot[i] = consumeFifoShares(owner, remainingPerLot[i], uuid, acquisitionDate);
        }

        // Phase 1b: match by sourceTransactionUUID alone
        for (int i = 0; i < carriedLots.size(); i++)
        {
            if (remainingPerLot[i] <= 0)
                continue;

            String uuid = carriedLots.get(i).getSourceTransactionUUID();
            if (uuid != null && !uuid.isEmpty())
                remainingPerLot[i] = consumeFifoShares(owner, remainingPerLot[i], uuid, null);
        }

        // Phase 2: match remaining by acquisitionDate
        for (int i = 0; i < carriedLots.size(); i++)
        {
            if (remainingPerLot[i] <= 0)
                continue;

            LocalDate acquisitionDate = carriedLots.get(i).getAcquisitionDate();
            if (acquisitionDate != null)
                remainingPerLot[i] = consumeFifoShares(owner, remainingPerLot[i], null, acquisitionDate);
        }

        // Phase 3: fallback oldest-first FIFO for any still-unmatched shares
        long fallbackShares = totalToRemove - assignedShares;
        for (long r : remainingPerLot)
            fallbackShares += r;

        return fallbackShares > 0 ? consumeFifoShares(owner, fallbackShares, null, null) : 0;
    }

    private long consumeFifoShares(TransactionOwner<?> owner, long sharesToRemove, String requiredUUID,
                    LocalDate requiredAcquisitionDate)
    {
        long remaining = sharesToRemove;

        for (LineItem entry : fifo)
        {
            if (remaining <= 0)
                break;

            if (!entry.owner.equals(owner))
                continue;

            if (entry.shares == 0)
                continue;

            if (requiredUUID != null && !requiredUUID.equals(entry.sourceTransactionUUID))
                continue;

            if (requiredAcquisitionDate != null && !requiredAcquisitionDate.equals(entry.acquisitionDate))
                continue;

            long n = Math.min(remaining, entry.shares);

            if (n == entry.shares)
            {
                entry.grossAmount = 0;
                entry.netAmount = 0;
            }
            else
            {
                entry.grossAmount -= Math.round(n / (double) entry.shares * entry.grossAmount);
                entry.netAmount -= Math.round(n / (double) entry.shares * entry.netAmount);
            }
            entry.shares -= n;

            remaining -= n;
        }

        return remaining;
    }

    @Override
    public void visit(CurrencyConverter converter, CalculationLineItem.TransactionItem item, AccountTransaction t)
    {
        switch (t.getType())
        {
            case TAXES:
                taxes += converter.convert(t.getDateTime(), t.getMonetaryAmount()).getAmount();
                break;
            case TAX_REFUND:
                taxes -= converter.convert(t.getDateTime(), t.getMonetaryAmount()).getAmount();
                break;
            case FEES:
                fees += converter.convert(t.getDateTime(), t.getMonetaryAmount()).getAmount();
                break;
            case FEES_REFUND:
                fees -= converter.convert(t.getDateTime(), t.getMonetaryAmount()).getAmount();
                break;
            default:
        }
    }

    @Override
    public void visit(CurrencyConverter converter, CalculationLineItem.DividendPayment t)
    {
        var tx = t.getTransaction().orElseThrow(IllegalArgumentException::new);
        fees += tx.getUnitSum(Unit.Type.FEE, converter).getAmount();
        taxes += tx.getUnitSum(Unit.Type.TAX, converter).getAmount();

        t.setFifoCost(getCost(CostMethod.FIFO, TaxesAndFees.INCLUDED));
        t.setMovingAverageCost(getCost(CostMethod.MOVING_AVERAGE, TaxesAndFees.INCLUDED));
        t.setTotalShares(getSharesHeld());
    }

    public CostCalculationResult getResult()
    {
        return new CostCalculationResult(getSharesHeld(), getCost(CostMethod.FIFO, TaxesAndFees.INCLUDED),
                        getFifoCostTrail(), getCost(CostMethod.FIFO, TaxesAndFees.NOT_INCLUDED),
                        getCost(CostMethod.MOVING_AVERAGE, TaxesAndFees.INCLUDED),
                        getCost(CostMethod.MOVING_AVERAGE, TaxesAndFees.NOT_INCLUDED), getFees(), getTaxes());
    }

    public TrailRecord getFifoCostTrail()
    {
        return TrailRecord.of(fifo.stream().filter(entry -> entry.grossAmount > 0) //
                        .map(entry -> entry.trail.fraction(Money.of(getTermCurrency(), entry.grossAmount), entry.shares,
                                        entry.originalShares))
                        .toList());
    }

    private long getSharesHeld()
    {
        long shares = 0;
        for (LineItem entry : fifo)
            shares += entry.shares;
        return shares;
    }

    public Money getFees()
    {
        return Money.of(getTermCurrency(), fees);
    }

    public Money getTaxes()
    {
        return Money.of(getTermCurrency(), taxes);
    }

    public Money getCost(CostMethod method, TaxesAndFees taxesAndFees)
    {
        return Money.of(getTermCurrency(), switch (method)
        {
            case FIFO -> sumFifo(taxesAndFees);
            case MOVING_AVERAGE -> taxesAndFees.isIncluded() ? movingRelativeCost : movingRelativeNetCost;
        });
    }

    private long sumFifo(TaxesAndFees taxesAndFees)
    {
        long cost = 0;
        for (LineItem entry : fifo)
            cost += taxesAndFees.isIncluded() ? entry.grossAmount : entry.netAmount;
        return cost;
    }
}
