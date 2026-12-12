package name.abuchen.portfolio.datatransfer.actions;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;

import java.beans.BeanInfo;
import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

import org.junit.Test;

import name.abuchen.portfolio.datatransfer.DuplicatesWithinImport;
import name.abuchen.portfolio.datatransfer.Extractor;
import name.abuchen.portfolio.datatransfer.Extractor.AccountTransferItem;
import name.abuchen.portfolio.datatransfer.Extractor.BuySellEntryItem;
import name.abuchen.portfolio.datatransfer.Extractor.TransactionItem;
import name.abuchen.portfolio.datatransfer.ImportAction;
import name.abuchen.portfolio.datatransfer.ImportAction.Status.Code;
import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.AccountTransferEntry;
import name.abuchen.portfolio.model.BuySellEntry;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.Transaction;
import name.abuchen.portfolio.money.Values;

public class DetectDuplicatesActionTest
{
    @SuppressWarnings("nls")
    @Test
    public void testDuplicateDetection4AccountTransaction() throws IntrospectionException, ReflectiveOperationException
    {
        var action = new DetectDuplicatesAction(new Client());

        new PropertyChecker<AccountTransaction>(
                        AccountTransaction.class, "note", "source", "forex", "monetaryAmount", "exDate", "updatedAt")
                                        .before((name, o, c) -> assertThat(name,
                                                        action.process(o, account(c)).getCode(), is(Code.WARNING)))
                                        .after((name, o, c) -> assertThat(name, action.process(o, account(c)).getCode(),
                                                        is(Code.OK)))
                                        .run();
    }

    @SuppressWarnings("nls")
    @Test
    public void testDuplicateDetection4PortfolioTransaction()
                    throws IntrospectionException, ReflectiveOperationException
    {
        var action = new DetectDuplicatesAction(new Client());

        new PropertyChecker<PortfolioTransaction>(PortfolioTransaction.class, "fees", "taxes", "note", "source",
                        "forex", "monetaryAmount", "updatedAt") //
                                        .before((name, o, c) -> assertThat(name,
                                                        action.process(o, portfolio(c)).getCode(), is(Code.WARNING)))
                                        .after((name, o, c) -> assertThat(name,
                                                        action.process(o, portfolio(c)).getCode(), is(Code.OK)))
                                        .run();
    }

    @SuppressWarnings("nls")
    @Test
    public void testDuplicateDetectionWithPurchaseAndDeliveryPairs()
                    throws IntrospectionException, ReflectiveOperationException
    {
        var action = new DetectDuplicatesAction(new Client());

        new PropertyChecker<PortfolioTransaction>(PortfolioTransaction.class, "type", "fees", "taxes", "note", "source",
                        "forex", "monetaryAmount", "updatedAt") //
                                        .before((name, o, c) -> {
                                            o.setType(PortfolioTransaction.Type.BUY);
                                            c.setType(PortfolioTransaction.Type.DELIVERY_INBOUND);
                                            assertThat(name, action.process(o, portfolio(c)).getCode(),
                                                            is(Code.WARNING));
                                        }) //
                                        .after((name, o, c) -> assertThat(name,
                                                        action.process(o, portfolio(c)).getCode(), is(Code.OK)))
                                        .run();

        new PropertyChecker<PortfolioTransaction>(PortfolioTransaction.class, "type", "fees", "taxes", "note", "source",
                        "forex", "monetaryAmount", "updatedAt") //
                                        .before((name, o, c) -> {
                                            o.setType(PortfolioTransaction.Type.SELL);
                                            c.setType(PortfolioTransaction.Type.DELIVERY_OUTBOUND);
                                            assertThat(name, action.process(o, portfolio(c)).getCode(),
                                                            is(Code.WARNING));
                                        }) //
                                        .after((name, o, c) -> assertThat(name,
                                                        action.process(o, portfolio(c)).getCode(), is(Code.OK)))
                                        .run();

    }

    @Test
    public void testDuplicateDetectionWithTransferInAndDeposit()
    {
        var transferIn = getTestEntry(AccountTransaction.Type.TRANSFER_IN);
        var deposit = getTestEntry(AccountTransaction.Type.DEPOSIT);

        var action = new DetectDuplicatesAction(new Client());

        var status = action.process(deposit, account(transferIn));

        assertThat(status.getCode(), is(Code.WARNING));

        // check vice versa
        status = action.process(transferIn, account(deposit));

        assertThat(status.getCode(), is(Code.WARNING));
    }

    @Test
    public void testDuplicateDetectionWithTransferOutAndWithdrawal()
    {
        var transferOut = getTestEntry(AccountTransaction.Type.TRANSFER_OUT);
        var withdrawl = getTestEntry(AccountTransaction.Type.REMOVAL);

        var action = new DetectDuplicatesAction(new Client());

        var status = action.process(withdrawl, account(transferOut));

        assertThat(status.getCode(), is(Code.WARNING));

        // check vice versa
        status = action.process(transferOut, account(withdrawl));

        assertThat(status.getCode(), is(Code.WARNING));
    }

    @Test
    public void testDividendWithoutShareCountMatchesExistingDividend()
    {
        var security = new Security("Example", "EUR"); //$NON-NLS-1$ //$NON-NLS-2$
        var existing = getTestEntry(AccountTransaction.Type.DIVIDENDS);
        existing.setSecurity(security);
        existing.setShares(100L * Values.Share.factor());

        var imported = getTestEntry(AccountTransaction.Type.DIVIDENDS);
        imported.setSecurity(security);

        var action = new DetectDuplicatesAction(new Client());
        assertThat(action.process(imported, account(existing)).getCode(), is(Code.WARNING));

        imported.setShares(100L * Values.Share.factor());
        assertThat(action.process(imported, account(existing)).getCode(), is(Code.WARNING));

        imported.setShares(101L * Values.Share.factor());
        assertThat(action.process(imported, account(existing)).getCode(), is(Code.OK));
    }

    @Test
    public void testExistingTransactionWithoutDateIsNoDuplicate()
    {
        var withoutDate = getTestEntry(AccountTransaction.Type.FEES);
        withoutDate.setDateTime(null);

        var action = new DetectDuplicatesAction(new Client());
        assertThat(action.process(getTestEntry(AccountTransaction.Type.FEES), account(withoutDate)).getCode(),
                        is(Code.OK));
    }

    @Test
    public void testTransactionsWithDifferentTimesAreNoDuplicates()
    {
        var existing = getTestEntry(AccountTransaction.Type.FEES);
        existing.setDateTime(LocalDateTime.of(2025, 12, 15, 10, 0));

        var imported = getTestEntry(AccountTransaction.Type.FEES);
        var action = new DetectDuplicatesAction(new Client());

        imported.setDateTime(LocalDateTime.of(2025, 12, 15, 10, 1));
        assertThat(action.process(imported, account(existing)).getCode(), is(Code.OK));

        // times are compared with minute precision
        imported.setDateTime(LocalDateTime.of(2025, 12, 15, 10, 0, 42));
        assertThat(action.process(imported, account(existing)).getCode(), is(Code.WARNING));
    }

    @Test
    public void testTransactionWithoutTimeMatchesAnyTime()
    {
        var withTime = getTestEntry(AccountTransaction.Type.FEES);
        withTime.setDateTime(LocalDateTime.of(2025, 12, 15, 10, 0));

        var withoutTime = getTestEntry(AccountTransaction.Type.FEES);

        var action = new DetectDuplicatesAction(new Client());
        assertThat(action.process(withoutTime, account(withTime)).getCode(), is(Code.WARNING));
        assertThat(action.process(withTime, account(withoutTime)).getCode(), is(Code.WARNING));
    }

    @SuppressWarnings("nls")
    @Test
    public void testExistingTransactionMarksOnlyOneOfIdenticalImportedBuys()
    {
        // issue #6301: one buy exists, three identical buys are imported (one
        // of them is the existing one). Only one is marked, two are importable.
        var security = new Security("Example", "EUR");
        var account = eurAccount();
        var portfolio = new Portfolio();
        existingBuy(security, "Kauf02.pdf", LocalDateTime.of(2025, 12, 15, 0, 0), account, portfolio);

        var items = List.<Extractor.Item>of( //
                        new BuySellEntryItem(buy(security, "Kauf01.pdf", LocalDateTime.of(2025, 12, 15, 0, 0))),
                        new BuySellEntryItem(buy(security, "Kauf02.pdf", LocalDateTime.of(2025, 12, 15, 0, 0))),
                        new BuySellEntryItem(buy(security, "Kauf03.pdf", LocalDateTime.of(2025, 12, 15, 0, 0))));

        // the item with the same file name as the existing buy is marked
        assertThat(statusOf(items, account, portfolio, false), is(List.of(Code.OK, Code.WARNING, Code.OK)));
    }

    @SuppressWarnings("nls")
    @Test
    public void testExistingTransactionsMarkAsManyImportedTransactions()
    {
        var account = eurAccount();
        account.addTransaction(fee("Gebuehr01.pdf", 0, 0));
        account.addTransaction(fee("Gebuehr02.pdf", 0, 0));

        var items = List.<Extractor.Item>of(new TransactionItem(fee("Gebuehr01.pdf", 0, 0)),
                        new TransactionItem(fee("Gebuehr02.pdf", 0, 0)),
                        new TransactionItem(fee("Gebuehr03.pdf", 0, 0)));

        assertThat(statusOf(items, account, new Portfolio(), false),
                        is(List.of(Code.WARNING, Code.WARNING, Code.OK)));
    }

    @SuppressWarnings("nls")
    @Test
    public void testConstructorWithoutItemsMarksAllMatchingTransactions()
    {
        var account = eurAccount();
        account.addTransaction(fee("Gebuehr01.pdf", 0, 0));

        var action = new DetectDuplicatesAction(new Client());

        assertThat(action.process(fee("Gebuehr01.pdf", 0, 0), account).getCode(), is(Code.WARNING));
        assertThat(action.process(fee("Gebuehr02.pdf", 0, 0), account).getCode(), is(Code.WARNING));
    }

    @SuppressWarnings("nls")
    @Test
    public void testAssignmentPrefersSameTime()
    {
        var account = eurAccount();
        account.addTransaction(fee("Kontoauszug01.pdf", 10, 15));

        var items = List.<Extractor.Item>of(new TransactionItem(fee("Gebuehr01.pdf", 0, 0)),
                        new TransactionItem(fee("Gebuehr02.pdf", 10, 15)));

        assertThat(statusOf(items, account, new Portfolio(), false), is(List.of(Code.OK, Code.WARNING)));
    }

    @SuppressWarnings("nls")
    @Test
    public void testAssignmentPrefersSameFileNameOverSameTime()
    {
        var account = eurAccount();
        account.addTransaction(fee("Gebuehr02.pdf", 10, 15));

        var items = List.<Extractor.Item>of(new TransactionItem(fee("Gebuehr01.pdf", 10, 15)),
                        new TransactionItem(fee("Gebuehr02.pdf", 0, 0)));

        assertThat(statusOf(items, account, new Portfolio(), false), is(List.of(Code.OK, Code.WARNING)));
    }

    @SuppressWarnings("nls")
    @Test
    public void testAssignmentMarksAsManyImportedTransactionsAsPossible()
    {
        // the fee without time prefers the existing fee from the same file,
        // but the fee at 10:00 can only be assigned to that one. The preferred
        // assignment is changed so that both imported fees are marked.
        var account = eurAccount();
        account.addTransaction(fee("Gebuehr01.pdf", 10, 0));
        account.addTransaction(fee("Kontoauszug01.pdf", 11, 0));

        var items = List.<Extractor.Item>of(new TransactionItem(fee("Gebuehr01.pdf", 0, 0)),
                        new TransactionItem(fee("Gebuehr02.pdf", 10, 0)));

        assertThat(statusOf(items, account, new Portfolio(), false), is(List.of(Code.WARNING, Code.WARNING)));
    }

    @SuppressWarnings("nls")
    @Test
    public void testAssignmentDoesNotDependOnOrderOfItems()
    {
        var account = eurAccount();
        account.addTransaction(fee("Kontoauszug01.pdf", 0, 0));
        account.addTransaction(fee("Kontoauszug01.pdf", 0, 0));

        List<Extractor.Item> all = List.of(new TransactionItem(fee("Gebuehr01.pdf", 10, 0)),
                        new TransactionItem(fee("Gebuehr02.pdf", 11, 0)),
                        new TransactionItem(fee("Gebuehr03.pdf", 0, 0)),
                        new TransactionItem(fee("Kontoauszug01.pdf", 0, 0)));

        Set<Extractor.Item> expected = null;

        for (var order : permutations(List.of(0, 1, 2, 3)))
        {
            var items = order.stream().map(all::get).toList();
            var codes = statusOf(items, account, new Portfolio(), false);

            Set<Extractor.Item> marked = Collections.newSetFromMap(new IdentityHashMap<>());
            for (int ii = 0; ii < items.size(); ii++)
            {
                if (codes.get(ii) == Code.WARNING)
                    marked.add(items.get(ii));
            }

            // two existing fees mark two imported fees
            assertThat(order.toString(), marked.size(), is(2));

            if (expected == null)
                expected = marked;
            else
                assertThat(order.toString(), marked, is(expected));
        }

        // the fee from the same file is preferred
        assertThat(expected.contains(all.get(3)), is(true));
    }

    @SuppressWarnings("nls")
    @Test
    public void testItemsWithErrorsDoNotUseUpExistingTransactions()
    {
        // the fee exists already. The same fee is imported twice, the copy
        // with the same file name cannot be imported because of an error: the
        // other copy must be marked, otherwise it would be imported again
        var account = eurAccount();
        account.addTransaction(fee("Gebuehr01.pdf", 0, 0));

        var withError = new TransactionItem(fee("Gebuehr01.pdf", 0, 0));
        var withoutError = new TransactionItem(fee("Kontoauszug01.pdf", 0, 0));
        var items = List.<Extractor.Item>of(withError, withoutError);

        assertThat(statusOf(items, account, new Portfolio(), item -> item == withError),
                        is(List.of(Code.WARNING, Code.WARNING)));
    }

    @SuppressWarnings("nls")
    @Test
    public void testDuplicatesWithinImportDoNotUseUpExistingTransactions()
    {
        // the fee exists already, the import contains the same document twice
        var account = eurAccount();
        account.addTransaction(fee("Gebuehr01.pdf", 10, 0));

        var items = List.<Extractor.Item>of(new TransactionItem(fee("Gebuehr01.pdf", 10, 0)),
                        new TransactionItem(fee("Gebuehr01 (Kopie).pdf", 10, 0)));

        assertThat(statusOf(items, account, new Portfolio(), true), is(List.of(Code.WARNING, Code.WARNING)));
    }

    @SuppressWarnings("nls")
    @Test
    public void testIdenticalBuysWithDifferentTimesFromDifferentFilesInPDFImport()
    {
        // issue #6301 as in the PDF import (duplicates within the import are
        // detected as well): the documents state different times, therefore
        // the buys are distinct transactions and only the existing one is
        // marked
        var security = new Security("Example", "EUR");
        var account = eurAccount();
        var portfolio = new Portfolio();
        existingBuy(security, "Kauf02.pdf", LocalDateTime.of(2025, 12, 15, 11, 30, 12), account, portfolio);

        var items = List.<Extractor.Item>of( //
                        new BuySellEntryItem(buy(security, "Kauf01.pdf", LocalDateTime.of(2025, 12, 15, 10, 0, 5))),
                        new BuySellEntryItem(buy(security, "Kauf02.pdf", LocalDateTime.of(2025, 12, 15, 11, 30, 12))),
                        new BuySellEntryItem(buy(security, "Kauf03.pdf", LocalDateTime.of(2025, 12, 15, 14, 5, 47))));

        assertThat(statusOf(items, account, portfolio, true), is(List.of(Code.OK, Code.WARNING, Code.OK)));
    }

    @SuppressWarnings("nls")
    @Test
    public void testIdenticalBuysWithoutTimeFromDifferentFilesInPDFImport()
    {
        // without time, identical buys from different files cannot be told
        // apart from copies of the same document: within the import they are
        // considered copies, the remaining one is the existing buy. All are
        // marked, the user can still import them.
        var security = new Security("Example", "EUR");
        var account = eurAccount();
        var portfolio = new Portfolio();
        existingBuy(security, "Kauf02.pdf", LocalDateTime.of(2025, 12, 15, 0, 0), account, portfolio);

        var items = List.<Extractor.Item>of( //
                        new BuySellEntryItem(buy(security, "Kauf01.pdf", LocalDateTime.of(2025, 12, 15, 0, 0))),
                        new BuySellEntryItem(buy(security, "Kauf02.pdf", LocalDateTime.of(2025, 12, 15, 0, 0))),
                        new BuySellEntryItem(buy(security, "Kauf03.pdf", LocalDateTime.of(2025, 12, 15, 0, 0))));

        assertThat(statusOf(items, account, portfolio, true), is(List.of(Code.WARNING, Code.WARNING, Code.WARNING)));
    }

    @SuppressWarnings("nls")
    @Test
    public void testAssignmentWithAccountTransfers()
    {
        var source = eurAccount();
        var target = eurAccount();
        var existing = transfer(source, target, "Kontoauszug01.pdf");
        existing.insert();

        var items = List.<Extractor.Item>of(
                        new AccountTransferItem(transfer(source, target, "Kontoauszug01.pdf"), true),
                        new AccountTransferItem(transfer(source, target, "Kontoauszug02.pdf"), true));

        var context = context(source, new Portfolio(), target);
        var action = new DetectDuplicatesAction(new Client(), items, context, item -> false);

        assertThat(items.stream().map(item -> item.apply(action, context).getCode()).toList(),
                        is(List.of(Code.WARNING, Code.OK)));
    }

    @SuppressWarnings("nls")
    @Test
    public void testBuyMatchingOnlyTheAccountSideUsesUpTheExistingBuy()
    {
        // the existing buy was booked into another portfolio: the account
        // side matches, therefore one of the imported buys is marked
        var security = new Security("Example", "EUR");
        var account = eurAccount();
        existingBuy(security, "Kauf01.pdf", LocalDateTime.of(2025, 12, 15, 0, 0), account, new Portfolio());

        var items = List.<Extractor.Item>of( //
                        new BuySellEntryItem(buy(security, "Kauf01.pdf", LocalDateTime.of(2025, 12, 15, 0, 0))),
                        new BuySellEntryItem(buy(security, "Kauf02.pdf", LocalDateTime.of(2025, 12, 15, 0, 0))));

        assertThat(statusOf(items, account, new Portfolio(), false), is(List.of(Code.WARNING, Code.OK)));
    }

    @SuppressWarnings("nls")
    @Test
    public void testItemWithoutAccountDoesNotChangeTheAssignment()
    {
        // there is no account for USD: the item cannot be applied and does
        // not take part in the assignment
        var account = eurAccount();
        account.addTransaction(fee("Gebuehr01.pdf", 0, 0));

        var usd = fee("Gebuehr01.pdf", 0, 0);
        usd.setCurrencyCode("USD");

        var items = List.<Extractor.Item>of(new TransactionItem(usd), new TransactionItem(fee("Gebuehr02.pdf", 0, 0)),
                        new TransactionItem(fee("Gebuehr03.pdf", 0, 0)));

        assertThat(statusOf(items, account, new Portfolio(), false), is(List.of(Code.ERROR, Code.WARNING, Code.OK)));
    }

    @SuppressWarnings("nls")
    @Test
    public void testAssignmentWithEquivalentTypes()
    {
        // an existing outbound transfer matches an imported removal
        var account = eurAccount();
        account.addTransaction(getTestEntry(AccountTransaction.Type.TRANSFER_OUT, "Kontoauszug01.pdf"));

        var items = List.<Extractor.Item>of(
                        new TransactionItem(getTestEntry(AccountTransaction.Type.REMOVAL, "Kontoauszug01.pdf")),
                        new TransactionItem(getTestEntry(AccountTransaction.Type.REMOVAL, "Kontoauszug02.pdf")));

        assertThat(statusOf(items, account, new Portfolio(), false), is(List.of(Code.WARNING, Code.OK)));
    }

    @SuppressWarnings("nls")
    @Test
    public void testExistingTransactionWithoutDateDoesNotStopTheAssignment()
    {
        // the assignment runs for all items at once: an existing transaction
        // without date must not abort it
        var account = eurAccount();
        var withoutDate = fee("Gebuehr01.pdf", 0, 0);
        withoutDate.setDateTime(null);
        account.addTransaction(withoutDate);
        account.addTransaction(fee("Gebuehr02.pdf", 0, 0));

        var items = List.<Extractor.Item>of(new TransactionItem(fee("Gebuehr01.pdf", 0, 0)),
                        new TransactionItem(fee("Gebuehr02.pdf", 0, 0)));

        assertThat(statusOf(items, account, new Portfolio(), false), is(List.of(Code.OK, Code.WARNING)));
    }

    /**
     * Returns the status of each item as in the review of the import: the
     * duplicates within the import (if enabled) do not take part in the
     * assignment to existing transactions.
     */
    private List<Code> statusOf(List<Extractor.Item> items, Account account, Portfolio portfolio,
                    boolean withinImport)
    {
        var duplicates = withinImport ? DuplicatesWithinImport.of(items) : DuplicatesWithinImport.none();
        return statusOf(items, account, portfolio, duplicates::isDuplicate);
    }

    private List<Code> statusOf(List<Extractor.Item> items, Account account, Portfolio portfolio,
                    Predicate<Extractor.Item> excluded)
    {
        var context = context(account, portfolio, null);
        var action = new DetectDuplicatesAction(new Client(), items, context, excluded);

        return items.stream().map(item -> item.apply(action, context).getCode()).toList();
    }

    private Account eurAccount()
    {
        var account = new Account();
        account.setCurrencyCode("EUR"); //$NON-NLS-1$
        return account;
    }

    private AccountTransaction fee(String source, int hour, int minute)
    {
        var transaction = getTestEntry(AccountTransaction.Type.FEES, source);
        transaction.setDateTime(LocalDateTime.of(2025, 12, 15, hour, minute));
        return transaction;
    }

    private BuySellEntry buy(Security security, String source, LocalDateTime dateTime)
    {
        var entry = new BuySellEntry(PortfolioTransaction.Type.BUY);
        entry.setSecurity(security);
        entry.setShares(1000L);
        entry.setAmount(1000);
        entry.setCurrencyCode("EUR"); //$NON-NLS-1$
        entry.setDate(dateTime);
        entry.setSource(source);
        return entry;
    }

    private void existingBuy(Security security, String source, LocalDateTime dateTime, Account account,
                    Portfolio portfolio)
    {
        var entry = buy(security, source, dateTime);
        entry.setAccount(account);
        entry.setPortfolio(portfolio);
        entry.insert();
    }

    private AccountTransferEntry transfer(Account source, Account target, String filename)
    {
        var entry = new AccountTransferEntry(source, target);
        entry.setAmount(1000);
        entry.setCurrencyCode("EUR"); //$NON-NLS-1$
        entry.setDate(LocalDateTime.of(2025, 12, 15, 0, 0));
        entry.setSource(filename);
        return entry;
    }

    private static <T> List<List<T>> permutations(List<T> list)
    {
        if (list.isEmpty())
            return List.of(List.of());

        List<List<T>> result = new ArrayList<>();
        for (int ii = 0; ii < list.size(); ii++)
        {
            var head = list.get(ii);
            List<T> rest = new ArrayList<>(list);
            rest.remove(ii);
            for (var permutation : permutations(rest))
            {
                List<T> p = new ArrayList<>();
                p.add(head);
                p.addAll(permutation);
                result.add(p);
            }
        }
        return result;
    }

    /**
     * Context with one account (only for its currency) and one portfolio.
     */
    private ImportAction.Context context(Account account, Portfolio portfolio, Account secondaryAccount)
    {
        return new ImportAction.Context()
        {
            @Override
            public Account getAccount(String currencyCode)
            {
                return account.getCurrencyCode().equals(currencyCode) ? account : null;
            }

            @Override
            public Portfolio getPortfolio()
            {
                return portfolio;
            }

            @Override
            public Account getSecondaryAccount(String currencyCode)
            {
                return secondaryAccount;
            }

            @Override
            public Portfolio getSecondaryPortfolio()
            {
                return null;
            }
        };
    }

    private AccountTransaction getTestEntry(AccountTransaction.Type type, String source)
    {
        var transaction = getTestEntry(type);
        transaction.setSource(source);
        return transaction;
    }

    private AccountTransaction getTestEntry(AccountTransaction.Type type)
    {
        var transaction = new AccountTransaction();
        transaction.setType(type);
        transaction.setAmount(1000);
        transaction.setCurrencyCode("EUR"); //$NON-NLS-1$
        transaction.setDateTime(LocalDateTime.of(2025, 12, 15, 0, 0));

        return transaction;
    }

    private Account account(AccountTransaction t)
    {
        Account a = new Account();
        a.setCurrencyCode(t.getCurrencyCode());
        a.addTransaction(t);
        return a;
    }

    private Portfolio portfolio(PortfolioTransaction t)
    {
        Portfolio p = new Portfolio();
        p.addTransaction(t);
        return p;
    }

    @FunctionalInterface
    private interface Consumer<T>
    {
        void accept(String name, T original, T copy);
    }

    private static class PropertyChecker<T extends Transaction>
    {
        private Random random = new Random();

        private Class<T> type;
        private List<PropertyDescriptor> properties = new ArrayList<>();

        private Consumer<T> before;
        private Consumer<T> after;

        public PropertyChecker(Class<T> type, String... excludes) throws IntrospectionException
        {
            this.type = type;
            Set<String> excludedSet = new HashSet<>(Arrays.asList(excludes));

            BeanInfo info = Introspector.getBeanInfo(type);
            for (PropertyDescriptor p : info.getPropertyDescriptors()) // NOSONAR
            {
                if (excludedSet.contains(p.getName()))
                    continue;

                if (p.getWriteMethod() == null || p.getReadMethod() == null)
                    continue;

                properties.add(p);
            }
        }

        public PropertyChecker<T> before(Consumer<T> before)
        {
            this.before = before;
            return this;
        }

        public PropertyChecker<T> after(Consumer<T> after)
        {
            this.after = after;
            return this;
        }

        public void run() throws ReflectiveOperationException
        {
            for (PropertyDescriptor p : properties)
                check(p);
        }

        private void check(PropertyDescriptor change) throws ReflectiveOperationException
        {
            T instance = type.getDeclaredConstructor().newInstance();
            T other = type.getDeclaredConstructor().newInstance();

            for (PropertyDescriptor p : properties)
            {
                Object argument = arg(p.getPropertyType());
                p.getWriteMethod().invoke(instance, argument);
                p.getWriteMethod().invoke(other, argument);
            }

            before.accept(change.getName(), instance, other);

            change.getWriteMethod().invoke(other,
                            alternative(change.getPropertyType(), change.getReadMethod().invoke(other)));

            after.accept(change.getName(), instance, other);
        }

        private Object alternative(Class<?> propertyType, Object value)
        {
            if (propertyType == String.class)
            {
                return "x" + value; //$NON-NLS-1$
            }
            else if (propertyType == long.class)
            {
                return ((long) value) + 1;
            }
            else if (propertyType == LocalDate.class)
            {
                return LocalDate.of(1999, 1, 1);
            }
            else if (propertyType == LocalDateTime.class)
            {
                return LocalDateTime.of(1999, 1, 1, 0, 0, 0);
            }
            else if (propertyType == Security.class)
            {
                return new Security();
            }
            else if (propertyType == AccountTransaction.Type.class)
            {
                return AccountTransaction.Type.values()[(((AccountTransaction.Type) value).ordinal() + 1)
                                % AccountTransaction.Type.values().length];
            }
            else if (propertyType == PortfolioTransaction.Type.class)
            {
                return PortfolioTransaction.Type.values()[(((PortfolioTransaction.Type) value).ordinal() + 1)
                                % PortfolioTransaction.Type.values().length];
            }
            else
            {
                throw new UnsupportedOperationException(propertyType.getName());
            }
        }

        private Object arg(Class<?> propertyType)
        {
            if (propertyType == String.class)
            {
                char start = ' ';
                char end = 'z';
                int range = end - start;

                StringBuilder builder = new StringBuilder();
                for (int ii = 0; ii < 10; ii++)
                    builder.append((char) (random.nextInt(range) + start));

                return builder.toString();
            }
            else if (propertyType == long.class)
            {
                return random.nextLong();
            }
            else if (propertyType == LocalDate.class)
            {
                return LocalDate.of(2000 + random.nextInt(30), 1, 1);
            }
            else if (propertyType == LocalDateTime.class)
            {
                return LocalDateTime.of(2000 + random.nextInt(30), 1, 1, 0, 0, 0);
            }
            else if (propertyType == Security.class)
            {
                return new Security();
            }
            else if (propertyType == AccountTransaction.Type.class)
            {
                return AccountTransaction.Type.values()[random.nextInt(AccountTransaction.Type.values().length)];
            }
            else if (propertyType == PortfolioTransaction.Type.class)
            {
                return PortfolioTransaction.Type.values()[random.nextInt(PortfolioTransaction.Type.values().length)];
            }
            else
            {
                throw new UnsupportedOperationException(propertyType.getName());
            }
        }
    }
}
