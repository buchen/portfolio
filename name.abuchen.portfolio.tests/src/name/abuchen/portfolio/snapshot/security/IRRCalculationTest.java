package name.abuchen.portfolio.snapshot.security;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.util.ArrayList;
import java.util.List;

import org.hamcrest.number.IsCloseTo;
import org.junit.Test;

import name.abuchen.portfolio.junit.TestCurrencyConverter;
import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.SecurityPrice;
import name.abuchen.portfolio.model.Transaction.Unit;
import name.abuchen.portfolio.money.CurrencyUnit;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.snapshot.SecurityPosition;

@SuppressWarnings("nls")
public class IRRCalculationTest
{

    @Test
    public void testDividendPaymentsWithTaxes()
    {
        List<CalculationLineItem> tx = new ArrayList<>();

        Portfolio portfolio = new Portfolio();
        Security security = new Security();

        tx.add(CalculationLineItem.of(portfolio,
                        new PortfolioTransaction(LocalDateTime.of(2015, Month.DECEMBER, 31, 0, 0), //
                                        CurrencyUnit.EUR, Values.Amount.factorize(1000), //
                                        security, Values.Share.factorize(10), PortfolioTransaction.Type.BUY, //
                                        Values.Amount.factorize(10), 0)));

        AccountTransaction t = new AccountTransaction();
        t.setType(AccountTransaction.Type.DIVIDENDS);
        t.setDateTime(LocalDateTime.parse("2016-06-01T00:00"));
        t.setSecurity(security);
        t.setMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(100)));
        t.setShares(Values.Share.factorize(10));
        t.addUnit(new Unit(Unit.Type.TAX, Money.of(CurrencyUnit.EUR, Values.Amount.factorize(50))));
        tx.add(CalculationLineItem.of(new Account(), t));

        tx.add(CalculationLineItem.of(portfolio,
                        new PortfolioTransaction(LocalDateTime.of(2016, Month.DECEMBER, 31, 0, 0), //
                                        CurrencyUnit.EUR, Values.Amount.factorize(1200), //
                                        security, Values.Share.factorize(10), PortfolioTransaction.Type.SELL, //
                                        Values.Amount.factorize(10), Values.Amount.factorize(30))));

        IRRCalculation calculation = Calculation.perform(IRRCalculation.class, new TestCurrencyConverter(), security,
                        tx);

        // Excel verification
        // 31.12.15 -1000
        // 01.06.16 150
        // 31.12.16 1230
        // =XINTZINSFUSS(B1:B3;A1:A3) = 0,412128788

        assertThat(calculation.getIRR(), IsCloseTo.closeTo(0.412128788d, 0.00000001d));
    }

    /**
     * A security without any price is valued at zero. Without any inflow, the
     * IRR must not be reported as a total loss (-100 %).
     */
    @Test
    public void testNoTotalLossIfSecurityHasNoPrice()
    {
        var portfolio = new Portfolio();
        var security = new Security("Test", CurrencyUnit.EUR);

        var buy = new PortfolioTransaction(LocalDateTime.of(2025, Month.JANUARY, 2, 0, 0), CurrencyUnit.EUR,
                        Values.Amount.factorize(1000), security, Values.Share.factorize(10),
                        PortfolioTransaction.Type.BUY, 0, 0);

        var end = LocalDateTime.of(2025, Month.DECEMBER, 31, 0, 0);

        List<CalculationLineItem> tx = new ArrayList<>();
        tx.add(CalculationLineItem.of(portfolio, buy));
        tx.add(CalculationLineItem.atEnd(portfolio, new SecurityPosition(security, new TestCurrencyConverter(),
                        security.getSecurityPrice(end.toLocalDate()), List.of(buy)), end));

        var calculation = Calculation.perform(IRRCalculation.class, new TestCurrencyConverter(), security, tx);
        assertThat(Double.isNaN(calculation.getIRR()), is(true));

        // with a price of zero, the security is a total loss
        security.addPrice(new SecurityPrice(LocalDate.of(2025, Month.JUNE, 30), 0));

        calculation = Calculation.perform(IRRCalculation.class, new TestCurrencyConverter(), security, tx);
        assertThat(calculation.getIRR(), is(-1d));
    }

    /**
     * If the position was sold before the period and only a fee is booked
     * within the period, no capital was invested. The IRR must not be reported
     * as a total loss (-100 %).
     */
    @Test
    public void testNoTotalLossIfOnlyFeeWithoutPosition()
    {
        var portfolio = new Portfolio();
        var security = new Security("Test", CurrencyUnit.EUR);
        security.addPrice(new SecurityPrice(LocalDate.of(2024, Month.DECEMBER, 31), Values.Quote.factorize(100)));

        var fee = new AccountTransaction();
        fee.setType(AccountTransaction.Type.FEES);
        fee.setDateTime(LocalDateTime.parse("2025-06-01T00:00"));
        fee.setSecurity(security);
        fee.setMonetaryAmount(Money.of(CurrencyUnit.EUR, Values.Amount.factorize(50)));

        var start = LocalDateTime.of(2024, Month.DECEMBER, 31, 0, 0);
        var end = LocalDateTime.of(2025, Month.DECEMBER, 31, 0, 0);

        List<CalculationLineItem> tx = new ArrayList<>();
        tx.add(CalculationLineItem.atStart(portfolio, new SecurityPosition(security, new TestCurrencyConverter(),
                        security.getSecurityPrice(start.toLocalDate()), List.of()), start));
        tx.add(CalculationLineItem.of(new Account(), fee));
        tx.add(CalculationLineItem.atEnd(portfolio, new SecurityPosition(security, new TestCurrencyConverter(),
                        security.getSecurityPrice(end.toLocalDate()), List.of()), end));

        var calculation = Calculation.perform(IRRCalculation.class, new TestCurrencyConverter(), security, tx);
        assertThat(Double.isNaN(calculation.getIRR()), is(true));
    }
}
