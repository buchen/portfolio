package name.abuchen.portfolio.ui.views.payments;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.Adaptable;
import name.abuchen.portfolio.model.Adaptor;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.CostMethod;
import name.abuchen.portfolio.model.InvestmentVehicle;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.Transaction;
import name.abuchen.portfolio.model.Transaction.Unit;
import name.abuchen.portfolio.model.TransactionPair;
import name.abuchen.portfolio.money.CurrencyConverter;
import name.abuchen.portfolio.snapshot.ExpectedDividend;
import name.abuchen.portfolio.snapshot.FutureDividendsCollector;
import name.abuchen.portfolio.snapshot.security.SnapshotCache;
import name.abuchen.portfolio.snapshot.trades.Trade;
import name.abuchen.portfolio.snapshot.trades.TradeCollector;
import name.abuchen.portfolio.snapshot.trades.TradeCollectorException;
import name.abuchen.portfolio.snapshot.trades.TradeGrouping;
import name.abuchen.portfolio.ui.Messages;
import name.abuchen.portfolio.ui.PortfolioPlugin;
import name.abuchen.portfolio.util.Interval;

public class PaymentsViewModel
{
    public enum Mode
    {
        DIVIDENDS(Messages.LabelDividends, AccountTransaction.Type.DIVIDENDS), //
        INTEREST(Messages.LabelInterest, AccountTransaction.Type.INTEREST, AccountTransaction.Type.INTEREST_CHARGE), //
        EARNINGS(Messages.LabelEarnings, AccountTransaction.Type.DIVIDENDS, AccountTransaction.Type.INTEREST,
                        AccountTransaction.Type.INTEREST_CHARGE), //
        TAXES(Messages.ColumnTaxes, AccountTransaction.Type.DIVIDENDS, AccountTransaction.Type.INTEREST,
                        AccountTransaction.Type.INTEREST_CHARGE, AccountTransaction.Type.TAXES,
                        AccountTransaction.Type.TAX_REFUND), //
        FEES(Messages.ColumnFees, AccountTransaction.Type.DIVIDENDS, AccountTransaction.Type.INTEREST,
                        AccountTransaction.Type.INTEREST_CHARGE, AccountTransaction.Type.FEES,
                        AccountTransaction.Type.FEES_REFUND), //
        TRADES(Messages.LabelPaymentsTradeProfitLoss, null), //
        ALL("\u2211", AccountTransaction.Type.DIVIDENDS, AccountTransaction.Type.INTEREST, //$NON-NLS-1$
                        AccountTransaction.Type.INTEREST_CHARGE, AccountTransaction.Type.TAXES,
                        AccountTransaction.Type.TAX_REFUND, AccountTransaction.Type.FEES,
                        AccountTransaction.Type.FEES_REFUND), //
        SAVING(Messages.LabelSaving, AccountTransaction.Type.DEPOSIT, AccountTransaction.Type.REMOVAL);

        private String label;
        private Set<AccountTransaction.Type> types;

        private Mode(String label, AccountTransaction.Type first, AccountTransaction.Type... rest)
        {
            this.label = label;
            this.types = first == null ? EnumSet.noneOf(AccountTransaction.Type.class) : EnumSet.of(first, rest);
        }

        public String getLabel()
        {
            return label;
        }

        public boolean isAccountTxIncluded(AccountTransaction transaction)
        {
            return this.types.contains(transaction.getType());
        }

        public boolean includesTradeProfitLoss()
        {
            return this == TRADES || this == ALL;
        }

        /**
         * Returns true if expected dividend payments can be shown in addition
         * to the booked payments.
         */
        public boolean supportsExpectedDividends()
        {
            return this == DIVIDENDS || this == EARNINGS;
        }
    }

    @FunctionalInterface
    public interface UpdateListener
    {
        void onUpdate();
    }

    public static class Line implements Adaptable
    {
        private InvestmentVehicle vehicle;
        private boolean consolidateRetired;
        private boolean isHeader;
        private long[] values;
        private long sum;

        /** number of transactions that make up the values */
        private int[] numTransactions;

        public Line(InvestmentVehicle vehicle, boolean consolidateRetired, int length)
        {
            this.vehicle = vehicle;
            this.consolidateRetired = consolidateRetired;
            this.values = new long[length];
            this.numTransactions = new int[length];
        }

        public Line(Line other, boolean isHeader)
        {
            this.vehicle = other.vehicle;
            this.consolidateRetired = other.consolidateRetired;
            this.values = Arrays.copyOf(other.values, other.values.length);
            this.numTransactions = Arrays.copyOf(other.numTransactions, other.numTransactions.length);
            this.sum = other.sum;

            this.isHeader = isHeader;
        }

        public InvestmentVehicle getVehicle()
        {
            return vehicle;
        }

        public boolean getConsolidatedRetired()
        {
            return consolidateRetired;
        }

        public long getValue(int index)
        {
            return values[index];
        }

        public long getSum()
        {
            return sum;
        }

        /**
         * Returns the value at the given index or 0 if the line is shorter.
         */
        public long getValueOrZero(int index)
        {
            return index < values.length ? values[index] : 0L;
        }

        public int getNumTransations(int index)
        {
            return numTransactions[index];
        }

        public int getNoOfMonths()
        {
            return values.length;
        }

        public boolean isHeader()
        {
            return isHeader;
        }

        @Override
        public <T> T adapt(Class<T> type)
        {
            return Adaptor.adapt(type, vehicle);
        }
    }

    private List<UpdateListener> listeners = new ArrayList<>();

    private CurrencyConverter converter;
    private final Client client;

    private Client filteredClient;

    private int startYear;
    private int noOfmonths;
    private List<Line> lines;
    private Line sum;
    private Line sumRetired;
    private List<TransactionPair<?>> transactions = new ArrayList<>();

    private List<Line> expectedLines = new ArrayList<>();
    private Line expectedSum = new Line(null, false, 0);
    private Map<InvestmentVehicle, Line> vehicle2expected = new HashMap<>();
    private List<Line> expectedOnlyLines = new ArrayList<>();

    private Mode mode = Mode.ALL;
    private boolean useGrossValue = true;
    private boolean useConsolidateRetired = true;
    private CostMethod costMethod = CostMethod.FIFO;
    private boolean hideTotalsAtTheTop = true;
    private boolean hideTotalsAtTheBottom = false;
    private boolean includeExpectedDividends = false;

    public PaymentsViewModel(CurrencyConverter converter, Client client)
    {
        this.converter = converter;
        this.client = client;
        this.filteredClient = client;
    }

    public void configure(int startYear, Mode mode, boolean useGrossValue, boolean useConsolidateRetired,
                    CostMethod costMethod)
    {
        this.startYear = startYear;
        this.mode = mode;
        this.useGrossValue = useGrossValue;
        this.useConsolidateRetired = useConsolidateRetired;
        this.costMethod = costMethod;
        recalculate();
    }

    /* package */Client getClient()
    {
        return client;
    }

    public int getStartYear()
    {
        return startYear;
    }

    public int getNoOfMonths()
    {
        return noOfmonths;
    }

    public List<Line> getLines()
    {
        return lines;
    }

    public Line getSum()
    {
        return sum;
    }

    public Line getSumRetired()
    {
        return sumRetired;
    }

    public void setFilteredClient(Client filteredClient)
    {
        this.filteredClient = filteredClient;
    }

    public Mode getMode()
    {
        return mode;
    }

    public void setMode(Mode mode)
    {
        this.mode = mode;
        recalculate();
    }

    public boolean usesGrossValue()
    {
        return useGrossValue;
    }

    public void setUseGrossValue(boolean useGrossValue)
    {
        this.useGrossValue = useGrossValue;
        recalculate();
    }

    public boolean usesConsolidateRetired()
    {
        return useConsolidateRetired;
    }

    public void setUseConsolidateRetired(boolean useConsolidateRetired)
    {
        this.useConsolidateRetired = useConsolidateRetired;
        recalculate();
    }

    public CostMethod getCostMethod()
    {
        return costMethod;
    }

    public void setCostMethod(CostMethod costMethod)
    {
        this.costMethod = costMethod;
        recalculate();
    }

    public boolean isHideTotalsAtTheTop()
    {
        return hideTotalsAtTheTop;
    }

    public void setHideTotalsAtTheTop(boolean hideTotalsAtTheTop)
    {
        this.hideTotalsAtTheTop = hideTotalsAtTheTop;
    }

    public boolean isHideTotalsAtTheBottom()
    {
        return hideTotalsAtTheBottom;
    }

    public void setHideTotalsAtTheBottom(boolean hideTotalsAtTheBottom)
    {
        this.hideTotalsAtTheBottom = hideTotalsAtTheBottom;
    }

    public boolean includesExpectedDividends()
    {
        return includeExpectedDividends;
    }

    /**
     * Sets whether expected dividend payments are calculated. Call
     * {@link #recalculate()} to update the model.
     */
    public void setIncludeExpectedDividends(boolean includeExpectedDividends)
    {
        this.includeExpectedDividends = includeExpectedDividends;
    }

    /**
     * Returns true if the model contains expected dividend payments, i.e. they
     * are included and supported by the current mode.
     */
    public boolean showsExpectedDividends()
    {
        return includeExpectedDividends && mode.supportsExpectedDividends();
    }

    /**
     * Returns the expected, not yet booked dividend payments per security. The
     * lines use the same month index as {@link #getLines()}, but can be longer
     * than {@link #getNoOfMonths()} if payments are expected after the current
     * month. The amounts are gross amounts in the base currency.
     */
    public List<Line> getExpectedLines()
    {
        return expectedLines;
    }

    /**
     * Returns the sum of the expected dividend payments (see
     * {@link #getExpectedLines()}).
     */
    public Line getExpectedSum()
    {
        return expectedSum;
    }

    /**
     * Returns the expected, not yet booked payments of the given line in the
     * months [from, to). For the sum line, it returns the sum of all expected
     * payments, for the line of the consolidated retired securities the sum of
     * their expected payments.
     */
    public long getExpectedValue(Line line, int from, int to)
    {
        if (!showsExpectedDividends())
            return 0L;

        if (line.getVehicle() != null)
        {
            Line expected = vehicle2expected.get(line.getVehicle());
            return expected != null ? sumOf(expected, from, to) : 0L;
        }

        if (line.getConsolidatedRetired())
        {
            return expectedLines.stream() //
                            .filter(l -> l.getVehicle().isRetired()) //
                            .mapToLong(l -> sumOf(l, from, to)).sum();
        }

        return sumOf(expectedSum, from, to);
    }

    private static long sumOf(Line line, int from, int to)
    {
        long value = 0;
        for (int index = from; index < to; index++)
            value += line.getValueOrZero(index);
        return value;
    }

    /**
     * Returns the last year with expected dividend payments or the year before
     * the start year if there are none.
     */
    public int getLastExpectedYear()
    {
        if (expectedSum.getNoOfMonths() == 0)
            return startYear - 1;
        return startYear + (expectedSum.getNoOfMonths() - 1) / 12;
    }

    /**
     * Returns the label of the expected payments of the given year, for
     * example "2026*".
     */
    public static String getExpectedLabel(int year)
    {
        return getExpectedLabel(String.valueOf(year));
    }

    /**
     * Returns the label of a period with expected payments, for example "Dec
     * 26*".
     */
    public static String getExpectedLabel(String label)
    {
        return label + "*"; //$NON-NLS-1$
    }

    /**
     * Returns all lines including the sum line
     */
    public List<Line> getAllLines()
    {
        List<Line> answer = new ArrayList<>();
        if (!hideTotalsAtTheTop)
            answer.add(new Line(sum, true));
        answer.addAll(lines);
        answer.addAll(expectedOnlyLines);
        if (useConsolidateRetired)
            answer.add(sumRetired);
        if (!hideTotalsAtTheBottom)
            answer.add(sum);
        return answer;
    }

    public List<TransactionPair<?>> getTransactions()
    {
        return transactions;
    }

    public void updateWith(int year)
    {
        this.startYear = year;
        recalculate();
    }

    public void recalculate()
    {
        // the base currency might have changed
        this.converter = this.converter.with(client.getBaseCurrency());

        calculate();
        fireUpdateChange();
    }

    private void calculate()
    {
        // determine the number of full months within period
        LocalDate now = LocalDate.now();
        if (startYear > now.getYear())
            throw new IllegalArgumentException("start year " + startYear + " is after " + now.getYear()); //$NON-NLS-1$ //$NON-NLS-2$
        this.noOfmonths = (now.getYear() - startYear) * 12 + now.getMonthValue();

        Interval interval = Interval.of(LocalDate.of(startYear - 1, Month.DECEMBER, 31), now);
        Predicate<Transaction> checkIsInInterval = t -> interval.contains(t.getDateTime());

        Set<TransactionPair<?>> transactions = new HashSet<>();
        Map<InvestmentVehicle, Line> vehicle2line = new HashMap<>();

        this.sum = new Line(null, false, this.noOfmonths);
        this.sumRetired = new Line(null, useConsolidateRetired, this.noOfmonths);

        if (mode.includesTradeProfitLoss())
        {
            List<Trade> trades = collectTrades(filteredClient);

            for (Trade trade : trades)
            {
                final Optional<LocalDateTime> end = trade.getEnd();
                if (!end.isPresent() || !interval.contains(end.get()))
                    continue;

                var profitLoss = costMethod.useFifo() ? trade.getProfitLossWithoutTaxesAndFees()
                                : trade.getProfitLossMovingAverageWithoutTaxesAndFees();

                // a short trade has no moving average profit
                if (profitLoss == null)
                    continue;

                long value = profitLoss.getAmount();

                if (value != 0)
                {
                    int index = (end.get().getYear() - startYear) * 12 + end.get().getMonthValue() - 1;
                    InvestmentVehicle vehicle = trade.getSecurity();
                    if (useConsolidateRetired && vehicle.isRetired())
                    {
                        sumRetired.values[index] += value;
                        sumRetired.sum += value;
                        sumRetired.numTransactions[index] += 1;
                    }
                    else
                    {
                        Line line = vehicle2line.computeIfAbsent(vehicle, s -> new Line(s, false, noOfmonths));
                        line.values[index] += value;
                        line.sum += value;
                        line.numTransactions[index] += 1;
                    }

                    sum.values[index] += value;
                    sum.sum += value;
                    sum.numTransactions[index] += 1;

                    trade.getClosingTransaction().ifPresent(transactions::add);
                }
            }
        }

        EnumSet<Mode> processPorfolioTx = EnumSet.of(Mode.SAVING, Mode.TAXES, Mode.FEES, Mode.ALL);
        if (processPorfolioTx.contains(mode))
        {
            for (Portfolio portfolio : filteredClient.getPortfolios())
            {
                for (PortfolioTransaction transaction : portfolio.getTransactions())
                {
                    if (!checkIsInInterval.test(transaction))
                        continue;

                    long value = 0;
                    if (mode == Mode.TAXES || mode == Mode.ALL)
                        value -= transaction.getUnitSum(Unit.Type.TAX).with(converter.at(transaction.getDateTime()))
                                        .getAmount();
                    if (mode == Mode.FEES || mode == Mode.ALL)
                        value -= transaction.getUnitSum(Unit.Type.FEE).with(converter.at(transaction.getDateTime()))
                                        .getAmount();
                    if (mode == Mode.SAVING)
                    {
                        PortfolioTransaction.Type type = transaction.getType();
                        if (type == PortfolioTransaction.Type.DELIVERY_INBOUND
                                        || type == PortfolioTransaction.Type.DELIVERY_OUTBOUND)
                            value = transaction.getMonetaryAmount().with(converter.at(transaction.getDateTime()))
                                            .getAmount();
                        if (type.isLiquidation())
                            value *= -1;
                    }

                    if (value != 0)
                    {
                        // Closed trades transactions were already added and
                        // counted for "SUM/ALL" mode.
                        // They may or may not contains FEES or TAXES.
                        // In SUM mode ("ALL"), we still need to remove FEES and
                        // TAXES value from the profit of such closed trades,
                        // but we should not increase the number of "ALL"
                        // transactions a second time.
                        boolean isClosedTrade = transactions
                                        .contains(new TransactionPair<>(portfolio, transaction));

                        transactions.add(new TransactionPair<>(portfolio, transaction));

                        int index = (transaction.getDateTime().getYear() - startYear) * 12
                                        + transaction.getDateTime().getMonthValue() - 1;

                        InvestmentVehicle vehicle = transaction.getSecurity();
                        if (useConsolidateRetired && vehicle.isRetired())
                        {
                            sumRetired.values[index] += value;
                            sumRetired.sum += value;
                            if (mode != Mode.ALL || !isClosedTrade)
                                sumRetired.numTransactions[index] += 1;
                        }
                        else
                        {
                            Line line = vehicle2line.computeIfAbsent(vehicle, s -> new Line(s, false, noOfmonths));
                            line.values[index] += value;
                            line.sum += value;
                            if (mode != Mode.ALL || !isClosedTrade)
                                line.numTransactions[index] += 1;
                        }
                        sum.values[index] += value;
                        sum.sum += value;
                        if (mode != Mode.ALL || !isClosedTrade)
                            sum.numTransactions[index] += 1;
                    }
                }
            }
        }

        for (Account account : filteredClient.getAccounts())
        {
            for (AccountTransaction transaction : account.getTransactions()) // NOSONAR
            {
                if (!mode.isAccountTxIncluded(transaction))
                    continue;

                if (!checkIsInInterval.test(transaction))
                    continue;

                long value = 0;
                switch (mode)
                {
                    case TAXES:
                        if (transaction.getType() == AccountTransaction.Type.TAXES
                                        || transaction.getType() == AccountTransaction.Type.TAX_REFUND)
                        {
                            value = transaction.getMonetaryAmount().with(converter.at(transaction.getDateTime()))
                                            .getAmount();
                            if (transaction.getType().isDebit())
                                value *= -1;
                        }
                        else
                        {
                            value -= transaction.getUnitSum(Unit.Type.TAX).with(converter.at(transaction.getDateTime()))
                                            .getAmount();
                        }
                        break;
                    case FEES:
                        if (transaction.getType() == AccountTransaction.Type.FEES
                                        || transaction.getType() == AccountTransaction.Type.FEES_REFUND)
                        {
                            value = transaction.getMonetaryAmount().with(converter.at(transaction.getDateTime()))
                                            .getAmount();
                            if (transaction.getType().isDebit())
                                value *= -1;
                        }
                        else
                        {
                            value -= transaction.getUnitSum(Unit.Type.FEE).with(converter.at(transaction.getDateTime()))
                                            .getAmount();
                        }
                        break;
                    case TRADES:
                        break;
                    case ALL:
                        value = transaction.getMonetaryAmount().with(converter.at(transaction.getDateTime()))
                                        .getAmount();
                        if (transaction.getType().isDebit())
                            value *= -1;
                        break;
                    default:
                        value = (useGrossValue ? transaction.getGrossValue() : transaction.getMonetaryAmount())
                                        .with(converter.at(transaction.getDateTime())).getAmount();
                        if (transaction.getType().isDebit())
                            value *= -1;
                }

                if (value != 0)
                {
                    transactions.add(new TransactionPair<>(account, transaction));

                    int index = (transaction.getDateTime().getYear() - startYear) * 12
                                    + transaction.getDateTime().getMonthValue() - 1;

                    InvestmentVehicle vehicle = transaction.getSecurity() != null ? transaction.getSecurity() : account;
                    if (useConsolidateRetired && vehicle.isRetired())
                    {
                        sumRetired.values[index] += value;
                        sumRetired.sum += value;
                        sumRetired.numTransactions[index] += 1;

                    }
                    else
                    {
                        Line line = vehicle2line.computeIfAbsent(vehicle, s -> new Line(s, false, noOfmonths));
                        line.values[index] += value;
                        line.sum += value;
                        line.numTransactions[index] += 1;
                    }

                    sum.values[index] += value;
                    sum.sum += value;
                    sum.numTransactions[index] += 1;

                }
            }
        }
        this.transactions = transactions.stream().sorted(TransactionPair.BY_DATE).toList();
        this.lines = new ArrayList<>(vehicle2line.values());

        calculateExpectedDividends(now);
    }

    private void calculateExpectedDividends(LocalDate now)
    {
        this.expectedLines = new ArrayList<>();
        this.expectedSum = new Line(null, false, 0);
        this.vehicle2expected = new HashMap<>();
        this.expectedOnlyLines = new ArrayList<>();

        if (!showsExpectedDividends())
            return;

        record Payment(InvestmentVehicle vehicle, int index, long value)
        {
        }

        List<Payment> payments = new ArrayList<>();
        int length = 0;

        for (ExpectedDividend expected : new FutureDividendsCollector(client).collect(now, filteredClient))
        {
            LocalDate date = expected.event().getPaymentDate() != null ? expected.event().getPaymentDate()
                            : expected.event().getDate();

            int index = (date.getYear() - startYear) * 12 + date.getMonthValue() - 1;
            if (index < 0)
                continue;

            long value = expected.amount().with(converter.at(date)).getAmount();
            if (value == 0)
                continue;

            payments.add(new Payment(expected.security(), index, value));
            length = Math.max(length, index + 1);
        }

        if (payments.isEmpty())
            return;

        final int size = length;
        Map<InvestmentVehicle, Line> vehicle2line = new HashMap<>();
        Line total = new Line(null, false, size);

        for (Payment payment : payments)
        {
            Line line = vehicle2line.computeIfAbsent(payment.vehicle(), v -> new Line(v, false, size));
            line.values[payment.index()] += payment.value();
            line.sum += payment.value();
            line.numTransactions[payment.index()] += 1;

            total.values[payment.index()] += payment.value();
            total.sum += payment.value();
            total.numTransactions[payment.index()] += 1;
        }

        this.expectedLines = new ArrayList<>(vehicle2line.values());
        this.expectedSum = total;
        this.vehicle2expected = vehicle2line;

        // securities with expected but without booked payments get an empty
        // line so that the tables can show their expected payments
        Set<InvestmentVehicle> booked = new HashSet<>();
        lines.forEach(l -> booked.add(l.getVehicle()));
        for (InvestmentVehicle vehicle : vehicle2line.keySet())
        {
            boolean isConsolidated = useConsolidateRetired && vehicle.isRetired();
            if (!booked.contains(vehicle) && !isConsolidated)
                expectedOnlyLines.add(new Line(vehicle, false, noOfmonths));
        }
    }

    public void addUpdateListener(UpdateListener listener)
    {
        this.listeners.add(listener);
    }

    /* package */ void fireUpdateChange()
    {
        this.listeners.stream().forEach(UpdateListener::onUpdate);
    }

    public List<Trade> collectTrades(Client filteredClient)
    {
        var collector = new TradeCollector(filteredClient, converter, TradeGrouping.COMBINED, new SnapshotCache());
        List<Trade> trades = new ArrayList<>();
        getClient().getSecurities().forEach(s -> {
            try
            {
                trades.addAll(collector.collect(s));
            }
            catch (TradeCollectorException e)
            {
                PortfolioPlugin.log(e);
            }
        });
        return trades;
    }
}
