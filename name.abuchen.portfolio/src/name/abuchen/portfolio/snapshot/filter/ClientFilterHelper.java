package name.abuchen.portfolio.snapshot.filter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.AccountTransferEntry;
import name.abuchen.portfolio.model.Classification;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.FundTransferEntry;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.PortfolioTransferEntry;
import name.abuchen.portfolio.model.Transaction.Unit;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.Values;

/* protected */ class ClientFilterHelper
{
    private ClientFilterHelper()
    {
    }

    /* package */ static void recreateTransfer(PortfolioTransferEntry transferEntry, ReadOnlyPortfolio sourcePortfolio,
                    ReadOnlyPortfolio targetPortfolio)
    {
        recreateTransfer(transferEntry, sourcePortfolio, targetPortfolio, Classification.ONE_HUNDRED_PERCENT_BD);
    }

    /* package */ static void recreateTransfer(PortfolioTransferEntry transferEntry, ReadOnlyPortfolio sourcePortfolio,
                    ReadOnlyPortfolio targetPortfolio, BigDecimal weight)
    {
        PortfolioTransaction t = transferEntry.getSourceTransaction();

        PortfolioTransferEntry copy = new PortfolioTransferEntry(sourcePortfolio, targetPortfolio);
        copy.setDate(t.getDateTime());
        copy.setCurrencyCode(t.getCurrencyCode());
        copy.setSecurity(t.getSecurity());
        copy.setNote(t.getNote());
        copy.setShares(value(t.getShares(), weight));
        copy.setAmount(value(t.getAmount(), weight));

        sourcePortfolio.internalAddTransaction(copy.getSourceTransaction());
        targetPortfolio.internalAddTransaction(copy.getTargetTransaction());
    }

    /* package */ static boolean hasSourceLeg(FundTransferEntry entry, Portfolio readOnlySource)
    {
        return readOnlySource != null && entry.getSourcePortfolio() != null
                        && entry.getSourcePortfolio().getTransactions().contains(entry.getSourceTransaction());
    }

    /* package */ static boolean hasTargetLeg(FundTransferEntry entry, Portfolio readOnlyTarget)
    {
        return readOnlyTarget != null && entry.getTargetPortfolio() != null
                        && entry.getTargetPortfolio().getTransactions().contains(entry.getTargetTransaction());
    }

    /* package */ static boolean hasSourceLeg(Client client, FundTransferEntry entry)
    {
        Portfolio sourcePortfolio = entry.getSourcePortfolio();
        return sourcePortfolio != null && client.getPortfolios().contains(sourcePortfolio)
                        && sourcePortfolio.getTransactions().contains(entry.getSourceTransaction());
    }

    /* package */ static boolean hasTargetLeg(Client client, FundTransferEntry entry)
    {
        Portfolio targetPortfolio = entry.getTargetPortfolio();
        return targetPortfolio != null && client.getPortfolios().contains(targetPortfolio)
                        && targetPortfolio.getTransactions().contains(entry.getTargetTransaction());
    }

    /* package */ static void recreateFundTransfer(FundTransferEntry transferEntry, ReadOnlyPortfolio sourcePortfolio,
                    ReadOnlyPortfolio targetPortfolio)
    {
        recreateFundTransfer(transferEntry, sourcePortfolio, targetPortfolio, Classification.ONE_HUNDRED_PERCENT_BD,
                        Classification.ONE_HUNDRED_PERCENT_BD);
    }

    /**
     * Recreates a fund transfer for ownership-weighted portfolios. The common
     * weight remains a linked internal transfer. Any excess is copied as a
     * one-sided fund-transfer leg so acquisition lots survive while performance
     * reporting can recognize the ownership-boundary flow.
     */
    /* package */ static void recreateFundTransfer(FundTransferEntry transferEntry, ReadOnlyPortfolio sourcePortfolio,
                    ReadOnlyPortfolio targetPortfolio, BigDecimal sourceWeight, BigDecimal targetWeight)
    {
        BigDecimal commonWeight = sourceWeight.min(targetWeight);
        FundTransferEntry common = null;

        if (commonWeight.signum() > 0)
        {
            common = copyFundTransfer(transferEntry, sourcePortfolio, targetPortfolio, commonWeight, commonWeight);
            sourcePortfolio.internalAddTransaction(common.getSourceTransaction());
            targetPortfolio.internalAddTransaction(common.getTargetTransaction());
        }

        if (sourceWeight.compareTo(commonWeight) > 0)
        {
            FundTransferEntry excess = common == null
                            ? copyFundTransfer(transferEntry, sourcePortfolio, transferEntry.getTargetPortfolio(),
                                            sourceWeight, sourceWeight)
                            : copyFundTransferExcess(transferEntry, sourcePortfolio, transferEntry.getTargetPortfolio(),
                                            sourceWeight, commonWeight, common);
            if (excess != null)
                sourcePortfolio.internalAddTransaction(excess.getSourceTransaction());
        }

        if (targetWeight.compareTo(commonWeight) > 0)
        {
            FundTransferEntry excess = common == null
                            ? copyFundTransfer(transferEntry, transferEntry.getSourcePortfolio(), targetPortfolio,
                                            targetWeight, targetWeight)
                            : copyFundTransferExcess(transferEntry, transferEntry.getSourcePortfolio(), targetPortfolio,
                                            targetWeight, commonWeight, common);
            if (excess != null)
                targetPortfolio.internalAddTransaction(excess.getTargetTransaction());
        }
    }

    private static FundTransferEntry copyFundTransferExcess(FundTransferEntry transferEntry, Portfolio sourcePortfolio,
                    Portfolio targetPortfolio, BigDecimal totalWeight, BigDecimal commonWeight,
                    FundTransferEntry common)
    {
        PortfolioTransaction source = transferEntry.getSourceTransaction();
        PortfolioTransaction target = transferEntry.getTargetTransaction();

        // Derive the excess from the rounded full-weight total minus the
        // rounded common part so odd amounts and share counts do not lose a
        // unit when split across unequal source/target weights.
        long excessSourceShares = Math.max(0L,
                        value(source.getShares(), totalWeight) - common.getSourceTransaction().getShares());
        long excessTargetShares = Math.max(0L,
                        value(target.getShares(), totalWeight) - common.getTargetTransaction().getShares());
        long excessSourceAmount = Math.max(0L,
                        value(source.getAmount(), totalWeight) - common.getSourceTransaction().getAmount());
        long excessTargetAmount = Math.max(0L,
                        value(target.getAmount(), totalWeight) - common.getTargetTransaction().getAmount());

        if (excessSourceShares == 0L && excessTargetShares == 0L && excessSourceAmount == 0L
                        && excessTargetAmount == 0L)
            return null;

        FundTransferEntry copy = new FundTransferEntry(sourcePortfolio, targetPortfolio);

        copy.setDate(source.getDateTime());
        copy.setSourceSecurity(source.getSecurity());
        copy.setTargetSecurity(target.getSecurity());
        copy.setSourceShares(excessSourceShares);
        copy.setTargetShares(excessTargetShares);
        copy.setSourceMonetaryAmount(Money.of(source.getCurrencyCode(), excessSourceAmount));
        copy.setTargetMonetaryAmount(Money.of(target.getCurrencyCode(), excessTargetAmount));
        copy.setNote(source.getNote());
        copy.setSource(source.getSource());

        BigDecimal excessWeight = totalWeight.subtract(commonWeight);
        source.getUnits().forEach(u -> copy.getSourceTransaction().addUnit(value(u, excessWeight)));
        target.getUnits().forEach(u -> copy.getTargetTransaction().addUnit(value(u, excessWeight)));

        Map<String, Long> commonAcqByCurrency = sumAcquisitionValuesByCurrency(common.getCarriedLots());
        Map<String, Long> excessAcqByCurrency = new HashMap<>();
        for (Map.Entry<String, Long> origByCurrency : sumAcquisitionValuesByCurrency(transferEntry.getCarriedLots())
                        .entrySet())
        {
            long fullAcq = value(origByCurrency.getValue(), totalWeight);
            long commonAcq = commonAcqByCurrency.getOrDefault(origByCurrency.getKey(), 0L);
            excessAcqByCurrency.put(origByCurrency.getKey(), Math.max(0L, fullAcq - commonAcq));
        }

        copyCarriedLots(transferEntry.getCarriedLots(), copy, excessSourceShares, excessTargetShares,
                        excessAcqByCurrency);

        return copy;
    }

    /* package */ static FundTransferEntry copyFundTransfer(FundTransferEntry transferEntry, Portfolio sourcePortfolio,
                    Portfolio targetPortfolio)
    {
        return copyFundTransfer(transferEntry, sourcePortfolio, targetPortfolio,
                        Classification.ONE_HUNDRED_PERCENT_BD, Classification.ONE_HUNDRED_PERCENT_BD);
    }

    /* package */ static FundTransferEntry copyFundTransfer(FundTransferEntry transferEntry, Portfolio sourcePortfolio,
                    Portfolio targetPortfolio, BigDecimal sourceWeight, BigDecimal targetWeight)
    {
        PortfolioTransaction source = transferEntry.getSourceTransaction();
        PortfolioTransaction target = transferEntry.getTargetTransaction();

        FundTransferEntry copy = new FundTransferEntry(sourcePortfolio, targetPortfolio);

        long copiedSourceShares = value(source.getShares(), sourceWeight);
        long copiedTargetShares = value(target.getShares(), targetWeight);

        copy.setDate(source.getDateTime());
        copy.setSourceSecurity(source.getSecurity());
        copy.setTargetSecurity(target.getSecurity());
        copy.setSourceShares(copiedSourceShares);
        copy.setTargetShares(copiedTargetShares);
        copy.setSourceMonetaryAmount(value(source.getMonetaryAmount(), sourceWeight));
        copy.setTargetMonetaryAmount(value(target.getMonetaryAmount(), targetWeight));
        copy.setNote(source.getNote());
        copy.setSource(source.getSource());

        source.getUnits().forEach(u -> copy.getSourceTransaction().addUnit(value(u, sourceWeight)));
        target.getUnits().forEach(u -> copy.getTargetTransaction().addUnit(value(u, targetWeight)));

        // Filtered clients must own their own fund-transfer cross entry. Trade
        // collection looks up open lots by the filtered portfolio owner, while
        // the copied carried lots preserve the inherited acquisition basis.
        boolean fullWeight = sourceWeight.compareTo(Classification.ONE_HUNDRED_PERCENT_BD) == 0
                        && targetWeight.compareTo(Classification.ONE_HUNDRED_PERCENT_BD) == 0;
        if (fullWeight)
        {
            for (FundTransferEntry.CarriedLot lot : transferEntry.getCarriedLots())
                copy.addCarriedLot(lot.copy());
        }
        else
        {
            Map<String, Long> targetAcqByCurrency = new HashMap<>();
            for (Map.Entry<String, Long> origByCurrency : sumAcquisitionValuesByCurrency(
                            transferEntry.getCarriedLots()).entrySet())
                targetAcqByCurrency.put(origByCurrency.getKey(), value(origByCurrency.getValue(), targetWeight));

            copyCarriedLots(transferEntry.getCarriedLots(), copy, copiedSourceShares, copiedTargetShares,
                            targetAcqByCurrency);
        }

        return copy;
    }

    private static void copyCarriedLots(List<FundTransferEntry.CarriedLot> originalLots, FundTransferEntry copy,
                    long totalSourceShares, long totalTargetShares, Map<String, Long> totalAcqByCurrency)
    {
        if (originalLots.isEmpty() || totalTargetShares <= 0L)
            return;

        long[] originalTargetShares = new long[originalLots.size()];
        for (int i = 0; i < originalLots.size(); i++)
            originalTargetShares[i] = originalLots.get(i).getTargetShares();

        long[] allocatedTargetShares = distribute(originalTargetShares, totalTargetShares);

        // Omit lots that rounded down to zero target shares so cost and trade
        // calculations never receive non-positive lots.
        List<Integer> activeIndices = new ArrayList<>(originalLots.size());
        for (int i = 0; i < allocatedTargetShares.length; i++)
        {
            if (allocatedTargetShares[i] > 0L)
                activeIndices.add(i);
        }

        if (activeIndices.isEmpty())
            return;

        long[] activeOrigSourceShares = new long[activeIndices.size()];
        for (int i = 0; i < activeIndices.size(); i++)
            activeOrigSourceShares[i] = originalLots.get(activeIndices.get(i)).getSourceShares();

        long[] allocatedSourceShares = distribute(activeOrigSourceShares, totalSourceShares);

        long[] allocatedAcqAmounts = new long[activeIndices.size()];
        Map<String, List<Integer>> currencyToActivePositions = new HashMap<>();
        for (int pos = 0; pos < activeIndices.size(); pos++)
        {
            Money acqValue = originalLots.get(activeIndices.get(pos)).getAcquisitionValue();
            if (acqValue != null)
                currencyToActivePositions.computeIfAbsent(acqValue.getCurrencyCode(), k -> new ArrayList<>()).add(pos);
        }

        for (Map.Entry<String, List<Integer>> currencyGroup : currencyToActivePositions.entrySet())
        {
            String currency = currencyGroup.getKey();
            List<Integer> positions = currencyGroup.getValue();
            long targetCurrencyTotal = totalAcqByCurrency.getOrDefault(currency, 0L);

            long[] origAcqWeights = new long[positions.size()];
            for (int j = 0; j < positions.size(); j++)
                origAcqWeights[j] = originalLots.get(activeIndices.get(positions.get(j))).getAcquisitionValue()
                                .getAmount();

            long[] distributedAcq = distribute(origAcqWeights, targetCurrencyTotal);
            for (int j = 0; j < positions.size(); j++)
                allocatedAcqAmounts[positions.get(j)] = distributedAcq[j];
        }

        for (int pos = 0; pos < activeIndices.size(); pos++)
        {
            int origIdx = activeIndices.get(pos);
            FundTransferEntry.CarriedLot lot = originalLots.get(origIdx);
            Money copiedAcq = lot.getAcquisitionValue() == null ? null
                            : Money.of(lot.getAcquisitionValue().getCurrencyCode(), allocatedAcqAmounts[pos]);

            copy.addCarriedLot(new FundTransferEntry.CarriedLot(lot.getAcquisitionDate(), allocatedSourceShares[pos],
                            allocatedTargetShares[origIdx], copiedAcq, lot.getSourceTransactionUUID()));
        }
    }

    private static Map<String, Long> sumAcquisitionValuesByCurrency(List<FundTransferEntry.CarriedLot> lots)
    {
        Map<String, Long> sums = new HashMap<>();
        for (FundTransferEntry.CarriedLot lot : lots)
        {
            Money acq = lot.getAcquisitionValue();
            if (acq != null)
                sums.merge(acq.getCurrencyCode(), acq.getAmount(), Long::sum);
        }
        return sums;
    }

    /**
     * Distributes {@code total} proportionally across {@code weights} using
     * cumulative rounding with the exact remainder assigned to the last entry.
     * Results are guaranteed to be non-negative and sum exactly to
     * {@code total}.
     */
    private static long[] distribute(long[] weights, long total)
    {
        long[] result = new long[weights.length];
        if (weights.length == 0 || total <= 0L)
            return result;

        BigDecimal weightSum = BigDecimal.ZERO;
        for (long w : weights)
            weightSum = weightSum.add(BigDecimal.valueOf(Math.max(0L, w)));

        BigDecimal totalBD = BigDecimal.valueOf(total);
        long allocated = 0L;

        if (weightSum.signum() <= 0)
        {
            BigDecimal countBD = BigDecimal.valueOf(weights.length);
            for (int i = 0; i < weights.length; i++)
            {
                long cumulative = (i == weights.length - 1) ? total
                                : totalBD.multiply(BigDecimal.valueOf(i + 1L))
                                                .divide(countBD, 0, RoundingMode.HALF_EVEN).longValueExact();
                result[i] = cumulative - allocated;
                allocated = cumulative;
            }
            return result;
        }

        BigDecimal running = BigDecimal.ZERO;
        for (int i = 0; i < weights.length; i++)
        {
            running = running.add(BigDecimal.valueOf(Math.max(0L, weights[i])));
            long cumulative = (i == weights.length - 1) ? total
                            : totalBD.multiply(running).divide(weightSum, 0, RoundingMode.HALF_EVEN).longValueExact();
            result[i] = cumulative - allocated;
            allocated = cumulative;
        }

        return result;
    }

    /**
     * Recreates a portfolio (security) transfer between two included portfolios
     * that may carry different ownership weights. The shares/amount common to
     * both sides (the lower weight) are recreated as a linked transfer; the
     * excess on the higher-weighted side becomes an additional security
     * delivery (DELIVERY_OUTBOUND on the source, DELIVERY_INBOUND on the
     * target) because the surplus is a security movement, not cash.
     */
    /* package */ static void recreateTransfer(PortfolioTransferEntry transferEntry, ReadOnlyPortfolio sourcePortfolio,
                    ReadOnlyPortfolio targetPortfolio, int sourceWeight, int targetWeight)
    {
        int common = Math.min(sourceWeight, targetWeight);

        recreateTransfer(transferEntry, sourcePortfolio, targetPortfolio, weightToBigDecimal(common));

        var t = transferEntry.getSourceTransaction();

        if (sourceWeight > common)
            sourcePortfolio.internalAddTransaction(
                            excessDelivery(t, PortfolioTransaction.Type.DELIVERY_OUTBOUND, sourceWeight - common));

        if (targetWeight > common)
            targetPortfolio.internalAddTransaction(
                            excessDelivery(t, PortfolioTransaction.Type.DELIVERY_INBOUND, targetWeight - common));
    }

    private static PortfolioTransaction excessDelivery(PortfolioTransaction t, PortfolioTransaction.Type type,
                    int weight)
    {
        var w = weightToBigDecimal(weight);

        var delivery = new PortfolioTransaction();
        delivery.setType(type);
        delivery.setDateTime(t.getDateTime());
        delivery.setCurrencyCode(t.getCurrencyCode());
        delivery.setSecurity(t.getSecurity());
        delivery.setNote(t.getNote());
        delivery.setShares(value(t.getShares(), w));
        delivery.setAmount(value(t.getAmount(), w));

        // keep all units (including taxes), scaled proportionally
        t.getUnits().forEach(u -> delivery.addUnit(value(u, w)));

        return delivery;
    }

    /* package */ static void recreateTransfer(AccountTransferEntry transferEntry, ReadOnlyAccount sourceAccount,
                    ReadOnlyAccount targetAccount)
    {
        AccountTransaction t = transferEntry.getSourceTransaction();

        AccountTransferEntry copy = new AccountTransferEntry(sourceAccount, targetAccount);

        copy.setDate(t.getDateTime());
        copy.setNote(t.getNote());

        copy.getSourceTransaction().setCurrencyCode(t.getCurrencyCode());
        copy.getSourceTransaction().setAmount(t.getAmount());
        copy.getSourceTransaction().addUnits(t.getUnits());

        AccountTransaction tt = transferEntry.getTargetTransaction();
        copy.getTargetTransaction().setCurrencyCode(tt.getCurrencyCode());
        copy.getTargetTransaction().setAmount(tt.getAmount());

        sourceAccount.internalAddTransaction(copy.getSourceTransaction());
        targetAccount.internalAddTransaction(copy.getTargetTransaction());
    }

    /**
     * Recreates a cash transfer between two included accounts that may carry
     * different ownership weights. The amount common to both sides (the lower
     * weight) is recreated as a linked transfer; the excess on the
     * higher-weighted side becomes a DEPOSIT (target side) or REMOVAL (source
     * side) because the surplus is cash that crossed an ownership boundary.
     */
    /* package */ static void recreateTransfer(AccountTransferEntry transferEntry, ReadOnlyAccount sourceAccount,
                    ReadOnlyAccount targetAccount, int sourceWeight, int targetWeight)
    {
        if (sourceWeight == targetWeight && sourceWeight == Classification.ONE_HUNDRED_PERCENT)
        {
            recreateTransfer(transferEntry, sourceAccount, targetAccount);
            return;
        }

        int common = Math.min(sourceWeight, targetWeight);
        var commonWeight = weightToBigDecimal(common);

        var source = transferEntry.getSourceTransaction();
        var target = transferEntry.getTargetTransaction();

        var copy = new AccountTransferEntry(sourceAccount, targetAccount);
        copy.setDate(source.getDateTime());
        copy.setNote(source.getNote());
        copy.getSourceTransaction().setCurrencyCode(source.getCurrencyCode());
        copy.getTargetTransaction().setCurrencyCode(target.getCurrencyCode());
        copy.getSourceTransaction().setAmount(value(source.getAmount(), commonWeight));
        copy.getTargetTransaction().setAmount(value(target.getAmount(), commonWeight));

        sourceAccount.internalAddTransaction(copy.getSourceTransaction());
        targetAccount.internalAddTransaction(copy.getTargetTransaction());

        if (sourceWeight > common)
            sourceAccount.internalAddTransaction(new AccountTransaction(source.getDateTime(), source.getCurrencyCode(),
                            value(source.getAmount(), weightToBigDecimal(sourceWeight - common)), null,
                            AccountTransaction.Type.REMOVAL));

        if (targetWeight > common)
            targetAccount.internalAddTransaction(new AccountTransaction(target.getDateTime(), target.getCurrencyCode(),
                            value(target.getAmount(), weightToBigDecimal(targetWeight - common)), null,
                            AccountTransaction.Type.DEPOSIT));
    }

    private static BigDecimal weightToBigDecimal(int weight)
    {
        return BigDecimal.valueOf(weight);
    }

    /* package */ static Unit value(Unit unit, BigDecimal weight)
    {
        if (weight.compareTo(Classification.ONE_HUNDRED_PERCENT_BD) == 0)
            return unit;
        else
            return unit.split(weight.divide(Classification.ONE_HUNDRED_PERCENT_BD, Values.MC).doubleValue());
    }

    /* package */ static long value(long value, BigDecimal weight)
    {
        if (weight.compareTo(Classification.ONE_HUNDRED_PERCENT_BD) == 0)
            return value;
        else
            return BigDecimal.valueOf(value) //
                            .multiply(weight, Values.MC) //
                            .divide(Classification.ONE_HUNDRED_PERCENT_BD, Values.MC)
                            .setScale(0, RoundingMode.HALF_EVEN).longValue();
    }

    private static Money value(Money value, BigDecimal weight)
    {
        if (weight.compareTo(Classification.ONE_HUNDRED_PERCENT_BD) == 0)
            return value;
        else
            return Money.of(value.getCurrencyCode(), value(value.getAmount(), weight));
    }

}
