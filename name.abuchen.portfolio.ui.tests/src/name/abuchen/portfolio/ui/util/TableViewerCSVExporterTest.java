package name.abuchen.portfolio.ui.util;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.jface.viewers.TableViewer;
import org.eclipse.jface.viewers.TableViewerColumn;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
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
        var displayText = new AtomicReference<String>();
        var error = new AtomicReference<Exception>();

        try
        {
            Display.getDefault().syncExec(() -> {
                var shell = new Shell(Display.getDefault());
                try
                {
                    var viewer = new TableViewer(shell, SWT.NONE);
                    viewer.setContentProvider(ArrayContentProvider.getInstance());
                    var column = new TableViewerColumn(viewer, SWT.NONE);
                    column.getColumn().setText("Ex-Date");
                    column.setLabelProvider(new DateTimeLabelProvider(e -> (LocalDateTime) e)
                    {
                        @Override
                        public String getText(Object element)
                        {
                            return Values.Date.format(getValue(element).toLocalDate());
                        }
                    });
                    viewer.setInput(List.of(dateTime));
                    viewer.refresh();

                    displayText.set(viewer.getTable().getItem(0).getText(0));
                    new TableViewerCSVExporter(viewer).writeToFile(file.toFile());
                }
                catch (Exception e)
                {
                    error.set(e);
                }
                finally
                {
                    shell.dispose();
                }
            });

            if (error.get() != null)
                throw error.get();

            var lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            assertThat(displayText.get(), is(Values.Date.format(dateTime.toLocalDate())));
            assertThat(lines.get(0), is("Ex-Date"));
            assertThat(lines.get(1), is("2025-07-15 00:00:00"));
        }
        finally
        {
            Files.deleteIfExists(file);
        }
    }
}
