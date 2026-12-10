package name.abuchen.portfolio.ui.views.payments;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.Before;
import org.junit.Test;

import name.abuchen.portfolio.junit.AccountBuilder;
import name.abuchen.portfolio.junit.PortfolioBuilder;
import name.abuchen.portfolio.junit.SecurityBuilder;
import name.abuchen.portfolio.junit.TestCurrencyConverter;
import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.CostMethod;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.SecurityEvent.DividendEvent;
import name.abuchen.portfolio.money.CurrencyUnit;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.ui.views.payments.PaymentsTooltipTable.Period;
import name.abuchen.portfolio.ui.views.payments.PaymentsViewModel.Mode;

@SuppressWarnings("nls")
public class PaymentsViewModelExpectedDividendsTest
{
    private static final LocalDate TODAY = LocalDate.now();

    private Client client;
    private Security security;
    private Account account;
    private PaymentsViewModel model;

    @Before
    public void setup()
    {
        client = new Client();
        security = new SecurityBuilder().addTo(client);
        security.setName("Security");
        account = new AccountBuilder().addTo(client);

        // 10 shares, bought two years ago
        new PortfolioBuilder(account).buy(security, TODAY.minusYears(2).toString(), Values.Share.factorize(10),
                        Values.Amount.factorize(100)).addTo(client);

        model = new PaymentsViewModel(new TestCurrencyConverter(), client);
    }

    private static Money eur(double amount)
    {
        return Money.of(CurrencyUnit.EUR, Values.Amount.factorize(amount));
    }

    private void addEvent(LocalDate exDate, LocalDate payDate, Money amountPerShare)
    {
        security.addEvent(new DividendEvent(exDate, payDate, amountPerShare, "test"));
    }

    private void bookDividend(LocalDate date, double amount)
    {
        var t = new AccountTransaction(date.atStartOfDay(), CurrencyUnit.EUR, Values.Amount.factorize(amount),
                        security, AccountTransaction.Type.DIVIDENDS);
        account.addTransaction(t);
    }

    private void configure(Mode mode, boolean includeExpectedDividends)
    {
        model.setIncludeExpectedDividends(includeExpectedDividends);
        model.configure(TODAY.getYear() - 1, mode, true, false, CostMethod.FIFO);
    }

    private int indexOf(LocalDate date)
    {
        return (date.getYear() - model.getStartYear()) * 12 + date.getMonthValue() - 1;
    }

    @Test
    public void testExpectedDividendsAreNotIncludedByDefault()
    {
        addEvent(TODAY.plusDays(5), TODAY.plusDays(20), eur(1));

        model.configure(TODAY.getYear() - 1, Mode.DIVIDENDS, true, false, CostMethod.FIFO);

        assertThat(model.includesExpectedDividends(), is(false));
        assertThat(model.showsExpectedDividends(), is(false));
        assertThat(model.getExpectedLines().isEmpty(), is(true));
        assertThat(model.getExpectedSum().getNoOfMonths(), is(0));
    }

    @Test
    public void testExpectedDividendIsAddedInTheMonthOfThePaymentDate()
    {
        var payDate = TODAY.plusDays(20);
        addEvent(TODAY.plusDays(5), payDate, eur(1));

        configure(Mode.DIVIDENDS, true);

        assertThat(model.showsExpectedDividends(), is(true));
        assertThat(model.getExpectedLines().size(), is(1));

        var line = model.getExpectedLines().get(0);
        assertThat(line.getVehicle(), is(security));
        assertThat(line.getValueOrZero(indexOf(payDate)), is(Values.Amount.factorize(10)));
        assertThat(line.getSum(), is(Values.Amount.factorize(10)));

        assertThat(model.getExpectedSum().getValueOrZero(indexOf(payDate)), is(Values.Amount.factorize(10)));
        assertThat(model.getExpectedSum().getNoOfMonths(), is(indexOf(payDate) + 1));
        assertThat(model.getLastExpectedYear(), is(payDate.getYear()));
    }

    @Test
    public void testExDateIsUsedWithoutPaymentDate()
    {
        var exDate = TODAY.plusDays(5);
        addEvent(exDate, null, eur(1));

        configure(Mode.DIVIDENDS, true);

        assertThat(model.getExpectedSum().getValueOrZero(indexOf(exDate)), is(Values.Amount.factorize(10)));
    }

    @Test
    public void testBookedPaymentsAreNotChanged()
    {
        var bookedDate = TODAY.minusYears(1).withDayOfMonth(15);
        bookDividend(bookedDate, 7);
        addEvent(TODAY.plusDays(5), TODAY.plusDays(20), eur(1));

        configure(Mode.DIVIDENDS, true);

        assertThat(model.getSum().getSum(), is(Values.Amount.factorize(7)));
        assertThat(model.getSum().getValue(indexOf(bookedDate)), is(Values.Amount.factorize(7)));
        assertThat(model.getExpectedSum().getSum(), is(Values.Amount.factorize(10)));
        assertThat(model.getNoOfMonths(), is(indexOf(TODAY) + 1));
    }

    @Test
    public void testBookedDividendIsNotExpected()
    {
        var exDate = TODAY.minusDays(3);
        addEvent(exDate, TODAY.minusDays(1), eur(1));

        var t = new AccountTransaction(LocalDateTime.of(TODAY.minusDays(1), java.time.LocalTime.MIDNIGHT),
                        CurrencyUnit.EUR, Values.Amount.factorize(10), security, AccountTransaction.Type.DIVIDENDS);
        t.setExDate(exDate.atStartOfDay());
        account.addTransaction(t);

        configure(Mode.DIVIDENDS, true);

        assertThat(model.getExpectedLines().isEmpty(), is(true));
        assertThat(model.getExpectedSum().getNoOfMonths(), is(0));
        assertThat(model.getLastExpectedYear(), is(model.getStartYear() - 1));
    }

    @Test
    public void testExpectedDividendsAreShownForEarnings()
    {
        addEvent(TODAY.plusDays(5), TODAY.plusDays(20), eur(1));

        configure(Mode.EARNINGS, true);

        assertThat(model.showsExpectedDividends(), is(true));
        assertThat(model.getExpectedSum().getSum(), is(Values.Amount.factorize(10)));
    }

    @Test
    public void testExpectedDividendsAreNotShownForOtherModes()
    {
        addEvent(TODAY.plusDays(5), TODAY.plusDays(20), eur(1));

        for (Mode mode : new Mode[] { Mode.INTEREST, Mode.TAXES, Mode.FEES, Mode.ALL, Mode.SAVING })
        {
            configure(mode, true);

            assertThat(mode.name(), model.showsExpectedDividends(), is(false));
            assertThat(mode.name(), model.getExpectedLines().isEmpty(), is(true));
        }
    }

    @Test
    public void testExpectedDividendIsConvertedIntoTheBaseCurrency()
    {
        addEvent(TODAY.plusDays(5), TODAY.plusDays(20), Money.of(CurrencyUnit.USD, Values.Amount.factorize(1)));

        configure(Mode.DIVIDENDS, true);

        var expected = Money.of(CurrencyUnit.USD, Values.Amount.factorize(10))
                        .with(new TestCurrencyConverter().at(TODAY.plusDays(20))).getAmount();
        assertThat(model.getExpectedSum().getSum(), is(expected));
        assertThat(expected == Values.Amount.factorize(10), is(false));
    }

    @Test
    public void testSwitchingOffRemovesExpectedDividends()
    {
        addEvent(TODAY.plusDays(5), TODAY.plusDays(20), eur(1));
        configure(Mode.DIVIDENDS, true);

        model.setIncludeExpectedDividends(false);
        model.recalculate();

        assertThat(model.getExpectedLines().isEmpty(), is(true));
        assertThat(model.getExpectedSum().getNoOfMonths(), is(0));
    }

    @Test
    public void testPeriodSumsAndChecksTheMonthsOfTheLine()
    {
        var line = new PaymentsViewModel.Line(security, false, 3);
        addEvent(TODAY.plusDays(5), TODAY.plusDays(20), eur(1));
        configure(Mode.DIVIDENDS, true);
        var expected = model.getExpectedSum();
        int index = indexOf(TODAY.plusDays(20));

        assertThat(new Period("x", null, index, index + 1).valueOf(expected), is(Values.Amount.factorize(10)));
        assertThat(new Period("x", null, index, index + 1).hasValue(expected), is(true));
        // months beyond the line count as zero
        assertThat(new Period("x", null, index + 1, index + 13).valueOf(expected), is(0L));
        assertThat(new Period("x", null, 0, 12).hasValue(line), is(false));
    }

    @Test
    public void testSecurityWithOnlyExpectedPaymentsGetsAnEmptyLine()
    {
        var other = new SecurityBuilder().addTo(client);
        other.setName("Other");
        new PortfolioBuilder(account).buy(other, TODAY.minusYears(2).toString(), Values.Share.factorize(5),
                        Values.Amount.factorize(100)).addTo(client);
        other.addEvent(new DividendEvent(TODAY.plusDays(5), TODAY.plusDays(20), eur(2), "test"));

        bookDividend(TODAY.minusYears(1).withDayOfMonth(15), 7);
        addEvent(TODAY.plusDays(5), TODAY.plusDays(20), eur(1));

        configure(Mode.DIVIDENDS, true);

        // booked lines are unchanged, the table lines contain the other
        // security with an empty line
        assertThat(model.getLines().size(), is(1));

        var line = model.getAllLines().stream().filter(l -> l.getVehicle() == other).findFirst().orElseThrow();
        assertThat(line.getSum(), is(0L));
        assertThat(line.getNoOfMonths(), is(model.getNoOfMonths()));

        int index = indexOf(TODAY.plusDays(20));
        assertThat(model.getExpectedValue(line, index, index + 1), is(Values.Amount.factorize(10)));

        var booked = model.getLines().get(0);
        assertThat(model.getExpectedValue(booked, index, index + 1), is(Values.Amount.factorize(10)));
        assertThat(model.getExpectedValue(booked, 0, index), is(0L));

        // sum line and header copy of the sum line
        assertThat(model.getExpectedValue(model.getSum(), 0, index + 1), is(Values.Amount.factorize(20)));
        assertThat(model.getExpectedValue(new PaymentsViewModel.Line(model.getSum(), true), index, index + 1),
                        is(Values.Amount.factorize(20)));
    }

    @Test
    public void testNoEmptyLinesAndValuesIfExpectedDividendsAreNotIncluded()
    {
        addEvent(TODAY.plusDays(5), TODAY.plusDays(20), eur(1));

        configure(Mode.DIVIDENDS, false);

        assertThat(model.getAllLines().stream().anyMatch(l -> l.getVehicle() == security), is(false));
        assertThat(model.getExpectedValue(model.getSum(), 0, 100), is(0L));
    }

    @Test
    public void testExpectedPaymentsOfRetiredSecuritiesAreConsolidated()
    {
        security.setRetired(true);
        addEvent(TODAY.plusDays(5), TODAY.plusDays(20), eur(1));

        model.setIncludeExpectedDividends(true);
        model.configure(TODAY.getYear() - 1, Mode.DIVIDENDS, true, true, CostMethod.FIFO);

        assertThat(model.getAllLines().stream().anyMatch(l -> l.getVehicle() == security), is(false));
        assertThat(model.getExpectedValue(model.getSumRetired(), 0, 100), is(Values.Amount.factorize(10)));
        assertThat(model.getExpectedValue(model.getSum(), 0, 100), is(Values.Amount.factorize(10)));
    }

    @Test
    public void testCellShowsBookedAndExpectedValues()
    {
        var line = new PaymentsViewModel.Line(security, false, 1);
        var sum = new PaymentsViewModel.Line(null, false, 1);

        // like before: no text for zero values of a security
        assertThat(PaymentsMatrixCell.format(line, 0, 0), is(Values.Amount.formatNonZero(0L)));
        assertThat(PaymentsMatrixCell.format(sum, 0, 0), is(Values.Amount.format(0L)));
        assertThat(PaymentsMatrixCell.format(line, Values.Amount.factorize(84.84), 0),
                        is(Values.Amount.format(Values.Amount.factorize(84.84))));
        assertThat(PaymentsMatrixCell.format(line, 0, Values.Amount.factorize(9.3)),
                        is(Values.Amount.format(Values.Amount.factorize(9.3)) + "*"));
        assertThat(PaymentsMatrixCell.format(line, Values.Amount.factorize(84.84), Values.Amount.factorize(9.3)),
                        is(Values.Amount.format(Values.Amount.factorize(84.84)) + " + "
                                        + Values.Amount.format(Values.Amount.factorize(9.3)) + "*"));
    }
}
