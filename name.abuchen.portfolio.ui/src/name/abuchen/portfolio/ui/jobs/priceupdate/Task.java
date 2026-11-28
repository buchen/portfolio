package name.abuchen.portfolio.ui.jobs.priceupdate;

import java.util.List;

import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.MultiStatus;
import org.eclipse.core.runtime.Status;

import name.abuchen.portfolio.PortfolioLog;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.SecurityProperty;
import name.abuchen.portfolio.online.QuoteFeed.HistoricalUpdatePolicy;
import name.abuchen.portfolio.online.QuoteFeed;
import name.abuchen.portfolio.online.QuoteFeedData;
import name.abuchen.portfolio.online.QuoteFeedException;
import name.abuchen.portfolio.ui.PortfolioPlugin;
import name.abuchen.portfolio.util.WebAccess.WebAccessException;

abstract class Task
{
    static class HistoricalTask extends Task
    {
        public HistoricalTask(String groupingCriterion, QuoteFeed feed, FeedUpdateStatus status, Security security)
        {
            super(groupingCriterion, feed, status, security);
        }

        @Override
        public UpdateStatus update() throws QuoteFeedException
        {
            var data = feed.getHistoricalQuotes(security, false);
            boolean isDirty = applyHistoricalQuotes(data);

            if (!data.getErrors().isEmpty())
                PortfolioPlugin.log(createErrorStatus(security.getName(), data.getErrors()));

            return isDirty ? UpdateStatus.MODIFIED : UpdateStatus.UNMODIFIED;
        }

        private IStatus createErrorStatus(String label, List<Exception> exceptions)
        {
            // the error log shows only the top-level message: add the first
            // reason so that a failed download can be told without expanding
            var message = label + ": " + PortfolioLog.describe(exceptions.getFirst()); //$NON-NLS-1$

            MultiStatus status = new MultiStatus(PortfolioPlugin.PLUGIN_ID, IStatus.ERROR, message, null);
            for (Exception exception : exceptions)
                status.add(new Status(IStatus.ERROR, PortfolioPlugin.PLUGIN_ID, PortfolioLog.describe(exception),
                                exception instanceof WebAccessException ? null : exception));

            return status;
        }

        private boolean applyHistoricalQuotes(QuoteFeedData data)
        {
            HistoricalUpdatePolicy updatePolicy = feed.getHistoricalUpdatePolicy(security);

            if (updatePolicy == HistoricalUpdatePolicy.REPLACE)
                return replaceHistoricalQuotes(data, null);

            if (updatePolicy == HistoricalUpdatePolicy.REPLACE_IF_SOURCE_CHANGED)
                return applyReplaceIfSourceChanged(data);

            return security.addAllPrices(data.getPrices());
        }

        private boolean applyReplaceIfSourceChanged(QuoteFeedData data)
        {
            var currentIdentity = feed.getHistoricalDataIdentity(security);
            if (currentIdentity.isEmpty())
                return security.addAllPrices(data.getPrices());

            String storedIdentity = security
                            .getPropertyValue(SecurityProperty.Type.FEED, QuoteFeed.HISTORICAL_DATA_IDENTITY)
                            .orElse(null);

            if (currentIdentity.get().equals(storedIdentity))
                return security.addAllPrices(data.getPrices());

            return replaceHistoricalQuotes(data, currentIdentity.get());
        }

        private boolean replaceHistoricalQuotes(QuoteFeedData data, String identity)
        {
            if (!data.getErrors().isEmpty() || data.getPrices().isEmpty())
                return false;

            boolean hadExistingPrices = !security.getPrices().isEmpty();
            security.removeAllPrices();

            boolean isDirty = security.addAllPrices(data.getPrices()) || hadExistingPrices;
            if (security.setPropertyValue(SecurityProperty.Type.FEED, QuoteFeed.HISTORICAL_DATA_IDENTITY, identity))
                isDirty = true;

            return isDirty;
        }
    }

    static class LatestTask extends Task
    {
        private final Security fetchSecurity;

        public LatestTask(String groupingCriterion, QuoteFeed feed, FeedUpdateStatus status, Security security)
        {
            super(groupingCriterion, feed, status, security);

            var latestTicker = security.getPropertyValue(SecurityProperty.Type.FEED, QuoteFeed.TICKER_SYMBOL_LATEST);
            if (latestTicker.isPresent())
            {
                this.fetchSecurity = security.deepCopy();
                this.fetchSecurity.setTickerSymbol(latestTicker.get());
            }
            else
            {
                this.fetchSecurity = security;
            }
        }

        @Override
        public UpdateStatus update() throws QuoteFeedException
        {
            var latest = feed.getLatestQuote(fetchSecurity);
            if (latest.isPresent())
            {
                return security.setLatest(latest.get()) ? UpdateStatus.MODIFIED : UpdateStatus.UNMODIFIED;
            }
            else
            {
                return UpdateStatus.UNMODIFIED;
            }
        }
    }

    protected final String groupingCriterion;
    protected final QuoteFeed feed;
    protected final FeedUpdateStatus status;
    protected final Security security;

    protected Task(String groupingCriterion, QuoteFeed feed, FeedUpdateStatus status, Security security)
    {
        this.groupingCriterion = groupingCriterion;
        this.feed = feed;
        this.status = status;
        this.security = security;
    }

    public abstract UpdateStatus update() throws QuoteFeedException;

    public QuoteFeed getFeed()
    {
        return feed;
    }
}
