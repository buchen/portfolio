package name.abuchen.portfolio.ui.views.payments;

import java.time.LocalDate;

import org.eclipse.swtchart.Chart;
import org.eclipse.swtchart.IBarSeries;
import org.eclipse.swtchart.ISeries.SeriesType;

import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.ui.views.payments.PaymentsViewModel.Line;

/**
 * Creates the chart series of the expected dividend payments.
 */
/* package */ final class PaymentsExpectedSeries
{
    private PaymentsExpectedSeries()
    {
    }

    /**
     * Creates one bar series "&lt;year&gt;*" per year with expected payments.
     * The series of the current year is stacked on the bars of the booked
     * payments of the current year (which must be stack enabled, too). The
     * series of other years are separate bars.
     *
     * @param categoriesPerYear
     *            12 for months, 4 for quarters
     */
    /* package */ static void createBarSeries(Chart chart, PaymentsViewModel model, int categoriesPerYear)
    {
        if (!model.showsExpectedDividends())
            return;

        int monthsPerCategory = 12 / categoriesPerYear;
        int currentYear = LocalDate.now().getYear();
        Line expected = model.getExpectedSum();

        for (int index = 0; index < expected.getNoOfMonths(); index += 12)
        {
            int year = model.getStartYear() + (index / 12);

            double[] series = new double[categoriesPerYear];
            boolean hasValue = false;
            for (int month = 0; month < 12; month++)
            {
                long value = expected.getValueOrZero(index + month);
                series[month / monthsPerCategory] += value / Values.Amount.divider();
                hasValue |= value != 0;
            }

            if (!hasValue)
                continue;

            var barSeries = (IBarSeries<?>) chart.getSeriesSet().createSeries(SeriesType.BAR,
                            PaymentsViewModel.getExpectedLabel(year));
            barSeries.setYSeries(series);
            barSeries.setBarColor(PaymentsColors.getExpectedColor(year));
            barSeries.setBarPadding(25);
            barSeries.enableStack(year == currentYear);
        }
    }
}
