package name.abuchen.portfolio.ui.views.payments;

import java.text.DateFormatSymbols;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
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
import name.abuchen.portfolio.ui.util.TabularDataSource.Builder;
import name.abuchen.portfolio.ui.util.chart.TimelineChartToolTip;
import name.abuchen.portfolio.ui.util.format.ThousandsNumberFormat;
import name.abuchen.portfolio.ui.views.payments.PaymentsTooltipTable.Period;

public class PaymentsPerMonthChartBuilder implements PaymentsChartBuilder
{
    private static class DividendPerMonthChartToolTip extends TimelineChartToolTip
    {
        private Consumer<TabularDataSource> selectionListener;

        public DividendPerMonthChartToolTip(Chart chart, Consumer<TabularDataSource> selectionListener)
        {
            super(chart);
            this.selectionListener = selectionListener;

            enableCategory(true);
        }

        @Override
        protected void createComposite(Composite parent)
        {
            PaymentsViewModel model = (PaymentsViewModel) getChart().getData(PaymentsViewModel.class.getSimpleName());

            int month = (Integer) getFocusedObject();

            IAxis xAxis = getChart().getAxisSet().getXAxes()[0];
            TabularDataSource source = new TabularDataSource(
                            Messages.LabelPaymentsPerMonth + " - " + xAxis.getCategorySeries()[month], //$NON-NLS-1$
                            builder -> buildTabularData(model, month, builder));

            source.createPlainComposite(parent);

            selectionListener.accept(source);
        }

        private void buildTabularData(PaymentsViewModel model, int month, Builder builder)
        {
            int totalNoOfMonths = model.getNoOfMonths();
            int noOfYears = (totalNoOfMonths / 12) + (totalNoOfMonths % 12 > month ? 1 : 0);

            List<Period> periods = new ArrayList<>();
            for (int year = 0; year < noOfYears; year++)
            {
                int index = year * 12 + month;
                periods.add(new Period(String.valueOf(model.getStartYear() + year),
                                PaymentsColors.getColor(model.getStartYear() + year), index, index + 1));
            }

            PaymentsTooltipTable.build(model, builder, periods, PaymentsTooltipTable.expectedPeriods(model, month, 1));
        }
    }

    @Override
    public String getLabel()
    {
        return Messages.LabelPaymentsPerMonth;
    }

    @Override
    public int getTabIndex()
    {
        return 3;
    }

    @Override
    public void configure(Chart chart, Consumer<TabularDataSource> selectionListener)
    {
        IAxis xAxis = chart.getAxisSet().getXAxis(0);
        xAxis.getTick().setVisible(true);
        xAxis.getTitle().setVisible(false);
        xAxis.getTitle().setText(Messages.ColumnMonth);
        xAxis.getGrid().setStyle(LineStyle.NONE);
        xAxis.enableCategory(true);

        // format symbols returns 13 values as some calendars have 13 months
        xAxis.setCategorySeries(Arrays.copyOfRange(new DateFormatSymbols().getShortMonths(), 0, 12));

        IAxis yAxis = chart.getAxisSet().getYAxis(0);
        yAxis.getTitle().setVisible(false);
        yAxis.getTick().setVisible(true);
        yAxis.setPosition(Position.Secondary);
        yAxis.getTick().setFormat(new ThousandsNumberFormat());

        chart.setData(DividendPerMonthChartToolTip.class.getSimpleName(),
                        new DividendPerMonthChartToolTip(chart, selectionListener));
    }

    @Override
    public void createSeries(Chart chart, PaymentsViewModel model)
    {
        chart.setData(PaymentsViewModel.class.getSimpleName(), model);

        for (int index = 0; index < model.getNoOfMonths(); index += 12)
        {
            int year = model.getStartYear() + (index / 12);

            var barSeries = (IBarSeries<?>) chart.getSeriesSet().createSeries(SeriesType.BAR, String.valueOf(year));

            double[] series = new double[Math.min(12, model.getNoOfMonths() - index)];
            for (int ii = 0; ii < series.length; ii++)
                series[ii] = model.getSum().getValue(index + ii) / Values.Amount.divider();
            barSeries.setYSeries(series);

            barSeries.setBarColor(PaymentsColors.getColor(year));
            barSeries.setBarPadding(25);

            // the expected payments of the current year are stacked on top
            if (model.showsExpectedDividends() && year == LocalDate.now().getYear())
                barSeries.enableStack(true);
        }

        PaymentsExpectedSeries.createBarSeries(chart, model, 12);
    }
}
