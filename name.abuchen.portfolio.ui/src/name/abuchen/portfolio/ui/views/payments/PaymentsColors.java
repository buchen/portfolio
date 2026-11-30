package name.abuchen.portfolio.ui.views.payments;

import org.eclipse.swt.graphics.Color;

import name.abuchen.portfolio.ui.util.Colors;

public class PaymentsColors
{
    private PaymentsColors()
    {
    }

    public static Color getColor(int year)
    {
        return PaymentsPalette.instance().getCyclic(year);
    }

    /**
     * Returns the color of the expected payments of the given year: a brighter
     * variant of the color of the year.
     */
    public static Color getExpectedColor(int year)
    {
        return Colors.brighter(getColor(year));
    }
}
