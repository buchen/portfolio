package name.abuchen.portfolio.ui.util.chart;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.eclipse.swtchart.ISeries;
import org.eclipse.swtchart.ISeriesSet;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import name.abuchen.portfolio.junit.AccountBuilder;
import name.abuchen.portfolio.junit.SecurityBuilder;
import name.abuchen.portfolio.junit.TestCurrencyConverter;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.snapshot.PerformanceIndex;
import name.abuchen.portfolio.ui.Messages;
import name.abuchen.portfolio.util.Interval;
import name.abuchen.portfolio.util.TextUtil;

@SuppressWarnings("nls")
public class TimelineChartCSVExporterTest
{
    @Rule
    public final TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void testBenchmarkReturnsKeepTheirChartDates() throws IOException
    {
        var client = new Client();
        new AccountBuilder().deposit_("2020-04-01", 10000).addTo(client);
        var security = new SecurityBuilder().addPrice("2020-04-02", Values.Quote.factorize(100))
                        .addPrice("2020-04-03", Values.Quote.factorize(110))
                        .addPrice("2020-04-04", Values.Quote.factorize(120)).addTo(client);
        var interval = Interval.of(LocalDate.of(2020, 4, 1), LocalDate.of(2020, 4, 5));
        var portfolio = PerformanceIndex.forClient(client, new TestCurrencyConverter(), interval, List.of());
        var benchmark = PerformanceIndex.forSecurity(portfolio, security);
        var portfolioSeries = series("Portfolio", portfolio.getDates(), portfolio.getAccumulatedPercentage());
        var benchmarkSeries = series("Benchmark", benchmark.getDates(), benchmark.getAccumulatedPercentage());

        assertThat("The April 3 benchmark return belongs to April 3", export(portfolioSeries, benchmarkSeries),
                        is(List.of(List.of(Messages.ColumnDate, "Portfolio", "Benchmark"),
                                        List.of("2020-04-01", "0", ""), List.of("2020-04-02", "0", "0"),
                                        List.of("2020-04-03", "0", "0.1"), List.of("2020-04-04", "0", "0.2"),
                                        List.of("2020-04-05", "0", ""))));
        assertThat("The export keeps all portfolio dates when the benchmark is first",
                        export(benchmarkSeries, portfolioSeries),
                        is(List.of(List.of(Messages.ColumnDate, "Benchmark", "Portfolio"),
                                        List.of("2020-04-01", "", "0"), List.of("2020-04-02", "0", "0"),
                                        List.of("2020-04-03", "0.1", "0"), List.of("2020-04-04", "0.2", "0"),
                                        List.of("2020-04-05", "", "0"))));
    }

    @Test
    public void testExportKeepsDatesFromBothEquallyLongSeriesInEitherOrder() throws IOException
    {
        var early = series("Early", dates("2020-04-01", "2020-04-02", "2020-04-03"), 1, 2, 3);
        var late = series("Late", dates("2020-04-02", "2020-04-03", "2020-04-04"), 20, 30, 40);

        assertThat(export(early, late),
                        is(List.of(List.of(Messages.ColumnDate, "Early", "Late"), List.of("2020-04-01", "1", ""),
                                        List.of("2020-04-02", "2", "20"), List.of("2020-04-03", "3", "30"),
                                        List.of("2020-04-04", "", "40"))));
        assertThat(export(late, early),
                        is(List.of(List.of(Messages.ColumnDate, "Late", "Early"), List.of("2020-04-01", "", "1"),
                                        List.of("2020-04-02", "20", "2"), List.of("2020-04-03", "30", "3"),
                                        List.of("2020-04-04", "40", ""))));
    }

    @Test
    public void testSparseSeriesKeepsItsOwnDatesAndLeavesGapsBlank() throws IOException
    {
        var longer = series("Longer", dates("2020-04-01", "2020-04-03", "2020-04-04"), 1, 3, 4);
        var sparse = series("Sparse", dates("2020-04-02", "2020-04-04"), 20, 40);

        assertThat(export(longer, sparse),
                        is(List.of(List.of(Messages.ColumnDate, "Longer", "Sparse"), List.of("2020-04-01", "1", ""),
                                        List.of("2020-04-02", "", "20"), List.of("2020-04-03", "3", ""),
                                        List.of("2020-04-04", "4", "40"))));
    }

    @Test
    public void testNonFiniteValuesLeaveCellsBlank() throws IOException
    {
        var series = series("Values", dates("2020-04-01", "2020-04-02", "2020-04-03", "2020-04-04"), Double.NaN,
                        Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 0);

        assertThat(export(series), is(List.of(List.of(Messages.ColumnDate, "Values"), List.of("2020-04-01", ""),
                        List.of("2020-04-02", ""), List.of("2020-04-03", ""), List.of("2020-04-04", "0"))));
    }

    @Test
    public void testNoLegendSeriesExportsDateHeaderOnly() throws IOException
    {
        var chartOnly = mock(ISeries.class);
        when(chartOnly.isVisibleInLegend()).thenReturn(false);

        assertThat(export(chartOnly), is(List.of(List.of(Messages.ColumnDate))));
    }

    private List<List<String>> export(ISeries<?>... series) throws IOException
    {
        var chart = mock(TimelineChart.class);
        var seriesSet = mock(ISeriesSet.class);
        when(chart.getSeriesSet()).thenReturn(seriesSet);
        when(seriesSet.getSeries()).thenReturn(series);

        var exporter = new TimelineChartCSVExporter(chart);
        exporter.setValueFormat(new DecimalFormat("0.##########", DecimalFormatSymbols.getInstance(Locale.US)));
        var file = temporaryFolder.newFile();
        exporter.writeToFile(file);

        var csv = CSVFormat.DEFAULT.builder().setDelimiter(TextUtil.getListSeparatorChar()).get();
        try (var parser = CSVParser.parse(file, StandardCharsets.UTF_8, csv))
        {
            return parser.getRecords().stream().map(CSVRecord::toList).toList();
        }
    }

    @SuppressWarnings("unchecked")
    private ISeries<Integer> series(String name, LocalDate[] dates, double... values)
    {
        var series = (ISeries<Integer>) mock(ISeries.class);
        when(series.getId()).thenReturn(name);
        when(series.getDescription()).thenReturn(name);
        when(series.isVisibleInLegend()).thenReturn(true);
        when(series.getDataModel()).thenReturn(new TimelineSeriesModel(dates, values));
        when(series.getYSeries()).thenReturn(values);
        return series;
    }

    private LocalDate[] dates(String... dates)
    {
        return Arrays.stream(dates).map(LocalDate::parse).toArray(LocalDate[]::new);
    }
}
