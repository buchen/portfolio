package name.abuchen.portfolio.ui.views.payments;

import java.time.LocalDate;
import java.time.Month;
import java.time.format.DateTimeFormatter;
import java.util.function.ToLongFunction;

import org.eclipse.jface.action.IMenuManager;
import org.eclipse.jface.layout.TableColumnLayout;
import org.eclipse.jface.viewers.ColumnLabelProvider;
import org.eclipse.jface.viewers.ColumnPixelData;
import org.eclipse.jface.viewers.TableViewer;
import org.eclipse.jface.viewers.TableViewerColumn;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Font;

import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.ui.Messages;
import name.abuchen.portfolio.ui.views.payments.PaymentsViewModel.Line;
import name.abuchen.portfolio.util.TextUtil;

public class PaymentsPerMonthMatrixTab extends PaymentsMatrixTab
{
    private DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MMM yy"); //$NON-NLS-1$

    @Override
    public String getLabel()
    {
        return Messages.LabelPaymentsByMonthAndVehicle;
    }

    @Override
    public void addConfigActions(IMenuManager manager)
    {
        addShowOnlyFirstYearAction(manager);

        addReverseColumnAction(manager);
        addAverageColumnAction(manager);
        addSumColumnAction(manager);
    }

    @Override
    protected void updateColumnOrder()
    {
        // Keep first and last column in same position
        setColumnOrder(1, 1);
    }

    @Override
    protected void createColumns(TableViewer records, TableColumnLayout layout)
    {
        createVehicleColumn(records, layout, true);

        // create monthly columns
        var date = LocalDate.of(model.getStartYear(), Month.JANUARY, 1);

        var noOfMonths = showOnlyFirstYear ? Math.min(12, model.getNoOfMonths()) : model.getNoOfMonths();

        for (var index = 0; index < noOfMonths; index++)
        {
            createMonthColumn(records, layout, date, index);
            date = date.plusMonths(1);
        }

        createExpectedMonthColumns(records, layout);

        if (showAverageColumn)
        {
            createAveragePerMonthColumn(records, layout, showOnlyFirstYear);
        }

        createSumColumn(records, layout, showOnlyFirstYear);

        // add security name at the end of the matrix table again because the
        // first column is most likely not visible anymore
        createVehicleColumn(records, layout, false);
    }

    /**
     * Creates the columns of the months after the current month with expected
     * payments.
     */
    private void createExpectedMonthColumns(TableViewer records, TableColumnLayout layout)
    {
        if (!model.showsExpectedDividends())
            return;

        var expected = model.getExpectedSum();
        var end = showOnlyFirstYear ? Math.min(12, expected.getNoOfMonths()) : expected.getNoOfMonths();
        var date = LocalDate.of(model.getStartYear(), Month.JANUARY, 1).plusMonths(model.getNoOfMonths());

        for (var index = model.getNoOfMonths(); index < end; index++)
        {
            if (expected.getValueOrZero(index) != 0)
                createMonthColumn(records, layout, date, index);
            date = date.plusMonths(1);
        }
    }

    private void createMonthColumn(TableViewer records, TableColumnLayout layout, LocalDate start, int index)
    {
        ToLongFunction<PaymentsViewModel.Line> expectedFunction = line -> model.getExpectedValue(line, index,
                        index + 1);

        var column = new TableViewerColumn(records, SWT.RIGHT);
        // register layout data first: on GTK, configuring the column can trigger a layout
        layout.setColumnData(column.getColumn(), new ColumnPixelData(50));

        var label = formatter.format(start);
        column.getColumn().setText(index < model.getNoOfMonths() ? label : PaymentsViewModel.getExpectedLabel(label));
        column.setLabelProvider(new ColumnLabelProvider()
        {
            @Override
            public String getText(Object element)
            {
                var line = (PaymentsViewModel.Line) element;
                return PaymentsMatrixCell.format(line, line.getValueOrZero(index), expectedFunction.applyAsLong(line));
            }

            @Override
            public String getToolTipText(Object element)
            {
                var vehicle = ((PaymentsViewModel.Line) element).getVehicle();
                return TextUtil.tooltip(vehicle != null ? vehicle.getName() : null);
            }

            @Override
            public Font getFont(Object element)
            {
                var vehicle = ((PaymentsViewModel.Line) element).getVehicle();
                return vehicle != null || ((PaymentsViewModel.Line) element).getConsolidatedRetired() ? null : boldFont;
            }
        });

        createSorter((l1, l2) -> Long.compare(l1.getValueOrZero(index) + expectedFunction.applyAsLong(l1),
                        l2.getValueOrZero(index) + expectedFunction.applyAsLong(l2))).attachTo(records, column);
    }

    protected void createAveragePerMonthColumn(TableViewer records, TableColumnLayout layout, boolean showOnlyFirstYear)
    {
        var column = new TableViewerColumn(records, SWT.RIGHT);
        // register layout data first: on GTK, configuring the column can trigger a layout
        layout.setColumnData(column.getColumn(), new ColumnPixelData(200));

        column.getColumn().setText(Messages.ColumnAverage);
        column.setLabelProvider(new ColumnLabelProvider()
        {
            @Override
            public String getText(Object element)
            {
                var line = (Line) element;

                if (showOnlyFirstYear)
                {
                    var noOfMonths = Math.min(12, line.getNoOfMonths());
                    var average = PaymentsAverageCalculator.calculateAveragePerMonth(sumFirstYear(line), noOfMonths);
                    return Values.Amount.formatNonZero(average);
                }
                else
                {
                    var average = PaymentsAverageCalculator.calculateAveragePerMonth(line.getSum(),
                                    line.getNoOfMonths());
                    return Values.Amount.formatNonZero(average);
                }
            }

            @Override
            public Font getFont(Object element)
            {
                var line = (Line) element;
                return line.getConsolidatedRetired() ? null : boldFont;
            }
        });

        createSorter((l1, l2) -> {
            long avg1, avg2;

            if (showOnlyFirstYear)
            {
                var m1 = Math.min(12, l1.getNoOfMonths());
                var m2 = Math.min(12, l2.getNoOfMonths());

                avg1 = PaymentsAverageCalculator.calculateAveragePerMonth(sumFirstYear(l1), m1);
                avg2 = PaymentsAverageCalculator.calculateAveragePerMonth(sumFirstYear(l2), m2);
            }
            else
            {
                avg1 = PaymentsAverageCalculator.calculateAveragePerMonth(l1.getSum(), l1.getNoOfMonths());
                avg2 = PaymentsAverageCalculator.calculateAveragePerMonth(l2.getSum(), l2.getNoOfMonths());
            }

            return Long.compare(avg1, avg2);
        }).attachTo(records, column);
    }

}
