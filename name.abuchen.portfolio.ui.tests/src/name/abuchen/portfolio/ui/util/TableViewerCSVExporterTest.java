package name.abuchen.portfolio.ui.util;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import org.eclipse.jface.viewers.TableViewer;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;
import org.junit.Test;

import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.ui.util.viewers.DateTimeLabelProvider;

@SuppressWarnings("nls")
public class TableViewerCSVExporterTest
{
    @Test
    public void dateTimeColumnExportsDateAndTime() throws Exception
    {
        var dateTime = LocalDateTime.parse("2025-07-15T00:00");
        Path file = Files.createTempFile("table-viewer-export-", ".csv");

        try
        {
            var viewer = mock(TableViewer.class);
            var table = mock(Table.class);
            var column = mock(TableColumn.class);
            var item = mock(TableItem.class);
            var labelProvider = new DateTimeLabelProvider(e -> (LocalDateTime) e)
            {
                @Override
                public String getText(Object element)
                {
                    return Values.Date.format(getValue(element).toLocalDate());
                }
            };

            when(viewer.getTable()).thenReturn(table);
            when(table.getColumnCount()).thenReturn(1);
            when(table.getColumns()).thenReturn(new TableColumn[] { column });
            when(table.getColumn(0)).thenReturn(column);
            when(column.getText()).thenReturn("Ex-Date");
            when(viewer.getLabelProvider(0)).thenReturn(labelProvider);
            when(table.getItems()).thenReturn(new TableItem[] { item });
            when(item.getData()).thenReturn(dateTime);

            new TableViewerCSVExporter(viewer).writeToFile(file.toFile());

            var lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            assertThat(labelProvider.getText(dateTime), is(Values.Date.format(dateTime.toLocalDate())));
            assertThat(lines.get(0), is("Ex-Date"));
            assertThat(lines.get(1), is("2025-07-15 00:00:00"));
        }
        finally
        {
            Files.deleteIfExists(file);
        }
    }
}
