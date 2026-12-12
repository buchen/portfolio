package name.abuchen.portfolio.ui.util.chart;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.TreeSet;

import org.apache.commons.csv.CSVPrinter;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swtchart.ISeries;

import name.abuchen.portfolio.ui.Messages;
import name.abuchen.portfolio.ui.util.AbstractCSVExporter;

public class TimelineChartCSVExporter extends AbstractCSVExporter
{
    private final TimelineChart chart;

    private NumberFormat valueFormat = new DecimalFormat("#,##0.00"); //$NON-NLS-1$

    public TimelineChartCSVExporter(TimelineChart viewer)
    {
        this.chart = viewer;
    }

    public void setValueFormat(NumberFormat valueFormat)
    {
        this.valueFormat = valueFormat;
    }

    @Override
    protected Shell getShell()
    {
        return chart.getShell();
    }

    @Override
    protected void writeToFile(File file) throws IOException
    {
        try (CSVPrinter printer = new CSVPrinter(
                        new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8), STRATEGY))
        {
            // Virtual fill series belong to the chart only.
            var columns = Arrays.stream(chart.getSeriesSet().getSeries()).filter(ISeries::isVisibleInLegend)
                            .map(Column::new).toList();
            printer.print(Messages.ColumnDate);
            for (var column : columns)
                printer.print(column.label());
            printer.println();

            var dates = new TreeSet<LocalDate>();
            for (var column : columns)
                Collections.addAll(dates, column.dates());

            for (var date : dates)
            {
                printer.print(date.toString());
                for (var column : columns)
                {
                    double value = column.valueAt(date);
                    printer.print(Double.isFinite(value) ? valueFormat.format(value) : ""); //$NON-NLS-1$
                }
                printer.println();
            }
        }
    }

    private record Column(String label, LocalDate[] dates, double[] values)
    {
        Column(ISeries<?> series)
        {
            this(series.getDescription() != null ? series.getDescription() : series.getId(),
                            ((TimelineSeriesModel) series.getDataModel()).getXDateSeries(), series.getYSeries());
        }

        double valueAt(LocalDate date)
        {
            int position = Arrays.binarySearch(dates, date);
            return position >= 0 && position < values.length ? values[position] : Double.NaN;
        }
    }
}
