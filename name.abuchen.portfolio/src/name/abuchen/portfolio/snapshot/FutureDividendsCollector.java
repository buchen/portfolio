package name.abuchen.portfolio.snapshot;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.BiPredicate;

import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.SecurityEvent.DividendEvent;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.snapshot.filter.ReadOnlyPortfolio;

/**
 * Determines the dividend payments that are expected for the holdings of a
 * client, based on the dividend events of the securities (for example
 * retrieved from DivvyDiary).
 * <p/>
 * A dividend is expected if
 * <ul>
 * <li>its payment date (or, if missing, its ex-date) is not older than the
 * look-back period - the user may have forgotten to book a recent
 * payment,</li>
 * <li>a portfolio holds shares at the end of the day before the ex-date,
 * and</li>
 * <li>no dividend transaction has been booked for this portfolio yet.</li>
 * </ul>
 * The shares include all portfolio transactions dated before the ex-date, also
 * those dated after today: a purchase recorded before the ex-date is entitled
 * to the dividend. For an ex-date in the future, these are the current
 * holdings.
 * <p/>
 * Booked dividend transactions of the security with the same ex-date are
 * assigned to the portfolios holding shares, each transaction covering one
 * portfolio. The user may book dividends on another account than the
 * reference account, for example on an account in the currency of the
 * dividend. Therefore a portfolio takes, in this order,
 * <ol>
 * <li>a transaction on its reference account with the same number of
 * shares,</li>
 * <li>a transaction on any account with the same number of shares,</li>
 * <li>a transaction on its reference account,</li>
 * <li>any remaining transaction.</li>
 * </ol>
 * Transactions without ex-date are matched to the dividend event by their
 * booking date (see {@link DividendEvent#findExDateByPaymentDate}).
 * <p/>
 * Known limitations of the matching:
 * <ul>
 * <li>Transactions without ex-date are matched to the event with the closest
 * payment date within five days. If two payment dates lie close together, a
 * transaction may be matched to the wrong event.</li>
 * <li>Transactions without ex-date cannot be matched to events without payment
 * date.</li>
 * <li>If transactions do not carry the number of shares, and several
 * portfolios share the reference account or book on the same other account,
 * only the number of booked transactions is reliable, not which portfolio
 * they belong to. The same applies if several events have the same ex-date
 * (for example a regular and a special dividend).</li>
 * </ul>
 * The amount is the gross amount (shares times amount per share) in the
 * currency of the dividend event. Taxes are not estimated.
 */
public class FutureDividendsCollector
{
    /**
     * Default number of days a past payment is still expected.
     */
    public static final int DEFAULT_LOOK_BACK_DAYS = 10;

    /**
     * A booked dividend transaction and the account it is booked on.
     */
    private record Booking(Account account, AccountTransaction transaction)
    {
        long shares()
        {
            return transaction.getShares();
        }
    }

    private final Client client;
    private final int lookBackDays;

    public FutureDividendsCollector(Client client)
    {
        this(client, DEFAULT_LOOK_BACK_DAYS);
    }

    public FutureDividendsCollector(Client client, int lookBackDays)
    {
        if (lookBackDays < 0)
            throw new IllegalArgumentException("lookBackDays must not be negative: " + lookBackDays); //$NON-NLS-1$

        this.client = client;
        this.lookBackDays = lookBackDays;
    }

    /**
     * Returns the expected dividends sorted by payment date (or ex-date if the
     * payment date is missing).
     *
     * @param today
     *            the reference date for the look-back period
     */
    public List<ExpectedDividend> collect(LocalDate today)
    {
        var earliest = today.minusDays(lookBackDays);
        var booked = collectBookings();

        List<ExpectedDividend> answer = new ArrayList<>();

        for (Security security : client.getSecurities())
        {
            // events with the same ex-date share the booked transactions
            Map<LocalDate, List<DividendEvent>> eventsByExDate = new TreeMap<>();
            for (var event : dividendEvents(security))
            {
                if (!relevantDate(event).isBefore(earliest))
                    eventsByExDate.computeIfAbsent(event.getDate(), d -> new ArrayList<>()).add(event);
            }

            for (var entry : eventsByExDate.entrySet())
            {
                var exDate = entry.getKey();

                List<Booking> bookings = new ArrayList<>(
                                booked.getOrDefault(security, Map.of()).getOrDefault(exDate, List.of()));

                for (var event : entry.getValue())
                    collectForEvent(security, event, bookings, answer);
            }
        }

        answer.sort(Comparator.comparing((ExpectedDividend d) -> relevantDate(d.event()))
                        .thenComparing(d -> d.security().getName(), Comparator.nullsLast(String::compareTo)));

        return answer;
    }

    /**
     * Returns the expected dividends for the portfolios of a filtered client
     * (see {@link name.abuchen.portfolio.snapshot.filter.ClientFilter}).
     * <p/>
     * The booked transactions are matched against the whole client: a
     * filtered client lacks the holdings of the portfolios left out (whose
     * dividends may be booked on a shared reference account) and the copies of
     * scaled transactions lack the ex-date. Only then the expected dividends
     * are limited to the portfolios of the filtered client, with the shares
     * held there (a weighted filter scales the shares).
     *
     * @param today
     *            the reference date for the look-back period
     * @param filteredClient
     *            the client returned by the filter for the client of this
     *            collector
     */
    public List<ExpectedDividend> collect(LocalDate today, Client filteredClient)
    {
        Map<Portfolio, List<Portfolio>> filteredPortfolios = new HashMap<>();
        for (Portfolio portfolio : filteredClient.getPortfolios())
            filteredPortfolios.computeIfAbsent(sourceOf(portfolio), p -> new ArrayList<>()).add(portfolio);

        List<ExpectedDividend> answer = new ArrayList<>();

        for (var expected : collect(today))
        {
            var portfolios = filteredPortfolios.get(expected.portfolio());
            if (portfolios == null)
                continue;

            long shares = portfolios.stream() //
                            .mapToLong(p -> sharesBefore(p, expected.security(), expected.event().getDate())) //
                            .sum();
            if (shares <= 0)
                continue;

            answer.add(shares == expected.shares() ? expected
                            : new ExpectedDividend(expected.security(), expected.portfolio(), expected.account(),
                                            expected.event(), shares,
                                            grossAmount(shares, expected.event().getAmount())));
        }

        return answer;
    }

    private static Portfolio sourceOf(Portfolio portfolio)
    {
        var answer = portfolio;
        while (answer instanceof ReadOnlyPortfolio readOnly)
            answer = readOnly.getSource();
        return answer;
    }

    /**
     * Adds the expected dividends of the event for all portfolios holding
     * shares that are not covered by one of the booked transactions. Covering
     * transactions are removed from the list.
     */
    private void collectForEvent(Security security, DividendEvent event, List<Booking> bookings,
                    List<ExpectedDividend> answer)
    {
        Map<Portfolio, Long> holdings = new LinkedHashMap<>();
        for (Portfolio portfolio : client.getPortfolios())
        {
            long shares = sharesBefore(portfolio, security, event.getDate());
            if (shares > 0)
                holdings.put(portfolio, shares);
        }

        List<Portfolio> uncovered = new ArrayList<>(holdings.keySet());

        // 1. reference account and same number of shares
        cover(uncovered, bookings, (p, b) -> isReferenceAccount(p, b) && b.shares() == holdings.get(p));
        // 2. any account and same number of shares
        cover(uncovered, bookings, (p, b) -> b.shares() == holdings.get(p));
        // 3. reference account
        cover(uncovered, bookings, FutureDividendsCollector::isReferenceAccount);
        // 4. any remaining transaction
        cover(uncovered, bookings, (p, b) -> true);

        for (Portfolio portfolio : uncovered)
        {
            long shares = holdings.get(portfolio);
            answer.add(new ExpectedDividend(security, portfolio, portfolio.getReferenceAccount(), event, shares,
                            grossAmount(shares, event.getAmount())));
        }
    }

    /**
     * Removes each portfolio for which a matching transaction exists, and
     * removes that transaction. If several transactions match, those not on
     * the reference account of another uncovered portfolio are preferred.
     */
    private static void cover(List<Portfolio> uncovered, List<Booking> bookings,
                    BiPredicate<Portfolio, Booking> matches)
    {
        var iterator = uncovered.iterator();
        while (iterator.hasNext() && !bookings.isEmpty())
        {
            var portfolio = iterator.next();

            // prefer a booking that is not on the reference account of another
            // uncovered portfolio - that portfolio may still need it
            var match = bookings.stream() //
                            .filter(b -> matches.test(portfolio, b)) //
                            .min(Comparator.comparing(b -> isClaimedByOther(uncovered, portfolio, b)));
            if (match.isPresent())
            {
                bookings.remove(match.get());
                iterator.remove();
            }
        }
    }

    private static boolean isClaimedByOther(List<Portfolio> uncovered, Portfolio portfolio, Booking booking)
    {
        return uncovered.stream().anyMatch(p -> p != portfolio && isReferenceAccount(p, booking));
    }

    private static boolean isReferenceAccount(Portfolio portfolio, Booking booking)
    {
        return portfolio.getReferenceAccount() != null && portfolio.getReferenceAccount() == booking.account();
    }

    /**
     * Returns the dividend events with ex-date and amount, i.e. those for
     * which an expected payment can be calculated.
     */
    private static List<DividendEvent> dividendEvents(Security security)
    {
        return datedDividendEvents(security).stream() //
                        .filter(e -> e.getAmount() != null) //
                        .toList();
    }

    /**
     * Returns all dividend events with ex-date. Bookings are matched against
     * all of them, also those without amount, so that a booking does not
     * cover a neighboring event instead.
     */
    private static List<DividendEvent> datedDividendEvents(Security security)
    {
        return security.getEvents().stream() //
                        .filter(DividendEvent.class::isInstance) //
                        .map(DividendEvent.class::cast) //
                        .filter(e -> e.getDate() != null) //
                        .toList();
    }

    private static LocalDate relevantDate(DividendEvent event)
    {
        return event.getPaymentDate() != null ? event.getPaymentDate() : event.getDate();
    }

    /**
     * Collects per security and ex-date all booked dividend transactions.
     */
    private Map<Security, Map<LocalDate, List<Booking>>> collectBookings()
    {
        Map<Security, List<DividendEvent>> eventsBySecurity = new HashMap<>();
        Map<Security, Map<LocalDate, List<Booking>>> answer = new HashMap<>();

        for (Account account : client.getAccounts())
        {
            for (AccountTransaction t : account.getTransactions())
            {
                if (t.getType() != AccountTransaction.Type.DIVIDENDS || t.getSecurity() == null)
                    continue;

                var security = t.getSecurity();

                Optional<LocalDate> exDate;
                if (t.getExDate() != null)
                {
                    exDate = Optional.of(t.getExDate().toLocalDate());
                }
                else
                {
                    var events = eventsBySecurity.computeIfAbsent(security,
                                    FutureDividendsCollector::datedDividendEvents);
                    exDate = DividendEvent.findExDateByPaymentDate(t.getDateTime().toLocalDate(), events);
                }

                exDate.ifPresent(date -> answer.computeIfAbsent(security, s -> new HashMap<>())
                                .computeIfAbsent(date, d -> new ArrayList<>()).add(new Booking(account, t)));
            }
        }

        return answer;
    }

    /**
     * Returns the shares of the security held in the portfolio at the end of
     * the day before the ex-date.
     */
    private static long sharesBefore(Portfolio portfolio, Security security, LocalDate exDate)
    {
        long shares = 0;

        for (PortfolioTransaction t : portfolio.getTransactions())
        {
            if (!security.equals(t.getSecurity()))
                continue;

            if (!t.getDateTime().toLocalDate().isBefore(exDate))
                continue;

            shares += t.getType().isPurchase() ? t.getShares() : -t.getShares();
        }

        return shares;
    }

    private static Money grossAmount(long shares, Money amountPerShare)
    {
        var amount = BigDecimal.valueOf(amountPerShare.getAmount()) //
                        .multiply(BigDecimal.valueOf(shares)) //
                        .divide(Values.Share.getBigDecimalFactor(), 0, RoundingMode.HALF_UP);

        return Money.of(amountPerShare.getCurrencyCode(), amount.longValue());
    }
}
