package name.abuchen.portfolio.ui.views.payments;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;

import name.abuchen.portfolio.model.InvestmentVehicle;
import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.ui.Messages;
import name.abuchen.portfolio.ui.util.TabularDataSource.Builder;
import name.abuchen.portfolio.ui.util.TabularDataSource.Column;
import name.abuchen.portfolio.ui.views.payments.PaymentsViewModel.Line;
import name.abuchen.portfolio.util.TextUtil;

/**
 * Builds the table of the tooltips of the payment charts: one column per
 * period (for example the month of each year), plus one column per period with
 * expected dividend payments.
 */
/* package */ final class PaymentsTooltipTable
{
    /**
     * A period of months [from, to) of the model.
     */
    /* package */ record Period(String label, Color color, int from, int to)
    {
        long valueOf(Line line)
        {
            long value = 0;
            for (int index = from; index < to; index++)
                value += line.getValueOrZero(index);
            return value;
        }

        boolean hasValue(Line line)
        {
            for (int index = from; index < to; index++)
            {
                if (line.getValueOrZero(index) != 0L)
                    return true;
            }
            return false;
        }
    }

    private PaymentsTooltipTable()
    {
    }

    /**
     * Returns the periods with expected dividend payments.
     *
     * @param offset
     *            first month of the period within a year
     * @param length
     *            number of months of the period
     */
    /* package */ static List<Period> expectedPeriods(PaymentsViewModel model, int offset, int length)
    {
        List<Period> periods = new ArrayList<>();
        if (!model.showsExpectedDividends())
            return periods;

        Line expected = model.getExpectedSum();
        for (int index = 0; index < expected.getNoOfMonths(); index += 12)
        {
            int year = model.getStartYear() + (index / 12);
            var period = new Period(PaymentsViewModel.getExpectedLabel(year), PaymentsColors.getExpectedColor(year),
                            index + offset, index + offset + length);
            if (period.hasValue(expected))
                periods.add(period);
        }
        return periods;
    }

    /* package */ static void build(PaymentsViewModel model, Builder builder, List<Period> periods,
                    List<Period> expectedPeriods)
    {
        var firstColumnLabel = switch (model.getMode())
        {
            case INTEREST -> Messages.ColumnAccount;
            default -> Messages.ColumnSecurity;
        };
        builder.addColumns(new Column(firstColumnLabel, SWT.LEFT, 220).withLogo());

        List<Period> allPeriods = new ArrayList<>(periods);
        allPeriods.addAll(expectedPeriods);
        for (Period period : allPeriods)
        {
            builder.addColumns(new Column(period.label()) //
                            .withBackgroundColor(period.color())
                            .withFormatter(cell -> Values.Amount.format((long) cell)));
        }

        Map<InvestmentVehicle, Line> booked = new HashMap<>();
        Set<InvestmentVehicle> vehicles = new LinkedHashSet<>();
        for (Line line : model.getLines())
        {
            if (periods.stream().anyMatch(p -> p.hasValue(line)))
            {
                booked.put(line.getVehicle(), line);
                vehicles.add(line.getVehicle());
            }
        }

        Map<InvestmentVehicle, Line> expected = new HashMap<>();
        if (!expectedPeriods.isEmpty())
        {
            for (Line line : model.getExpectedLines())
            {
                if (expectedPeriods.stream().anyMatch(p -> p.hasValue(line)))
                {
                    expected.put(line.getVehicle(), line);
                    vehicles.add(line.getVehicle());
                }
            }
        }

        vehicles.stream() //
                        .sorted((v1, v2) -> TextUtil.compare(v1.getName(), v2.getName())) //
                        .forEach(vehicle -> builder.addRow(row(vehicle, booked.get(vehicle), periods,
                                        expected.get(vehicle), expectedPeriods)));

        if (model.usesConsolidateRetired())
            builder.addRow(row(Messages.LabelPaymentsConsolidateRetired, model.getSumRetired(), periods, null,
                            expectedPeriods));

        builder.setFooter(row(Messages.ColumnSum, model.getSum(), periods, model.getExpectedSum(), expectedPeriods));
    }

    private static Object[] row(Object label, Line line, List<Period> periods, Line expectedLine,
                    List<Period> expectedPeriods)
    {
        Object[] row = new Object[1 + periods.size() + expectedPeriods.size()];
        row[0] = label;

        int index = 1;
        for (Period period : periods)
            row[index++] = line != null ? period.valueOf(line) : 0L;
        for (Period period : expectedPeriods)
            row[index++] = expectedLine != null ? period.valueOf(expectedLine) : 0L;

        return row;
    }
}
