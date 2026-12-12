package name.abuchen.portfolio.datatransfer.actions;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;

import name.abuchen.portfolio.Messages;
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
    private final Client client;

    public DetectDuplicatesAction(Client client)
    {
        this.client = client;
    }

    @Override
    public Status process(AccountTransaction transaction, Account account)
    {
        return check(transaction, account.getTransactions());
    }

    @Override
    public Status process(PortfolioTransaction transaction, Portfolio portfolio)
    {
        return check(transaction, portfolio.getTransactions());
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

        Status status = check(entry.getAccountTransaction(), account.getTransactions());
        if (status.getCode() != Status.Code.OK)
            return status;
        return check(entry.getPortfolioTransaction(), portfolio.getTransactions());
    }

    @Override
    public Status process(AccountTransferEntry entry, Account source, Account target)
    {
        return check(entry.getSourceTransaction(), source.getTransactions());
    }

    @Override
    public Status process(PortfolioTransferEntry entry, Portfolio source, Portfolio target)
    {
        return check(entry.getTargetTransaction(), source.getTransactions());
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

    private Status check(AccountTransaction subject, List<AccountTransaction> transactions)
    {
        var equivalentTypes = equivalentTypesOf(subject.getType());

        for (AccountTransaction t : transactions)
        {
            if (!equivalentTypes.contains(t.getType()))
                continue;

            if (isPotentialDuplicate(subject, t))
                return new Status(Status.Code.WARNING, Messages.LabelPotentialDuplicate);
        }

        return Status.OK_STATUS;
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

    private Status check(PortfolioTransaction subject, List<PortfolioTransaction> transactions)
    {
        var equivalentTypes = equivalentTypesOf(subject.getType());

        for (var t : transactions)
        {
            if (!equivalentTypes.contains(t.getType()))
                continue;

            if (isPotentialDuplicate(subject, t))
                return new Status(Status.Code.WARNING, Messages.LabelPotentialDuplicate);
        }

        return Status.OK_STATUS;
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

    private boolean isPotentialDuplicate(Transaction subject, Transaction other)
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
        if (a.toLocalTime().equals(LocalTime.MIDNIGHT) || b.toLocalTime().equals(LocalTime.MIDNIGHT))
            return true;

        return a.truncatedTo(ChronoUnit.MINUTES).equals(b.truncatedTo(ChronoUnit.MINUTES));
    }

    private boolean hasEquivalentInterestAmount(Transaction subject, Transaction other)
    {
        if (!(subject instanceof AccountTransaction accountTransaction)
                        || accountTransaction.getType() != AccountTransaction.Type.INTEREST)
            return false;

        long subjectTax = subject.getUnitSum(Unit.Type.TAX).getAmount();
        long otherTax = other.getUnitSum(Unit.Type.TAX).getAmount();
        return (subjectTax > 0 && otherTax == 0 && subject.getGrossValue().getAmount() == other.getAmount())
                        || (otherTax > 0 && subjectTax == 0 && other.getGrossValue().getAmount() == subject.getAmount());
    }

    private boolean hasMissingDividendShares(Transaction subject, Transaction other)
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
