package name.abuchen.portfolio.ui.dialogs.transactions;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.MatcherAssert.assertThat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Test;

import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.FundTransferEntry;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.ui.Messages;

@SuppressWarnings("nls")
public class FundTransferDialogTest
{
    @Test
    public void testDialogExposesFundTransferWorkflowHooks() throws NoSuchMethodException
    {
        assertThat(AbstractTransactionDialog.class.isAssignableFrom(FundTransferDialog.class), is(true));

        assertThat(FundTransferDialog.class.getMethod("setEntry", FundTransferEntry.class).getReturnType(),
                        is(Void.TYPE));
        assertThat(FundTransferDialog.class.getMethod("presetEntry", FundTransferEntry.class).getReturnType(),
                        is(Void.TYPE));
        assertThat(FundTransferDialog.class.getMethod("setSecurity", Security.class).getReturnType(), is(Void.TYPE));
        assertThat(FundTransferDialog.class.getMethod("setPortfolio", Portfolio.class).getReturnType(), is(Void.TYPE));

        assertLocalizedMessagePresent(Messages.TooltipFundTransferCarriedLots);
        assertLocalizedMessagePresent(Messages.TooltipFundTransferCarriedLotsEnterOnly);
        assertLocalizedMessagePresent(Messages.BtnLabelRecalculateCarriedLots);
        assertLocalizedMessagePresent(Messages.MsgFundTransferCarriedLotExceedsAvailableShares);
    }

    @Test
    public void testCarriedLotsTooltipFollowsDoubleClickPreference()
    {
        String withDoubleClick = FundTransferDialog.getCarriedLotsTooltip(true);
        String enterOnly = FundTransferDialog.getCarriedLotsTooltip(false);

        assertThat(withDoubleClick, is(Messages.TooltipFundTransferCarriedLots));
        assertThat(enterOnly, is(Messages.TooltipFundTransferCarriedLotsEnterOnly));
        assertThat(withDoubleClick, is(not(enterOnly)));
    }

    @Test
    public void testWarningListenersRefreshOnTimeChange()
    {
        FundTransferModel model = new FundTransferModel(new Client());
        AtomicInteger checks = new AtomicInteger();

        FundTransferDialog.registerWarningListeners(model, checks::incrementAndGet);

        model.setDate(LocalDate.now());
        int afterDate = checks.get();

        model.setTime(LocalTime.of(12, 0));
        assertThat(checks.get(), is(afterDate + 1));

        model.setTime(LocalTime.of(23, 59));
        assertThat(checks.get(), is(afterDate + 2));
    }

    private static void assertLocalizedMessagePresent(String message)
    {
        assertThat(message, is(notNullValue()));
        assertThat(message.isBlank(), is(false));
        assertThat(message.startsWith("NLS missing message:"), is(false));
    }
}
