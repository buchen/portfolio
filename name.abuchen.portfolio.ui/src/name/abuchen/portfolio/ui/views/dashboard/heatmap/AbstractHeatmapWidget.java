package name.abuchen.portfolio.ui.views.dashboard.heatmap;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleFunction;
import java.util.function.Supplier;

import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.layout.GridLayoutFactory;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;

import name.abuchen.portfolio.model.Dashboard.Widget;
import name.abuchen.portfolio.ui.util.SWTHelper;
import name.abuchen.portfolio.ui.views.dashboard.DashboardData;
import name.abuchen.portfolio.ui.views.dashboard.DashboardResources;
import name.abuchen.portfolio.ui.views.dashboard.ReportingPeriodConfig;
import name.abuchen.portfolio.ui.views.dashboard.WidgetDelegate;
import name.abuchen.portfolio.util.TextUtil;

public abstract class AbstractHeatmapWidget<N extends Number> extends WidgetDelegate<HeatmapModel<N>>
{
    protected Composite table;
    protected Label title;
    private HeatmapCanvas<N> canvas;
    private DashboardResources resources;

    public AbstractHeatmapWidget(Widget widget, DashboardData data)
    {
        super(widget, data);

        addConfig(new ReportingPeriodConfig(this));
    }

    @Override
    public Composite createControl(Composite parent, DashboardResources resources)
    {
        this.resources = resources;

        Composite container = new Composite(parent, SWT.NONE);
        GridLayoutFactory.fillDefaults().numColumns(1).margins(5, 5).applyTo(container);
        container.setBackground(parent.getBackground());

        title = new Label(container, SWT.NONE);
        title.setBackground(container.getBackground());
        title.setText(getWidget().getLabel() != null ? TextUtil.tooltip(getWidget().getLabel()) : ""); //$NON-NLS-1$
        GridDataFactory.fillDefaults().grab(true, false).applyTo(title);

        canvas = new HeatmapCanvas<>(container);
        table = canvas;
        GridDataFactory.fillDefaults().grab(true, false).applyTo(table);
        table.setBackground(container.getBackground());

        return container;
    }

    protected abstract HeatmapModel<N> build();

    @Override
    public Supplier<HeatmapModel<N>> getUpdateTask()
    {
        return this::build;
    }

    @Override
    public void update(HeatmapModel<N> model)
    {
        title.setText(getWidget().getLabel() != null ? TextUtil.tooltip(getWidget().getLabel()) : ""); //$NON-NLS-1$

        DoubleFunction<Color> coloring = optionallyGet(ColorSchemaConfig.class)
                        .map(s -> s.getValue().buildColorFunction(resources.getResourceManager())).orElse(null);

        // the canvas paints the values with the (smaller) data point font,
        // hence the row height is computed with the font of the parent
        canvas.setModel(model, coloring, SWTHelper.lineHeight(table.getParent()) + 6);

        table.getParent().getParent().layout(true);
    }

    @Override
    public Control getTitleControl()
    {
        return title;
    }

    protected void addMonthlyHeader(HeatmapModel<?> model, int numDashboardColumns, boolean showSum,
                    boolean showStandardDeviation, boolean showAverage)
    {
        TextStyle textStyle;
        if (numDashboardColumns == 1)
            textStyle = TextStyle.FULL_STANDALONE;
        else if (numDashboardColumns == 2)
            textStyle = TextStyle.SHORT_STANDALONE;
        else
            textStyle = TextStyle.NARROW_STANDALONE;

        // no harm in hardcoding the year as each year has the same months
        for (LocalDate m = LocalDate.of(2016, 1, 1); m.getYear() == 2016; m = m.plusMonths(1))
            model.addHeader(m.getMonth().getDisplayName(textStyle, Locale.getDefault()));
        if (showSum)
            model.addHeader("\u03A3", HeatmapOrnament.SUM.toString()); //$NON-NLS-1$
        if (showStandardDeviation)
            model.addHeader("s", HeatmapOrnament.STANDARD_DEVIATION.toString()); //$NON-NLS-1$
        if (showAverage)
            model.addHeader("\u2300", Average.AVERAGE.toString()); //$NON-NLS-1$
    }

    protected Double geometricMean(List<Double> values)
    {
        if (values.isEmpty())
            return null;

        if (values.size() == 1)
            return values.get(0);

        double sum = 1;
        for (Double v : values)
            sum *= (1 + v);

        return Math.pow(sum, 1 / (double) values.size()) - 1;
    }

    protected Double standardDeviation(List<Double> values)
    {
        int count = 0;
        double sum = 0d;

        for (Double data : values)
        {
            if (data != null)
            {
                count++;
                sum += data;
            }
        }

        if (count == 0)
            return null;

        double mean = sum / count;

        double deviationSquares = 0d;
        for (Double data : values)
        {
            if (data != null)
                deviationSquares += Math.pow(data - mean, 2);
        }

        return Math.sqrt(deviationSquares / count);
    }

}
