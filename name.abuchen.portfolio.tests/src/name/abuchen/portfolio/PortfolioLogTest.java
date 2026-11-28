package name.abuchen.portfolio;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.List;

import org.eclipse.core.runtime.IStatus;
import org.junit.Test;

import name.abuchen.portfolio.util.WebAccess.WebAccessException;

@SuppressWarnings("nls")
public class PortfolioLogTest
{
    @Test
    public void testMultipleDetailsProduceMultiStatusChildren()
    {
        var status = PortfolioLog.buildInfoStatus("pid", "summary", List.of("a", "b"));

        assertThat(status.isMultiStatus(), is(true));
        assertThat(status.getSeverity(), is(IStatus.INFO));
        assertThat(status.getMessage(), is("summary"));
        assertThat(status.getChildren().length, is(2));
        assertThat(status.getChildren()[0].getMessage(), is("a"));
        assertThat(status.getChildren()[1].getMessage(), is("b"));
        assertThat(status.getChildren()[0].getSeverity(), is(IStatus.INFO));
    }

    @Test
    public void testNoDetailsProduceSingleInfoStatus()
    {
        var status = PortfolioLog.buildInfoStatus("pid", "summary", List.of());

        assertThat(status.isMultiStatus(), is(false));
        assertThat(status.getSeverity(), is(IStatus.INFO));
        assertThat(status.getMessage(), is("summary"));
    }

    @Test
    public void testAbbreviatedStatusNamesTheCallerAndTheErrorType()
    {
        var status = PortfolioLog.buildAbbreviatedStatus(PortfolioLogTest.class,
                        new UnknownHostException("query1.finance.yahoo.com"));

        assertThat(status.getSeverity(), is(IStatus.ERROR));
        assertThat(status.getMessage(), is("[PortfolioLogTest] UnknownHostException: query1.finance.yahoo.com"));
    }

    /** the quote feeds create these with a complete message */
    @Test
    public void testDescribeKeepsCompleteMessages()
    {
        assertThat(PortfolioLog.describe(new IOException("Missing ticker symbol")), is("Missing ticker symbol"));
        assertThat(PortfolioLog.describe(new IllegalArgumentException("Invalid date")), is("Invalid date"));
        assertThat(PortfolioLog.describe(new WebAccessException("Not Found", 404, List.of(), "")), is("Not Found"));
    }

    @Test
    public void testDescribeNamesTheTypeOfOtherErrors()
    {
        assertThat(PortfolioLog.describe(new SocketTimeoutException("Read timed out")),
                        is("SocketTimeoutException: Read timed out"));
        assertThat(PortfolioLog.describe(new NullPointerException()), is("NullPointerException"));
        assertThat(PortfolioLog.describe(new IOException((String) null)), is("IOException"));
    }
}
