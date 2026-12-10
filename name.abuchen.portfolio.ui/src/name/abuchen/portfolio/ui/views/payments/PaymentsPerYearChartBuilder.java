package name.abuchen.portfolio.ui.views.payments;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.eclipse.swt.widgets.Composite;
import org.eclipse.swtchart.Chart;
import org.eclipse.swtchart.IAxis;
import org.eclipse.swtchart.IAxis.Position;
import org.eclipse.swtchart.IBarSeries;
import org.eclipse.swtchart.ISeries.SeriesType;
import org.eclipse.swtchart.LineStyle;

import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.ui.Messages;
import name.abuchen.portfolio.ui.util.TabularDataSource;
import name.abuchen.portfolio.ui.util.chart.TimelineChartToolTip;
import name.abuchen.portfolio.ui.util.format.ThousandsNumberFormat;
import name.abuchen.portfolio.ui.views.payments.PaymentsTooltipTable.Period;
import name.abuchen.portfolio.ui.views.payments.PaymentsViewModel.Line;

public class PaymentsPerYearChartBuilder implements PaymentsChartBuilder
{
    private static class DividendPerYearToolTip extends TimelineChartToolTip
    {
        private Consumer<TabularDataSource> selectionListener;

        public DividendPerYearToolTip(Chart chart, Consumer<TabularDataSource> selectionListener)
        {
            super(chart);
            this.selectionListener = selectionListener;

            enableCategory(true);
        }

        @Override
        protected void createComposite(Composite parent)
        {
            PaymentsViewModel model = (PaymentsViewModel) getChart().getData(PaymentsViewModel.class.getSimpleName());

            int year = (Integer) getFocusedObject();

            TabularDataSource source = new TabularDataSource(
                            Messages.LabelPaymentsPerYear + " - " + (model.getStartYear() + year), //$NON-NLS-1$
                            builder -> buildTabularData(model, year, builder));

            source.createPlainComposite(parent);

            selectionListener.accept(source);
        }

        private void buildTabularData(PaymentsViewModel model, int year, TabularDataSource.Builder builder)
        {
            int totalNoOfMonths = model.getNoOfMonths();
            int index = year * 12;

            List<Period> periods = new ArrayList<>();
            if (index < totalNoOfMonths)
                periods.add(new Period(String.valueOf(model.getStartYear() + year),
                                PaymentsColors.getColor(model.getStartYear() + year), index,
                                Math.min(index + 12, totalNoOfMonths)));

            List<Period> expectedPeriods = PaymentsTooltipTable.expectedPeriods(model, 0, 12).stream()
                            .filter(p -> p.from() == index).toList();

            PaymentsTooltipTable.build(model, builder, periods, expectedPeriods);
        }
    }

    @Override
    public String getLabel()
    {
        return Messages.LabelPaymentsPerYear;
    }

    @Override
    public int getTabIndex()
    {
        return 5;
    }

    @Override
    public void configure(Chart chart, Consumer<TabularDataSource> selectionListener)
    {
        IAxis xAxis = chart.getAxisSet().getXAxis(0);
        xAxis.getTick().setVisible(true);
        xAxis.getTitle().setVisible(false);
        xAxis.getTitle().setText(Messages.ColumnYear);
        xAxis.getGrid().setStyle(LineStyle.NONE);
        xAxis.enableCategory(true);

        IAxis yAxis = chart.getAxisSet().getYAxis(0);
        yAxis.getTitle().setVisible(false);
        yAxis.getTick().setVisible(true);
        yAxis.setPosition(Position.Secondary);
        yAxis.getTick().setFormat(new ThousandsNumberFormat());

        new DividendPerYearToolTip(chart, selectionListener);
    }

    @Override
    public void createSeries(Chart chart, PaymentsViewModel model)
    {
        chart.setData(PaymentsViewModel.class.getSimpleName(), model);

        updateCategorySeries(chart, model);

        int startYear = model.getStartYear();

        double[] series = new double[LocalDate.now().getYear() - startYear + 1];

        for (int index = 0; index < model.getNoOfMonths(); index += 12)
        {
            int year = (index / 12);

            long total = 0;

            int months = Math.min(12, model.getNoOfMonths() - index);
            for (int ii = 0; ii < months; ii++)
                total += model.getSum().getValue(index + ii);

            series[year] = total / Values.Amount.divider();
        }

        for (int i = 0; i <= series.length - 1; i++)
            {
                int year = model.getStartYear() + i;
                var barSeries = (IBarSeries<?>) chart.getSeriesSet().createSeries(SeriesType.BAR, String.valueOf(year));

                double[] seriesX = new double[getLastYear(model) - startYear + 1];
                seriesX[i] = series[i];

                barSeries.setYSeries(seriesX);

                barSeries.setBarColor(PaymentsColors.getColor(year));
                barSeries.setBarPadding(25);
                barSeries.setBarOverlay(true);

                // the expected payments are stacked on top
                if (model.showsExpectedDividends())
                    barSeries.enableStack(true);
            }

        createExpectedSeries(chart, model);
    }

    private void createExpectedSeries(Chart chart, PaymentsViewModel model)
    {
        if (!model.showsExpectedDividends())
            return;

        int startYear = model.getStartYear();
        Line expected = model.getExpectedSum();

        for (int index = 0; index < expected.getNoOfMonths(); index += 12)
        {
            long total = 0;
            for (int ii = 0; ii < 12; ii++)
                total += expected.getValueOrZero(index + ii);

            if (total == 0)
                continue;

            int year = startYear + (index / 12);
            var barSeries = (IBarSeries<?>) chart.getSeriesSet().createSeries(SeriesType.BAR,
                            PaymentsViewModel.getExpectedLabel(year));

            double[] seriesX = new double[getLastYear(model) - startYear + 1];
            seriesX[index / 12] = total / Values.Amount.divider();
            barSeries.setYSeries(seriesX);

            barSeries.setBarColor(PaymentsColors.getExpectedColor(year));
            barSeries.setBarPadding(25);
            barSeries.setBarOverlay(true);
            barSeries.enableStack(true);
        }
    }

    /**
     * Returns the last year shown: the current year or a later year with
     * expected payments.
     */
    private int getLastYear(PaymentsViewModel model)
    {
        int lastYear = LocalDate.now().getYear();
        if (model.showsExpectedDividends())
            lastYear = Math.max(lastYear, model.getLastExpectedYear());
        return lastYear;
    }

    private void updateCategorySeries(Chart chart, PaymentsViewModel model)
    {
        int startYear = model.getStartYear();
        String[] labels = new String[getLastYear(model) - startYear + 1];
        for (int ii = 0; ii < labels.length; ii++)
            labels[ii] = String.format("%02d", (startYear + ii) % 100); //$NON-NLS-1$
        chart.getAxisSet().getXAxis(0).setCategorySeries(labels);
    }
}
