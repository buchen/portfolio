package name.abuchen.portfolio.datatransfer.actions;

import java.text.MessageFormat;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.datatransfer.ImportAction;
import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.BuySellEntry;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.Transaction.Unit;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.Values;

public class CheckValidTypesAction implements ImportAction
{
    @Override
    public Status process(AccountTransaction transaction, Account account)
    {
        switch (transaction.getType())
        {
            case BUY:
            case SELL:
            case TRANSFER_IN:
            case TRANSFER_OUT:
                return new Status(Status.Code.ERROR, MessageFormat.format(Messages.MsgCheckInvalidTransactionType,
                                transaction.getType().toString()), "invalid-type", "type"); //$NON-NLS-1$ //$NON-NLS-2$
            case DEPOSIT:
            case DIVIDENDS:
            case INTEREST:
            case INTEREST_CHARGE:
            case TAX_REFUND:
            case TAXES:
            case REMOVAL:
            case FEES:
            case FEES_REFUND:
                return checkUnits(transaction);
            default:
                throw new UnsupportedOperationException();
        }
    }

    private Status checkUnits(AccountTransaction transaction)
    {
        // same rules as the transaction dialog: only dividends and interest
        // can carry taxes, only dividends can carry fees

        var type = transaction.getType();

        if (type != AccountTransaction.Type.DIVIDENDS && type != AccountTransaction.Type.INTEREST)
        {
            var taxes = nonZeroTotals(transaction, Unit.Type.TAX);
            if (!taxes.isEmpty())
                return new Status(Status.Code.ERROR, MessageFormat.format(
                                Messages.MsgCheckTransactionTypeCannotHaveTaxes, type, taxes),
                                "taxes-not-allowed", "units"); //$NON-NLS-1$ //$NON-NLS-2$
        }

        if (type != AccountTransaction.Type.DIVIDENDS)
        {
            var fees = nonZeroTotals(transaction, Unit.Type.FEE);
            if (!fees.isEmpty())
                return new Status(Status.Code.ERROR, MessageFormat.format(
                                Messages.MsgCheckTransactionTypeCannotHaveFees, type, fees),
                                "fees-not-allowed", "units"); //$NON-NLS-1$ //$NON-NLS-2$
        }

        return Status.OK_STATUS;
    }

    /**
     * Totals per currency, because units in a currency other than the
     * transaction's must be reported here, not make the check throw.
     */
    private static String nonZeroTotals(AccountTransaction transaction, Unit.Type type)
    {
        var totals = transaction.getUnits().filter(u -> u.getType() == type).map(Unit::getAmount)
                        .collect(Collectors.groupingBy(Money::getCurrencyCode, LinkedHashMap::new,
                                        Collectors.summingLong(Money::getAmount)));

        return totals.entrySet().stream().filter(e -> e.getValue() != 0)
                        .map(e -> Values.Money.format(Money.of(e.getKey(), e.getValue())))
                        .collect(Collectors.joining(", ")); //$NON-NLS-1$
    }

    @Override
    public Status process(PortfolioTransaction transaction, Portfolio portfolio)
    {
        switch (transaction.getType())
        {
            case BUY:
            case SELL:
            case TRANSFER_IN:
            case TRANSFER_OUT:
                return new Status(Status.Code.ERROR, MessageFormat.format(Messages.MsgCheckInvalidTransactionType,
                                transaction.getType().toString()), "invalid-type", "type"); //$NON-NLS-1$ //$NON-NLS-2$
            case DELIVERY_INBOUND:
            case DELIVERY_OUTBOUND:
                return Status.OK_STATUS;
            default:
                throw new UnsupportedOperationException();
        }
    }

    @Override
    public Status process(BuySellEntry entry, Account account, Portfolio portfolio)
    {
        switch (entry.getPortfolioTransaction().getType())
        {
            case BUY:
            case SELL:
                return Status.OK_STATUS;
            case TRANSFER_IN:
            case TRANSFER_OUT:
            case DELIVERY_INBOUND:
            case DELIVERY_OUTBOUND:
                return new Status(Status.Code.ERROR, MessageFormat.format(Messages.MsgCheckInvalidTransactionType,
                                entry.getPortfolioTransaction().getType().toString()));
            default:
                throw new UnsupportedOperationException();
        }
    }
}
