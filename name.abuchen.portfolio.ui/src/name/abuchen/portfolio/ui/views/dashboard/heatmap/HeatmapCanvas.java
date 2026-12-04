package name.abuchen.portfolio.ui.views.dashboard.heatmap;

import java.util.List;
import java.util.StringJoiner;
import java.util.function.DoubleFunction;

import org.eclipse.jface.window.ToolTip;
import org.eclipse.swt.SWT;
import org.eclipse.swt.accessibility.ACC;
import org.eclipse.swt.accessibility.AccessibleControlAdapter;
import org.eclipse.swt.accessibility.AccessibleControlEvent;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Canvas;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Event;

import name.abuchen.portfolio.ui.UIConstants;
import name.abuchen.portfolio.ui.util.Colors;
import name.abuchen.portfolio.ui.util.InfoToolTip;

/**
 * Paints the heatmap on a single canvas. Previously every cell was a control of
 * its own. Creating, styling and laying out these controls took several hundred
 * milliseconds for a monthly heatmap over ten years, and it happened on every
 * update of the widget.
 * <p>
 * The layout matches the former grid of labels: all cells have the same size,
 * the first row holds the column headers and the first column holds the row
 * labels. The canvas carries the CSS class of data points so that the values
 * are painted with the data point font. Headers and row labels are painted with
 * the font of the parent.
 */
class HeatmapCanvas<N extends Number> extends Canvas // NOSONAR
{
    private static final int HEADER_MARGIN = 3;
    private static final int TOOLTIP_OFFSET = 5;
    private static final String ELLIPSIS = "..."; //$NON-NLS-1$

    /**
     * Shows the tool tip of the cell under the mouse below that cell.
     */
    private static final class CellToolTip extends InfoToolTip
    {
        private final HeatmapCanvas<?> canvas;

        private CellToolTip(HeatmapCanvas<?> canvas)
        {
            super(canvas, ToolTip.RECREATE, () -> canvas.toolTipText);
            this.canvas = canvas;

            setPopupDelay(200);
            activate();
        }

        @Override
        protected boolean shouldCreateToolTip(Event event)
        {
            canvas.toolTipCell = canvas.getCellAt(event.x, event.y);
            canvas.toolTipText = canvas.getToolTipText(canvas.toolTipCell);

            return canvas.toolTipText != null && !canvas.toolTipText.isEmpty() && super.shouldCreateToolTip(event);
        }

        @Override
        public Point getLocation(Point tipSize, Event event)
        {
            if (canvas.toolTipCell == null)
                return super.getLocation(tipSize, event);

            Rectangle cell = canvas.getCellBounds(canvas.toolTipCell.x, canvas.toolTipCell.y);
            return canvas.toDisplay(cell.x, cell.y + cell.height + TOOLTIP_OFFSET);
        }
    }

    private HeatmapModel<N> model;
    private List<HeatmapModel.Header> headers = List.of();
    private List<HeatmapModel.Row<N>> rows = List.of();
    private List<List<N>> values = List.of();
    private DoubleFunction<Color> coloring;
    private int rowHeight = 20;

    private final CellToolTip toolTip;
    private Point toolTipCell;
    private String toolTipText;

    HeatmapCanvas(Composite parent)
    {
        super(parent, SWT.DOUBLE_BUFFERED);

        setData(UIConstants.CSS.CLASS_NAME, UIConstants.CSS.DATAPOINT);

        addListener(SWT.Paint, this::handlePaint);

        toolTip = new CellToolTip(this);
        initAccessibility();
    }

    /**
     * Sets the model to paint.
     *
     * @param coloring
     *            optional function to compute the background color of a value
     * @param rowHeight
     *            the preferred height (and minimum width) of a cell
     */
    void setModel(HeatmapModel<N> model, DoubleFunction<Color> coloring, int rowHeight)
    {
        checkWidget();

        // a tool tip that is still shown would display text of the old model
        toolTip.hide();
        toolTipCell = null;
        toolTipText = null;

        this.model = model;
        this.headers = model != null ? model.getHeader().toList() : List.of();
        this.rows = model != null ? model.getRows().toList() : List.of();
        this.values = rows.stream().map(row -> row.getData().toList()).toList();
        this.coloring = coloring;
        this.rowHeight = rowHeight;

        redraw();
    }

    private int getNumColumns()
    {
        return headers.size() + 1;
    }

    private int getNumRows()
    {
        return rows.size() + 1;
    }

    @Override
    public Point computeSize(int wHint, int hHint, boolean changed)
    {
        int width = wHint != SWT.DEFAULT ? wHint : getNumColumns() * rowHeight;
        int height = hHint != SWT.DEFAULT ? hHint : getNumRows() * rowHeight;
        return new Point(width, height);
    }

    private Rectangle getCellBounds(int column, int row)
    {
        Rectangle area = getClientArea();
        int width = area.width / getNumColumns();
        int height = area.height / getNumRows();

        // leave a gap of one pixel between the cells
        return new Rectangle(area.x + column * width, area.y + row * height, width - 1, height - 1);
    }

    /**
     * Returns the cell (x = column, y = row) at the given position or null if
     * there is no cell.
     */
    private Point getCellAt(int x, int y)
    {
        Rectangle area = getClientArea();
        int width = area.width / getNumColumns();
        int height = area.height / getNumRows();

        if (width <= 0 || height <= 0 || x < area.x || y < area.y)
            return null;

        int column = (x - area.x) / width;
        int row = (y - area.y) / height;

        if (column >= getNumColumns() || row >= getNumRows())
            return null;

        return new Point(column, row);
    }

    private void handlePaint(Event e)
    {
        GC gc = e.gc;

        gc.setBackground(getParent().getBackground());
        gc.fillRectangle(getClientArea());

        if (model == null)
            return;

        gc.setForeground(getForeground());
        gc.setFont(getParent().getFont());

        for (int column = 0; column < headers.size(); column++)
            paintHeader(gc, headers.get(column).getLabel(), getCellBounds(column + 1, 0));

        for (int row = 0; row < rows.size(); row++)
            paintRowLabel(gc, rows.get(row).getLabel(), getCellBounds(0, row + 1));

        gc.setFont(getFont());

        for (int row = 0; row < rows.size(); row++)
        {
            List<N> data = values.get(row);
            int numValues = Math.min(data.size(), headers.size());

            for (int column = 0; column < numValues; column++)
            {
                N value = data.get(column);
                if (value != null)
                    paintValue(gc, value, getCellBounds(column + 1, row + 1));
            }
        }
    }

    /**
     * Paints a column header centered in the cell and shortens it if it does
     * not fit (like a CLabel).
     */
    private void paintHeader(GC gc, String label, Rectangle cell)
    {
        if (label == null)
            return;

        String text = shorten(gc, label, cell.width - 2 * HEADER_MARGIN);
        Point extent = gc.textExtent(text);

        drawText(gc, text, cell.x + (cell.width - extent.x) / 2, cell.y + (cell.height - extent.y) / 2, cell);
    }

    /**
     * Paints a row label centered horizontally at the top of the cell (like a
     * Label with style SWT.CENTER).
     */
    private void paintRowLabel(GC gc, String label, Rectangle cell)
    {
        if (label == null)
            return;

        Point extent = gc.textExtent(label);
        drawText(gc, label, cell.x + (cell.width - extent.x) / 2, cell.y, cell);
    }

    /**
     * Paints a value centered in the cell on its background color (like a
     * ColoredLabel with style SWT.CENTER).
     */
    private void paintValue(GC gc, N value, Rectangle cell)
    {
        Color backdrop = coloring != null ? coloring.apply(value.doubleValue()) : null;

        if (backdrop != null)
        {
            gc.setBackground(backdrop);
            gc.fillRectangle(cell);
        }

        gc.setForeground(backdrop != null ? Colors.getTextColor(backdrop) : getForeground());

        String text = model.getFormatter().format(value);
        Point extent = gc.stringExtent(text);

        drawText(gc, text, cell.x + (cell.width - extent.x) / 2, cell.y + (cell.height - extent.y) / 2, cell);
    }

    private void drawText(GC gc, String text, int x, int y, Rectangle cell)
    {
        gc.setClipping(cell);
        gc.drawText(text, x, y, true);
        gc.setClipping((Rectangle) null);
    }

    private static String shorten(GC gc, String text, int width)
    {
        if (gc.textExtent(text).x <= width)
            return text;

        int ellipsisWidth = gc.textExtent(ELLIPSIS).x;

        // remove characters from the middle until the text fits
        int start = text.length() / 2;
        int end = start;
        while (start > 0 && end < text.length())
        {
            start--;
            end++;

            String head = text.substring(0, start);
            String tail = text.substring(end);
            if (gc.textExtent(head).x + ellipsisWidth + gc.textExtent(tail).x <= width)
                return head + ELLIPSIS + tail;
        }

        return text;
    }

    private String getToolTipText(Point cell)
    {
        if (cell == null || model == null)
            return null;

        if (cell.y == 0)
        {
            if (cell.x == 0)
                return null;

            HeatmapModel.Header header = headers.get(cell.x - 1);
            return header.getToolTip() != null ? header.getToolTip() : header.getLabel();
        }

        if (cell.x == 0)
            return rows.get(cell.y - 1).getToolTip();

        List<N> data = values.get(cell.y - 1);
        if (model.getCellToolTip() == null || cell.x - 1 >= data.size())
            return null;

        return model.getCellToolTip().apply(data.get(cell.x - 1));
    }

    private void initAccessibility()
    {
        getAccessible().addAccessibleControlListener(new AccessibleControlAdapter()
        {
            @Override
            public void getRole(AccessibleControlEvent e)
            {
                e.detail = ACC.ROLE_LABEL;
            }

            @Override
            public void getValue(AccessibleControlEvent e)
            {
                e.result = getAccessibleText();
            }
        });
    }

    private String getAccessibleText()
    {
        if (model == null)
            return null;

        StringJoiner text = new StringJoiner("\n"); //$NON-NLS-1$

        StringJoiner header = new StringJoiner(" "); //$NON-NLS-1$
        headers.forEach(h -> header.add(h.getLabel()));
        text.add(header.toString());

        for (int row = 0; row < rows.size(); row++)
        {
            StringJoiner line = new StringJoiner(" "); //$NON-NLS-1$
            line.add(rows.get(row).getLabel());
            for (N value : values.get(row))
                line.add(value != null ? model.getFormatter().format(value) : ""); //$NON-NLS-1$
            text.add(line.toString());
        }

        return text.toString();
    }
}
