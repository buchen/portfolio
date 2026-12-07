package name.abuchen.portfolio.ui.dialogs.transactions;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

import java.time.LocalDateTime;
import java.util.List;

import org.eclipse.core.runtime.Status;
import org.junit.Test;

import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.InvestmentPlan;
import name.abuchen.portfolio.money.CurrencyUnit;
import name.abuchen.portfolio.ui.Messages;

@SuppressWarnings("nls")
public class InvestmentPlanModelTest
{

    @Test
    public void testNewRemovalPlan()
    {
        Client client = new Client();
        InvestmentPlanModel model = new InvestmentPlanModel(client, InvestmentPlan.Type.REMOVAL);
        model.setAccount(new Account());
        model.setAmount(100L);
        model.setInterval(1);

        model.applyChanges();

        List<InvestmentPlan> plans = client.getPlans();
        assertThat(plans.size(), is(1));

        InvestmentPlan investmentPlan = plans.get(0);
        assertThat(investmentPlan.getAmount(), is(100L));
        assertThat(investmentPlan.getPlanType(), is(InvestmentPlan.Type.REMOVAL));
    }

    @Test
    public void testEditRemovalPlan()
    {
        InvestmentPlan investmentPlan = new InvestmentPlan("Test Plan");
        investmentPlan.setStart(LocalDateTime.parse("2022-03-29T00:00:00"));
        investmentPlan.setAccount(new Account("Test Account"));
        investmentPlan.setAmount(100L);
        investmentPlan.setType(InvestmentPlan.Type.REMOVAL);

        InvestmentPlanModel model = new InvestmentPlanModel(new Client(), InvestmentPlan.Type.REMOVAL);
        model.setSource(investmentPlan);

        assertThat(model.getAmount(), is(100L));
        assertThat(model.getCalculationStatus(), is(Status.OK_STATUS));
    }

    private static Account account(String name, String currencyCode)
    {
        var account = new Account(name);
        account.setCurrencyCode(currencyCode);
        return account;
    }

    @Test
    public void testNewTransferPlan()
    {
        var client = new Client();
        var source = account("Source", CurrencyUnit.EUR);
        var target = account("Target", CurrencyUnit.EUR);

        var model = new InvestmentPlanModel(client, InvestmentPlan.Type.TRANSFER);
        model.setName("Transfer");
        model.setAccount(source);
        model.setTargetAccount(target);
        model.setAmount(100L);
        model.setInterval(1);

        assertThat(model.getCalculationStatus().isOK(), is(true));
        assertThat(model.getGrossAmount(), is(100L));
        assertThat(model.getTransactionCurrencyCode(), is(CurrencyUnit.EUR));

        model.applyChanges();

        var plans = client.getPlans();
        assertThat(plans.size(), is(1));

        var investmentPlan = plans.get(0);
        assertThat(investmentPlan.getPlanType(), is(InvestmentPlan.Type.TRANSFER));
        assertThat(investmentPlan.getAccount(), is(source));
        assertThat(investmentPlan.getTargetAccount(), is(target));
        assertThat(investmentPlan.getAmount(), is(100L));
        assertThat(investmentPlan.getFees(), is(0L));
        assertThat(investmentPlan.getTaxes(), is(0L));
        assertThat(investmentPlan.getPortfolio(), is((Object) null));
        assertThat(investmentPlan.getSecurity(), is((Object) null));
    }

    @Test
    public void testTransferPlanValidation()
    {
        var source = account("Source", CurrencyUnit.EUR);

        var model = new InvestmentPlanModel(new Client(), InvestmentPlan.Type.TRANSFER);
        model.setName("Transfer");
        model.setAccount(source);
        model.setAmount(100L);

        assertThat(model.getCalculationStatus().getMessage(), is(Messages.MsgAccountToMissing));

        model.setTargetAccount(source);
        assertThat(model.getCalculationStatus().getMessage(), is(Messages.MsgAccountMustBeDifferent));

        model.setTargetAccount(account("Target", CurrencyUnit.USD));
        assertThat(model.getCalculationStatus().getMessage(), is(Messages.MsgAccountsMustHaveSameCurrency));

        model.setTargetAccount(account("Target", CurrencyUnit.EUR));
        assertThat(model.getCalculationStatus().isOK(), is(true));
    }

    @Test
    public void testEditTransferPlan()
    {
        var source = account("Source", CurrencyUnit.EUR);
        var target = account("Target", CurrencyUnit.EUR);

        var investmentPlan = new InvestmentPlan("Test Plan");
        investmentPlan.setStart(LocalDateTime.parse("2022-03-29T00:00:00"));
        investmentPlan.setAccount(source);
        investmentPlan.setTargetAccount(target);
        investmentPlan.setAmount(100L);
        investmentPlan.setType(InvestmentPlan.Type.TRANSFER);

        var model = new InvestmentPlanModel(new Client(), InvestmentPlan.Type.TRANSFER);
        model.setSource(investmentPlan);

        assertThat(model.getAccount(), is(source));
        assertThat(model.getTargetAccount(), is(target));
        assertThat(model.getAmount(), is(100L));
        assertThat(model.getGrossAmount(), is(100L));

        model.setAmount(200L);
        model.applyChanges();

        assertThat(investmentPlan.getTargetAccount(), is(target));
        assertThat(investmentPlan.getAmount(), is(200L));
    }
}
