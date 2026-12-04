package name.abuchen.portfolio.snapshot;

import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.SecurityEvent.DividendEvent;
import name.abuchen.portfolio.money.Money;

/**
 * A dividend payment that is expected for the holding of a security in one
 * portfolio, but that has not been booked yet.
 *
 * @param security
 *            the security paying the dividend
 * @param portfolio
 *            the portfolio holding the shares
 * @param account
 *            the reference account of the portfolio (may be null)
 * @param event
 *            the dividend event with ex-date, payment date and amount per
 *            share
 * @param shares
 *            the shares held at the end of the day before the ex-date
 * @param amount
 *            the gross amount (shares times amount per share) in the currency
 *            of the dividend event; taxes are not estimated
 */
public record ExpectedDividend(Security security, Portfolio portfolio, Account account, DividendEvent event,
                long shares, Money amount)
{
}
