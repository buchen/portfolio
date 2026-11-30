package name.abuchen.portfolio.ui.views.payments;

import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.ui.views.payments.PaymentsViewModel.Line;

/**
 * Formats a cell of the payments tables with booked and expected payments.
 */
/* package */ final class PaymentsMatrixCell
{
    /* package */ static final String EXPECTED_MARKER = "*"; //$NON-NLS-1$

    private PaymentsMatrixCell()
    {
    }

    /**
     * Formats the booked value and - if any - the expected value marked with
     * an asterisk, for example "84,84 + 9,30*" or "9,30*".
     */
    /* package */ static String format(Line line, long booked, long expected)
    {
        if (expected == 0)
            return line.getVehicle() != null ? Values.Amount.formatNonZero(booked) : Values.Amount.format(booked);

        if (booked == 0)
            return Values.Amount.format(expected) + EXPECTED_MARKER;

        return Values.Amount.format(booked) + " + " + Values.Amount.format(expected) + EXPECTED_MARKER; //$NON-NLS-1$
    }
}
