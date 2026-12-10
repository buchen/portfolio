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

public class PaymentsPerQuarterChartBuilder implements PaymentsChartBuilder
{
    private static class DividendPerQuarterChartToolTip extends TimelineChartToolTip
    {
        private Consumer<TabularDataSource> selectionListener;

        public DividendPerQuarterChartToolTip(Chart chart, Consumer<TabularDataSource> selectionListener)
        {
            super(chart);
            this.selectionListener = selectionListener;

            enableCategory(true);
        }

        @Override
        protected void createComposite(Composite parent)
        {
            PaymentsViewModel model = (PaymentsViewModel) getChart().getData(PaymentsViewModel.class.getSimpleName());

            int quarter = (Integer) getFocusedObject();

            IAxis xAxis = getChart().getAxisSet().getXAxes()[0];
            TabularDataSource source = new TabularDataSource(
                            Messages.LabelPaymentsPerQuarter + " - " + xAxis.getCategorySeries()[quarter], //$NON-NLS-1$
                            builder -> buildTabularData(model, quarter, builder));

            source.createPlainComposite(parent);

            selectionListener.accept(source);
        }

        private void buildTabularData(PaymentsViewModel model, int quarter, TabularDataSource.Builder builder)
        {
            int totalNoOfMonths = model.getNoOfMonths();
            int noOfYears = (totalNoOfMonths / 12) + (totalNoOfMonths % 12 > quarter * 3 ? 1 : 0);

            List<Period> periods = new ArrayList<>();
            for (int year = 0; year < noOfYears; year++)
            {
                int index = year * 12 + quarter * 3;
                periods.add(new Period(String.valueOf(model.getStartYear() + year),
                                PaymentsColors.getColor(model.getStartYear() + year), index,
                                Math.min(index + 3, totalNoOfMonths)));
            }

            PaymentsTooltipTable.build(model, builder, periods,
                            PaymentsTooltipTable.expectedPeriods(model, quarter * 3, 3));
        }
    }

    @Override
    public String getLabel()
    {
        return Messages.LabelPaymentsPerQuarter;
    }

    @Override
    public int getTabIndex()
    {
        return 4;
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

        setCategorySeries(chart);

        IAxis yAxis = chart.getAxisSet().getYAxis(0);
        yAxis.getTitle().setVisible(false);
        yAxis.getTick().setVisible(true);
        yAxis.setPosition(Position.Secondary);
        yAxis.getTick().setFormat(new ThousandsNumberFormat());

        new DividendPerQuarterChartToolTip(chart, selectionListener);

    }

    private void setCategorySeries(Chart chart)
    {
        String[] labels = new String[4];
        for (int ii = 0; ii < 4; ii++)
        {
            String label = String.format("Q%d", ii + 1); //$NON-NLS-1$
            labels[ii] = label;
        }
        chart.getAxisSet().getXAxis(0).setCategorySeries(labels);
    }

    @Override
    public void createSeries(Chart chart, PaymentsViewModel model)
    {
        chart.setData(PaymentsViewModel.class.getSimpleName(), model);

        for (int index = 0; index < model.getNoOfMonths(); index += 12)
        {
            int year = model.getStartYear() + (index / 12);

            var barSeries = (IBarSeries<?>) chart.getSeriesSet().createSeries(SeriesType.BAR, String.valueOf(year));

            // one value per quarter (stacked series must not be longer than
            // the categories)
            int months = Math.min(12, model.getNoOfMonths() - index);
            double[] series = new double[(months + 2) / 3];
            for (int ii = 0; ii < months; ii++)
            {
                series[ii / 3] = series[ii / 3] + model.getSum().getValue(index + ii) / Values.Amount.divider();
            }
            barSeries.setYSeries(series);

            barSeries.setBarColor(PaymentsColors.getColor(year));
            barSeries.setBarPadding(25);

            // the expected payments of the current year are stacked on top
            if (model.showsExpectedDividends() && year == LocalDate.now().getYear())
                barSeries.enableStack(true);
        }

        PaymentsExpectedSeries.createBarSeries(chart, model, 4);
    }
}
