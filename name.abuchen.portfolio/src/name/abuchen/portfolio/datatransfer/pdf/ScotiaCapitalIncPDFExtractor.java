package name.abuchen.portfolio.datatransfer.pdf;

import static name.abuchen.portfolio.datatransfer.ExtractorUtils.checkAndSetFee;
import static name.abuchen.portfolio.datatransfer.ExtractorUtils.checkAndSetTax;
import static name.abuchen.portfolio.util.TextUtil.trim;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.datatransfer.DocumentContext;
import name.abuchen.portfolio.datatransfer.ExtractorUtils;
import name.abuchen.portfolio.datatransfer.pdf.PDFParser.Block;
import name.abuchen.portfolio.datatransfer.pdf.PDFParser.DocumentType;
import name.abuchen.portfolio.datatransfer.pdf.PDFParser.LineSpan;
import name.abuchen.portfolio.datatransfer.pdf.PDFParser.ParsedData;
import name.abuchen.portfolio.datatransfer.pdf.PDFParser.SplittingStrategy;
import name.abuchen.portfolio.datatransfer.pdf.PDFParser.Transaction;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.BuySellEntry;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.Values;

/**
 * @formatter:off
 * @implSpec Activity lines show month and day only; the year comes from the statement period. Months are cut
 *           to three letters because the date formatter does not know Canadian abbreviations ("June", "Sept.").
 *
 *           The credited dividend is already net; "NON-RES TAX WITHHELD" follows it and is not deducted again.
 *           The two "REINVEST" bookings of a DRIP cancel each other out and are skipped. The tax withheld on a
 *           registered-account withdrawal is income tax, not investment tax, so it is imported as a removal.
 *
 *           Norbert's gambit converts USD to CAD: buy an interlisted ETF in the USD section, journal the shares
 *           to the CAD section ("TRANSFER", "U$ - C$"), sell them there. Purchase and sale become removal and
 *           deposit. Both transfers are in the statement of the journaling day, but a trade can fall into the
 *           previous or next month, hence the second matching over all imported statements in postProcessing.
 *           A trade whose own statement lacks the transfer cannot be recognized.
 * @formatter:on
 */
@SuppressWarnings("nls")
public class ScotiaCapitalIncPDFExtractor extends AbstractPDFExtractor
{
    /**
     * The security name can be continued in the line following the activity
     * line. These lines do not belong to the security name.
     */
    private static final Pattern NO_NAME_CONTINUATION = Pattern.compile("^(" //
                    + "(## )?[A-Z][a-z]{2,3}\\.? [\\d]{1,2} .*" //
                    + "|(STP|UNSOLICITED|CASH DIV|DIST|REINV(EST)?|FUNDS HELD|DIVIDEND|REC|BROKERAGE|Page|Closing|SWSTM|EXCHANGE RATE|WE ARE ACTING|BOOK VALUE|STK SPLIT)\\b.*" //
                    + "|(DPP|DRIP|YIELD TO MATURITY|AS OF|STOCK MERGER|CASH IN LIEU|CPN INT|ISSUE REDEEMED)\\b.*" //
                    + "|DUE [\\d]{2}\\/.*" //
                    + "|U\\$ \\- C\\$" //
                    + ")$");

    /**
     * Every activity starts with the date. The last activity is followed by
     * the closing cash balance. The month is matched by name, because the
     * page footer ("Page 7 of 10") has the same structure.
     */
    private static final Pattern ACTIVITY_LINE = Pattern
                    .compile("^(## )?(Jan|Feb|Mar|Apr|May|June?|July?|Aug|Sept?|Oct|Nov|Dec)\\.? [\\d]{1,2} .*$");
    private static final Pattern CLOSING_LINE = Pattern.compile("^Closing Cash Balance .*$");

    private static final Pattern PAGE_LINE = Pattern.compile("^Page [\\d]+ of [\\d]+$");

    private static final String EXCHANGE_RATE = "exchangeRate";
    private static final String NAME2 = "name2";
    private static final String NAME3 = "name3";
    private static final String NAME_AFTER_PAGE_BREAK = "nameAfterPageBreak";
    private static final String NORBERTS_GAMBIT = "norbertsGambit";
    private static final String MATURITY = "maturity";
    private static final String NORBERTS_GAMBIT_TRADE = "trade";
    private static final String NORBERTS_GAMBIT_TRANSFER = "transfer";
    private static final String NORBERTS_GAMBIT_USED = "used";
    private static final String SIDE_BUY = "BUY";
    private static final String SIDE_SELL = "SELL";
    private static final String NORBERTS_GAMBIT_TRADE_SIDE = "norbertsGambitTradeSide";
    private static final String NORBERTS_GAMBIT_NOTE_WITHOUT_COUNTERPART = "Norbert's gambit: counterpart not in the imported statements";

    /**
     * One side of Norbert's gambit without counterpart in its statement:
     * either a transfer (the expected trade) or a regular trade.
     */
    private record NorbertsGambitLeg(String currency, String side, String name, long shares, Item item)
    {
        boolean matches(NorbertsGambitLeg other)
        {
            return currency.equals(other.currency) && side.equals(other.side) && name.equals(other.name)
                            && shares == other.shares;
        }
    }

    /**
     * Transfers and trades without counterpart in their statement, collected
     * over all statements of one import and matched in postProcessing.
     */
    private final List<NorbertsGambitLeg> openTransfers = new ArrayList<>();
    private final List<NorbertsGambitLeg> openTrades = new ArrayList<>();

    public ScotiaCapitalIncPDFExtractor(Client client)
    {
        super(client);

        addBankIdentifier("Scotia iTRADE");

        addAccountStatementTransaction();
    }

    @Override
    public String getLabel()
    {
        return "Scotia iTRADE";
    }

    private void addAccountStatementTransaction()
    {
        var currencyRange = new Block("^Portfolio Overview Account Currency: [A-Z]{3}$") //
                        .asRange(section -> section //
                                        // @formatter:off
                                        // Portfolio Overview Account Currency: CAD
                                        // @formatter:on
                                        .attributes("currency") //
                                        .match("^Portfolio Overview Account Currency: (?<currency>[A-Z]{3})$"));

        var yearRange = new Block("^For the Period: .* [\\d]{4}$") //
                        .asRange(section -> section //
                                        // @formatter:off
                                        // For the Period: March 1 to 29, 2019
                                        // @formatter:on
                                        .attributes("year") //
                                        .match("^For the Period: .* (?<year>[\\d]{4})$"));

        final var type = new DocumentType("Monthly Activity", currencyRange, yearRange);
        this.addDocumentTyp(type);

        // @formatter:off
        // Jul. 08 BUY GLOBAL X US DLR CURRENCY 544 10.1000 -5,504.39
        // Jul. 08 SELL GLOBAL X US DLR CURRENCY -544 14.3300 7,785.53
        // @formatter:on
        var tradeScanBlock = new Block(activityBlocks("^(## )?[A-Z][a-z]{2,3}\\.? [\\d]{1,2} " //
                        + "(BUY .* \\-[\\.,\\d]+" //
                        + "|SELL .* \\-[\\.,\\d]+ [\\.,\\d]+ [\\.,\\d]+)$", null));
        type.addBlock(tradeScanBlock);
        tradeScanBlock.set(addNameContinuationSections(new Transaction<DocumentContext>()

                        .subject(type::getCurrentContext))

                        // The purchases and sales are counted before they are
                        // imported, so that Norbert's gambit is only recognized
                        // if both sides are in the statement
                        .oneOf( //
                                        section -> section //
                                                        .attributes("name", "name1", "shares") //
                                                        .documentRange("currency") //
                                                        .match("^(## )?[A-Z][a-z]{2,3}\\.? [\\d]{1,2} BUY (?<name>.*) (?<shares>[\\.,\\d]+) [\\.,\\d]+ \\-[\\.,\\d]+$") //
                                                        .match("^(## )?(?<name1>.*)$") //
                                                        .assign((t, v) -> countNorbertsGambit(t, NORBERTS_GAMBIT_TRADE, SIDE_BUY, v)),
                                        section -> section //
                                                        .attributes("name", "name1", "shares") //
                                                        .documentRange("currency") //
                                                        .match("^(## )?[A-Z][a-z]{2,3}\\.? [\\d]{1,2} SELL (?<name>.*) \\-(?<shares>[\\.,\\d]+) [\\.,\\d]+ [\\.,\\d]+$") //
                                                        .match("^(## )?(?<name1>.*)$") //
                                                        .assign((t, v) -> countNorbertsGambit(t, NORBERTS_GAMBIT_TRADE, SIDE_SELL, v)))

                        .wrap(t -> null));

        // @formatter:off
        // Jul. 08 TRANSFER GLOBAL X US DLR CURRENCY 544
        // ETF UNIT CL A
        // U$ - C$
        //
        // Jul. 08 TRANSFER GLOBAL X US DLR CURRENCY -544
        // ETF UNIT CL A
        // U$ - C$
        // @formatter:on
        var transferBlock = new Block(activityBlocks("^(## )?[A-Z][a-z]{2,3}\\.? [\\d]{1,2} TRANSFER .* (\\-)?[\\.,\\d]+$", //
                        "^U\\$ \\- C\\$$"));
        type.addBlock(transferBlock);
        transferBlock.set(addNameContinuationSections(new Transaction<DocumentContext>()

                        .subject(type::getCurrentContext))

                        // The transfer is not imported. It marks the purchase
                        // and the sale of the ETF as Norbert's gambit.
                        .section("name", "name1", "sign", "shares") //
                        .documentRange("currency") //
                        .match("^(## )?[A-Z][a-z]{2,3}\\.? [\\d]{1,2} TRANSFER (?<name>.*) (?<sign>(\\-)?)(?<shares>[\\.,\\d]+)$") //
                        .match("^(## )?(?<name1>.*)$") //
                        .assign((t, v) -> {
                            // The shares are transferred out of the section in
                            // which they were bought (-544) and into the section
                            // in which they are sold (544)
                            var side = "-".equals(v.get("sign")) ? SIDE_BUY : SIDE_SELL;
                            countNorbertsGambit(t, NORBERTS_GAMBIT_TRANSFER, side, v);
                        })

                        .wrap(t -> null));

        // @formatter:off
        // Mar. 14 BUY TWILIO INC 31 123.2999 -3,832.29
        // Mar. 20 PURCHASE CHORUS AVIATION INC 2 -13.90
        // Aug. 19 SELL TRADE DESK INC (THE) -30 13.4100 536.47
        // @formatter:on
        var buySellBlock = new Block(activityBlocks("^(## )?[A-Z][a-z]{2,3}\\.? [\\d]{1,2} " //
                        + "((BUY|PURCHASE) .* \\-[\\.,\\d]+" //
                        + "|SELL .* \\-[\\.,\\d]+ [\\.,\\d]+ [\\.,\\d]+" //
                        + "|REDEEMED .* \\-[\\.,\\d]+ [\\.,\\d]+)$", null));
        type.addBlock(buySellBlock);
        buySellBlock.set(addMaturitySection(addNameContinuationSections(new Transaction<BuySellEntry>()

                        .subject(() -> new BuySellEntry(PortfolioTransaction.Type.BUY))))

                        // @formatter:off
                        // EXCHANGE RATE 1.40750000
                        // @formatter:on
                        .section("exchangeRate").optional() //
                        .match("^EXCHANGE RATE (?<exchangeRate>[\\.,\\d]+)$") //
                        .assign((t, v) -> v.getTransactionContext().putString(EXCHANGE_RATE, v.get("exchangeRate")))

                        .oneOf( //
                                        // @formatter:off
                                        // Mar. 14 BUY TWILIO INC 31 123.2999 -3,832.29
                                        // CL A
                                        // STP PET
                                        // UNSOLICITED VIA INTERNET
                                        //
                                        // Mar. 19 BUY MARKEL CORP HOLDING CO 4 1019.0500 -4,086.19
                                        // STP PET
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("month", "day", "name", "name1", "shares", "price", "amount") //
                                                        .documentRange("currency", "year") //
                                                        .match("^(## )?(?<month>[A-Z][a-z]{2,3})\\.? (?<day>[\\d]{1,2}) BUY (?<name>.*) (?<shares>[\\.,\\d]+) (?<price>[\\.,\\d]+) \\-(?<amount>[\\.,\\d]+)$") //
                                                        .match("^(## )?(?<name1>.*)$") //
                                                        .assign((t, v) -> {
                                                            v.put("name", buildName(v));

                                                            t.setDate(buildDate(v));
                                                            t.setShares(asSharesOrNominal(v));
                                                            t.setCurrencyCode(v.get("currency"));
                                                            t.setAmount(asAmount(v.get("amount")));

                                                            if (isNorbertsGambit(v, SIDE_BUY, type.getCurrentContext()))
                                                                return;

                                                            v.getTransactionContext().putString(NORBERTS_GAMBIT_TRADE_SIDE, SIDE_BUY);

                                                            t.setSecurity(getOrCreateSecurity(v));

                                                            var grossValue = calculateGrossValue(v);
                                                            var fee = Money.of(v.get("currency"), t.getPortfolioTransaction().getAmount() - grossValue);
                                                            if (fee.isPositive())
                                                                checkAndSetFee(fee, t, type.getCurrentContext());
                                                        }),
                                        // @formatter:off
                                        // Aug. 19 SELL TRADE DESK INC (THE) -30 13.4100 536.47
                                        // CLASS A COMMON STOCK
                                        // WE ARE ACTING AS PRINCIPAL
                                        // STP PET
                                        // EXCHANGE RATE 1.36750000
                                        //
                                        // Aug. 28 SELL CROWDSTRIKE HLDGS INC CDR -4 68.9100 265.65
                                        // CIBC CDN DEPOSITARY RCPTS
                                        // (CAD HEDGED) REG S
                                        // STP PET
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("month", "day", "name", "name1", "shares", "price", "amount") //
                                                        .documentRange("currency", "year") //
                                                        .match("^(## )?(?<month>[A-Z][a-z]{2,3})\\.? (?<day>[\\d]{1,2}) SELL (?<name>.*) \\-(?<shares>[\\.,\\d]+) (?<price>[\\.,\\d]+) (?<amount>[\\.,\\d]+)$") //
                                                        .match("^(## )?(?<name1>.*)$") //
                                                        .assign((t, v) -> {
                                                            t.setType(PortfolioTransaction.Type.SELL);

                                                            v.put("name", buildName(v));

                                                            t.setDate(buildDate(v));
                                                            t.setShares(asSharesOrNominal(v));
                                                            t.setCurrencyCode(v.get("currency"));
                                                            t.setAmount(asAmount(v.get("amount")));

                                                            if (isNorbertsGambit(v, SIDE_SELL, type.getCurrentContext()))
                                                                return;

                                                            v.getTransactionContext().putString(NORBERTS_GAMBIT_TRADE_SIDE, SIDE_SELL);

                                                            t.setSecurity(getOrCreateSecurity(v));

                                                            var grossValue = calculateGrossValue(v);
                                                            var fee = Money.of(v.get("currency"), grossValue - t.getPortfolioTransaction().getAmount());
                                                            if (fee.isPositive())
                                                                checkAndSetFee(fee, t, type.getCurrentContext());
                                                        }),
                                        // @formatter:off
                                        // Dec. 19 REDEEMED BANK OF NOVA SCOTIA (THE) -81,500 81,500.00
                                        // ANNUAL INTEREST GIC
                                        // DUE 12/19/2023 INT 5.050%
                                        // 5.050 DUE 12/19/23
                                        // ISSUE REDEEMED FOR CASH
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("month", "day", "name", "name1", "shares", "amount") //
                                                        .documentRange("currency", "year") //
                                                        .match("^(## )?(?<month>[A-Z][a-z]{2,3})\\.? (?<day>[\\d]{1,2}) REDEEMED (?<name>.*) \\-(?<shares>[\\.,\\d]+) (?<amount>[\\.,\\d]+)$") //
                                                        .match("^(## )?(?<name1>.*)$") //
                                                        .assign((t, v) -> {
                                                            t.setType(PortfolioTransaction.Type.SELL);

                                                            v.put("name", buildName(v));

                                                            t.setDate(buildDate(v));
                                                            t.setSecurity(getOrCreateSecurity(v));
                                                            t.setShares(asSharesOrNominal(v));
                                                            t.setCurrencyCode(v.get("currency"));
                                                            t.setAmount(asAmount(v.get("amount")));
                                                        }),
                                        // @formatter:off
                                        // Mar. 20 PURCHASE CHORUS AVIATION INC 2 -13.90
                                        // VTG & VARIABLE VTG SHS
                                        // REINVEST @6.9549 03/18/19
                                        //
                                        // Mar. 29 PURCHASE BROOKFIELD INFRASTRUCTURE 1 -55.29
                                        // PARTNERS L P UNITS
                                        // REINV @ 55.2942 C$ 03/29/19
                                        //
                                        // Dec. 07 PURCHASE HAMILTON CDN FINANCIALS YLD 2 -26.96
                                        // MAXIMIZER ETF UNITS CL E
                                        // DPP-Divd Pur Plan
                                        // REINV @C$ 13.48 12/07/23
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("month", "day", "name", "name1", "shares", "amount") //
                                                        .documentRange("currency", "year") //
                                                        .match("^(## )?(?<month>[A-Z][a-z]{2,3})\\.? (?<day>[\\d]{1,2}) PURCHASE (?<name>.*) (?<shares>[\\.,\\d]+) \\-(?<amount>[\\.,\\d]+)$") //
                                                        .match("^(## )?(?<name1>.*)$") //
                                                        .match("^REINV(EST)? @[\\s]?(C\\$[\\s]?)?[\\.,\\d]+ .*$") //
                                                        .assign((t, v) -> {
                                                            v.put("name", buildName(v));

                                                            t.setDate(buildDate(v));
                                                            t.setSecurity(getOrCreateSecurity(v));
                                                            t.setShares(asShares(v.get("shares")));
                                                            t.setCurrencyCode(v.get("currency"));
                                                            t.setAmount(asAmount(v.get("amount")));
                                                        }))

                        .wrap((t, ctx) -> {
                            var name = ctx.getString(NORBERTS_GAMBIT);
                            if (name != null)
                                return new TransactionItem(toNorbertsGambitTransaction(t, name));

                            var item = new BuySellEntryItem(t);

                            // Remember purchases and sales, they can be one
                            // side of Norbert's gambit in another statement
                            var side = ctx.getString(NORBERTS_GAMBIT_TRADE_SIDE);
                            if (side != null)
                            {
                                var tx = t.getPortfolioTransaction();
                                openTrades.add(new NorbertsGambitLeg(tx.getCurrencyCode(), side, tx.getSecurity().getName(),
                                                tx.getShares(), item));
                            }

                            return item;
                        }));

        // @formatter:off
        // Mar. 14 RICHARDS PACKAGING INCOME 0.1100 16.50
        // Mar. 18 DIVIDEND CHORUS AVIATION INC 0.0400 15.20
        // @formatter:on
        var dividendBlock = new Block(activityBlocks("^(## )?[A-Z][a-z]{2,3}\\.? [\\d]{1,2} (?!(BUY|SELL|PURCHASE|REINVEST|CONVERT|DEPOSIT|RECEIVED|TRANSFER|EXCHANGE|REDEEMED|INTEREST|MERGER|CASH\\-LIEU) ).* [\\.\\d]+ [\\.,\\d]+$", //
                        "^REC [\\d]{2}\\/[\\d]{2}\\/[\\d]{2} PAY [\\d]{2}\\/[\\d]{2}\\/[\\d]{2}$"));
        type.addBlock(dividendBlock);
        dividendBlock.set(addNameContinuationSections(new Transaction<AccountTransaction>()

                        .subject(() -> new AccountTransaction(AccountTransaction.Type.DIVIDENDS)))

                        // @formatter:off
                        // Mar. 14 RICHARDS PACKAGING INCOME 0.1100 16.50
                        // FUND TRUST UTS
                        //
                        // Mar. 29 DIVIDEND UNION PACIFIC CORP 0.8800 44.00
                        // CASH DIV ON 50 SHS
                        // @formatter:on
                        .section("month", "day", "name", "name1", "amount") //
                        .documentRange("currency", "year") //
                        .match("^(## )?(?<month>[A-Z][a-z]{2,3})\\.? (?<day>[\\d]{1,2}) (DIVIDEND )?(?<name>.*) [\\.\\d]+ (?<amount>[\\.,\\d]+)$") //
                        .match("^(## )?(?<name1>.*)$") //
                        .assign((t, v) -> {
                            v.put("name", buildName(v));

                            t.setDateTime(buildDate(v));
                            t.setSecurity(getOrCreateSecurity(v));
                            t.setCurrencyCode(v.get("currency"));
                            t.setAmount(asAmount(v.get("amount")));
                        })

                        // @formatter:off
                        // DIST ON 150 SHS
                        // CASH DIV ON 380 SHS
                        // @formatter:on
                        .section("shares") //
                        .match("^(DIST|CASH DIV) ON (?<shares>[\\.,\\d]+) SHS$") //
                        .assign((t, v) -> t.setShares(asShares(v.get("shares"))))

                        // @formatter:off
                        // NON-RES TAX WITHHELD
                        // Amount Withheld -.28
                        // @formatter:on
                        .section("withHoldingTax").optional() //
                        .documentRange("currency") //
                        .match("^NON\\-RES TAX WITHHELD$") //
                        .match("^Amount Withheld \\-(?<withHoldingTax>[\\.,\\d]+)$") //
                        .assign((t, v) -> {
                            // The credit of the dividend is already the net amount
                            var tax = Money.of(v.get("currency"), asAmount(v.get("withHoldingTax")));
                            checkAndSetTax(tax, t, type.getCurrentContext());
                        })

                        .wrap(TransactionItem::new));

        // @formatter:off
        // Aug. 04 DEPOSIT BENE: 01 yjcz, AxOagM 50.00
        // Aug. 31 RECEIVED AS OF 08/31/2026 BENE: 01 20.00
        // @formatter:on
        var depositBlock = new Block(activityBlocks("^(## )?[A-Z][a-z]{2,3}\\.? [\\d]{1,2} (DEPOSIT|RECEIVED AS OF) .* [\\.,\\d]+$", null));
        type.addBlock(depositBlock);
        depositBlock.set(new Transaction<AccountTransaction>()

                        .subject(() -> new AccountTransaction(AccountTransaction.Type.DEPOSIT))

                        .section("month", "day", "amount") //
                        .documentRange("currency", "year") //
                        .match("^(## )?(?<month>[A-Z][a-z]{2,3})\\.? (?<day>[\\d]{1,2}) (DEPOSIT|RECEIVED AS OF) .* (?<amount>[\\.,\\d]+)$") //
                        .assign((t, v) -> {
                            t.setDateTime(buildDate(v));
                            t.setCurrencyCode(v.get("currency"));
                            t.setAmount(asAmount(v.get("amount")));
                        })

                        // @formatter:off
                        // RESP CONTRIBUTION
                        // GRANT RECEIVED FOR YEAR:2026
                        // conf#99634801 Scotia Online
                        // @formatter:on
                        .section("note").optional() //
                        .match("^(?<note>(RESP CONTRIBUTION|GRANT RECEIVED FOR YEAR:[\\d]{4}|conf#[\\w]+))( .*)?$") //
                        .assign((t, v) -> t.setNote(trim(v.get("note"))))

                        .wrap(TransactionItem::new));

        // @formatter:off
        // Jul. 09 WITHDRAW conf#30933370 Scotia Online -14,520.45
        // Jul. 09 FEE conf#30933370 Scotia Online -50.00
        // Jul. 09 HST conf#30933370 Scotia Online -6.50
        // Jul. 09 TAX conf#30933370 Scotia Online -6,223.05
        // @formatter:on
        var withdrawalBlock = new Block(activityBlocks("^(## )?[A-Z][a-z]{2,3}\\.? [\\d]{1,2} (WITHDRAW|FEE|HST|TAX) conf#[\\w]+ .* \\-[\\.,\\d]+$", null));
        type.addBlock(withdrawalBlock);
        withdrawalBlock.set(new Transaction<AccountTransaction>()

                        .subject(() -> new AccountTransaction(AccountTransaction.Type.REMOVAL))

                        // @formatter:off
                        // Jul. 09 WITHDRAW conf#30933370 Scotia Online -14,520.45
                        // WITHDRAWAL
                        //
                        // Jul. 09 FEE conf#30933370 Scotia Online -50.00
                        // FEE CHARGE
                        //
                        // Jul. 09 HST conf#30933370 Scotia Online -6.50
                        // HST# R104752415
                        //
                        // Jul. 09 TAX conf#30933370 Scotia Online -6,223.05
                        // FEDERAL TAX
                        // @formatter:on
                        .section("month", "day", "type", "note1", "amount", "note2") //
                        .documentRange("currency", "year") //
                        .match("^(## )?(?<month>[A-Z][a-z]{2,3})\\.? (?<day>[\\d]{1,2}) (?<type>(WITHDRAW|FEE|HST|TAX)) (?<note1>conf#[\\w]+) .* \\-(?<amount>[\\.,\\d]+)$") //
                        .match("^(?<note2>.*)$") //
                        .assign((t, v) -> {
                            // The fee and the sales tax on the fee are fees,
                            // the tax withheld on the withdrawal is income tax
                            if ("FEE".equals(v.get("type")) || "HST".equals(v.get("type")))
                                t.setType(AccountTransaction.Type.FEES);

                            t.setDateTime(buildDate(v));
                            t.setCurrencyCode(v.get("currency"));
                            t.setAmount(asAmount(v.get("amount")));
                            t.setNote(trim(v.get("note1")) + " | " + trim(v.get("note2")));
                        })

                        .wrap(TransactionItem::new));

        // @formatter:off
        // Jul. 03 EXCHANGE CROWDSTRIKE HOLDINGS INC 30
        // @formatter:on
        var splitBlock = new Block(activityBlocks("^(## )?[A-Z][a-z]{2,3}\\.? [\\d]{1,2} EXCHANGE .* [\\.,\\d]+$", //
                        "^STK SPLIT ON [\\.,\\d]+ SHS$"));
        type.addBlock(splitBlock);
        splitBlock.set(addNameContinuationSections(new Transaction<PortfolioTransaction>()

                        .subject(() -> new PortfolioTransaction(PortfolioTransaction.Type.DELIVERY_INBOUND)))

                        // @formatter:off
                        // Jul. 03 EXCHANGE CROWDSTRIKE HOLDINGS INC 30
                        // CLASS A COMMON STOCK
                        // STK SPLIT ON 10 SHS
                        // @formatter:on
                        .section("month", "day", "name", "name1", "shares") //
                        .documentRange("currency", "year") //
                        .match("^(## )?(?<month>[A-Z][a-z]{2,3})\\.? (?<day>[\\d]{1,2}) EXCHANGE (?<name>.*) (?<shares>[\\.,\\d]+)$") //
                        .match("^(## )?(?<name1>.*)$") //
                        .assign((t, v) -> {
                            v.put("name", buildName(v));

                            t.setDateTime(buildDate(v));
                            t.setSecurity(getOrCreateSecurity(v));
                            t.setShares(asShares(v.get("shares")));
                            t.setCurrencyCode(v.get("currency"));
                            t.setAmount(0L);

                            v.markAsFailure(Messages.MsgErrorTransactionSplitUnsupported);
                        })

                        .wrap(TransactionItem::new));

        // @formatter:off
        // Dec. 19 INTEREST BANK OF NOVA SCOTIA (THE) 4,115.75
        // @formatter:on
        var interestBlock = new Block(activityBlocks("^(## )?[A-Z][a-z]{2,3}\\.? [\\d]{1,2} INTEREST .* [\\.,\\d]+$", //
                        "^CPN INT ON [\\.,\\d]+ BND$"));
        type.addBlock(interestBlock);
        interestBlock.set(addMaturitySection(addNameContinuationSections(new Transaction<AccountTransaction>()

                        .subject(() -> new AccountTransaction(AccountTransaction.Type.DIVIDENDS))))

                        // @formatter:off
                        // Dec. 19 INTEREST BANK OF NOVA SCOTIA (THE) 4,115.75
                        // ANNUAL INTEREST GIC
                        // DUE 12/19/2023 INT 5.050%
                        // CPN INT ON 81500 BND
                        // @formatter:on
                        .section("month", "day", "name", "name1", "amount", "shares") //
                        .documentRange("currency", "year") //
                        .match("^(## )?(?<month>[A-Z][a-z]{2,3})\\.? (?<day>[\\d]{1,2}) INTEREST (?<name>.*) (?<amount>[\\.,\\d]+)$") //
                        .match("^(## )?(?<name1>.*)$") //
                        .match("^CPN INT ON (?<shares>[\\.,\\d]+) BND$") //
                        .assign((t, v) -> {
                            v.put("name", buildName(v));

                            t.setDateTime(buildDate(v));
                            t.setSecurity(getOrCreateSecurity(v));
                            t.setShares(asBondNominal(v.get("shares"), Locale.CANADA));
                            t.setCurrencyCode(v.get("currency"));
                            t.setAmount(asAmount(v.get("amount")));
                        })

                        .wrap(TransactionItem::new));

        // @formatter:off
        // Oct. 16 MERGER CORUS ENTERTAINMENT INC -277
        // @formatter:on
        var mergerBlock = new Block(activityBlocks("^(## )?[A-Z][a-z]{2,3}\\.? [\\d]{1,2} MERGER .* \\-[\\.,\\d]+$", //
                        "^STOCK MERGER.*$"));
        type.addBlock(mergerBlock);
        mergerBlock.set(addNameContinuationSections(new Transaction<PortfolioTransaction>()

                        .subject(() -> new PortfolioTransaction(PortfolioTransaction.Type.DELIVERY_OUTBOUND)))

                        // @formatter:off
                        // Oct. 16 MERGER CORUS ENTERTAINMENT INC -277
                        // CL-B NON-VOTING SHARES
                        // AS OF 10/16/26
                        // STOCK MERGER; 1:500
                        // @formatter:on
                        .section("month", "day", "name", "name1", "shares", "note") //
                        .documentRange("currency", "year") //
                        .match("^(## )?(?<month>[A-Z][a-z]{2,3})\\.? (?<day>[\\d]{1,2}) MERGER (?<name>.*) \\-(?<shares>[\\.,\\d]+)$") //
                        .match("^(## )?(?<name1>.*)$") //
                        .match("^(?<note>STOCK MERGER.*)$") //
                        .assign((t, v) -> {
                            v.put("name", buildName(v));

                            t.setDateTime(buildDate(v));
                            t.setSecurity(getOrCreateSecurity(v));
                            t.setShares(asShares(v.get("shares")));
                            t.setCurrencyCode(v.get("currency"));
                            t.setAmount(0L);
                            t.setNote(trim(v.get("note")));

                            // The merger and the cash in lieu of fractional
                            // shares have to be booked manually
                            v.markAsFailure(Messages.MsgErrorTransactionTypeNotSupportedOrRequired);
                        })

                        .wrap(TransactionItem::new));

        // @formatter:off
        // Oct. 30 CASH-LIEU CORUS ENTMT HLDGS INC 0.60
        // @formatter:on
        var cashInLieuBlock = new Block(activityBlocks("^(## )?[A-Z][a-z]{2,3}\\.? [\\d]{1,2} CASH\\-LIEU .* [\\.,\\d]+$", //
                        "^CASH IN LIEU .*$"));
        type.addBlock(cashInLieuBlock);
        cashInLieuBlock.set(new Transaction<AccountTransaction>()

                        .subject(() -> new AccountTransaction(AccountTransaction.Type.DEPOSIT))

                        // @formatter:off
                        // Oct. 30 CASH-LIEU CORUS ENTMT HLDGS INC 0.60
                        // COMBINED VTG & VAR VTG COM SHS
                        // CASH IN LIEU OF FRAC SHARES
                        // @formatter:on
                        .section("month", "day", "amount", "note") //
                        .documentRange("currency", "year") //
                        .match("^(## )?(?<month>[A-Z][a-z]{2,3})\\.? (?<day>[\\d]{1,2}) CASH\\-LIEU .* (?<amount>[\\.,\\d]+)$") //
                        .match("^(?<note>CASH IN LIEU .*)$") //
                        .assign((t, v) -> {
                            t.setDateTime(buildDate(v));
                            t.setCurrencyCode(v.get("currency"));
                            t.setAmount(asAmount(v.get("amount")));
                            t.setNote(trim(v.get("note")));

                            v.markAsFailure(Messages.MsgErrorTransactionTypeNotSupportedOrRequired);
                        })

                        .wrap(TransactionItem::new));

        // @formatter:off
        // Mar. 15 CONVERT conf#34Q7K Scotia Online -13,505.00
        // Mar. 15 CONVERT conf#34Q7K Scotia Online 10,000.00
        // @formatter:on
        var depositRemovalBlock = new Block("^(## )?[A-Z][a-z]{2,3}\\.? [\\d]{1,2} CONVERT .* (\\-)?[\\.,\\d]+$");
        type.addBlock(depositRemovalBlock);
        depositRemovalBlock.set(new Transaction<AccountTransaction>()

                        .subject(() -> new AccountTransaction(AccountTransaction.Type.DEPOSIT))

                        .section("month", "day", "type", "amount") //
                        .documentRange("currency", "year") //
                        .match("^(## )?(?<month>[A-Z][a-z]{2,3})\\.? (?<day>[\\d]{1,2}) CONVERT .*(?<type>[\\s](\\-)?)(?<amount>[\\.,\\d]+)$") //
                        .assign((t, v) -> {
                            // Is type --> "-" change from DEPOSIT to REMOVAL
                            if ("-".equals(trim(v.get("type"))))
                                t.setType(AccountTransaction.Type.REMOVAL);

                            t.setDateTime(buildDate(v));
                            t.setCurrencyCode(v.get("currency"));
                            t.setAmount(asAmount(v.get("amount")));
                        })

                        // @formatter:off
                        // Mar. 15 CONVERT conf#34Q7K Scotia Online -13,505.00
                        // BROKERAGE C$ - U$ @ 1.3505
                        // @formatter:on
                        .section("note1", "note2").optional() //
                        .match("^(## )?[A-Z][a-z]{2,3}\\.? [\\d]{1,2} CONVERT (?<note1>conf#[\\w]+) .*$") //
                        .match("^BROKERAGE (?<note2>.* @ [\\.,\\d]+)$") //
                        .assign((t, v) -> t.setNote(trim(v.get("note1")) + " | " + trim(v.get("note2"))))

                        .wrap(TransactionItem::new));

        // After all activities of the statement are parsed: remember the
        // transfers of Norbert's gambit without counterpart in the statement
        var openTransfersBlock = new Block();
        type.addBlock(openTransfersBlock);
        openTransfersBlock.set(new Transaction<DocumentContext>()

                        .subject(type::getCurrentContext)

                        .section() //
                        .match("^.*$") //
                        .assign((t, v) -> addOpenNorbertsGambitTransfers(t))

                        .wrap(t -> null));
    }

    /**
     * Splits the statement into activities. An activity starts with a line
     * matching the given pattern and ends before the next activity line or
     * the closing cash balance. If a pattern for a required line is given,
     * activities without such a line are ignored.
     */
    private static SplittingStrategy activityBlocks(String startsWith, String requiredLine)
    {
        var startPattern = Pattern.compile(startsWith);
        var requiredPattern = requiredLine != null ? Pattern.compile(requiredLine) : null;

        return lines -> {
            var spans = new ArrayList<LineSpan>();

            for (var ii = 0; ii < lines.length; ii++)
            {
                if (!startPattern.matcher(lines[ii]).matches())
                    continue;

                var endLine = ii;
                var hasRequiredLine = requiredPattern == null;

                while (endLine + 1 < lines.length && !ACTIVITY_LINE.matcher(lines[endLine + 1]).matches()
                                && !CLOSING_LINE.matcher(lines[endLine + 1]).matches())
                {
                    endLine++;

                    if (!hasRequiredLine && requiredPattern.matcher(lines[endLine]).matches())
                        hasRequiredLine = true;
                }

                if (hasRequiredLine)
                    spans.add(new LineSpan(ii, endLine));
            }

            return spans;
        };
    }

    /**
     * Guaranteed investment certificates (GIC) show the maturity and the
     * interest rate. They are kept in the transaction context in the form of
     * the holdings, because the purchase, the redemption and the interest
     * booking write them differently.
     */
    private static <T> Transaction<T> addMaturitySection(Transaction<T> transaction)
    {
        return transaction

                        // @formatter:off
                        // DUE 12/19/2023 05.050% DEC 19
                        // DUE 12/19/2023 INT 5.050%
                        // @formatter:on
                        .section("maturity", "rate").optional() //
                        .match("^DUE (?<maturity>[\\d]{2}\\/[\\d]{2}\\/[\\d]{4}) (INT )?0?(?<rate>[\\d]+\\.[\\d]+)%.*$") //
                        .assign((t, v) -> v.getTransactionContext().putString(MATURITY,
                                        "DUE " + v.get("maturity") + " " + v.get("rate") + "%"));
    }

    /**
     * GIC are quoted in percent, the quantity is the nominal value.
     */
    private long asSharesOrNominal(ParsedData v)
    {
        if (v.getTransactionContext().getString(MATURITY) != null)
            return asBondNominal(v.get("shares"), Locale.CANADA);

        return asShares(v.get("shares"));
    }

    /**
     * The commission is not shown in the statement. The gross value is
     * quantity times price, converted with the exchange rate of the trade if
     * the security is traded in a foreign currency.
     */
    private long calculateGrossValue(ParsedData v)
    {
        var grossValue = asBigDecimal(v.get("price")).multiply(asBigDecimal(v.get("shares")));

        // GIC are quoted in percent
        if (v.getTransactionContext().getString(MATURITY) != null)
            grossValue = grossValue.divide(BigDecimal.valueOf(100));

        var exchangeRate = v.getTransactionContext().getString(EXCHANGE_RATE);
        if (exchangeRate != null)
            grossValue = grossValue.multiply(asExchangeRate(exchangeRate));

        return grossValue.setScale(2, RoundingMode.HALF_UP) //
                        .multiply(BigDecimal.valueOf(Values.Amount.factor())) //
                        .longValue();
    }

    /**
     * The security name can be continued in up to three lines after the
     * activity line. The first one is read by each transaction itself, the
     * second and third one are kept in the transaction context.
     * <p/>
     * If an activity continues on the next page, the line after the activity
     * is the page footer. The continuation of the security name then follows
     * the column header of the next page.
     */
    private static <T> Transaction<T> addNameContinuationSections(Transaction<T> transaction)
    {
        return transaction

                        // @formatter:off
                        // Jul. 13 BUY KINIKSA PHARMACEUTICALS 16 63.4059 -1,024.48
                        // INTERNATIONAL PLC CLASS A
                        // ORDINARY SHARES
                        // @formatter:on
                        .section("name2").optional() //
                        .match(ACTIVITY_LINE.pattern()) //
                        .match("^.*$") //
                        .match("^(?<name2>.*)$") //
                        .assign((t, v) -> v.getTransactionContext().putString(NAME2, v.get("name2")))

                        .section("name3").optional() //
                        .match(ACTIVITY_LINE.pattern()) //
                        .match("^.*$") //
                        .match("^.*$") //
                        .match("^(?<name3>.*)$") //
                        .assign((t, v) -> v.getTransactionContext().putString(NAME3, v.get("name3")))

                        // @formatter:off
                        // Date Activity Description Quantity Price Credit/Debit(-)
                        // -
                        // CLASS A COMMON STOCK
                        // @formatter:on
                        .section("nameAfterPageBreak").optional() //
                        .match("^Date Activity Description Quantity Price Credit\\/Debit\\(\\-\\)$") //
                        .match("^\\-$") //
                        .match("^(?<nameAfterPageBreak>.*)$") //
                        .assign((t, v) -> v.getTransactionContext().putString(NAME_AFTER_PAGE_BREAK, v.get("nameAfterPageBreak")));
    }

    /**
     * The transfer and the trades of the ETF can be on different dates,
     * therefore the date is not part of the key.
     */
    private static String buildNorbertsGambitKey(String kind, String currency, String side, String name, long shares)
    {
        return String.join("|", NORBERTS_GAMBIT, kind, currency, side, name, String.valueOf(shares));
    }

    private static int getCount(DocumentContext context, String key)
    {
        var count = context.get(key);
        return count != null ? Integer.parseInt(count) : 0;
    }

    private void countNorbertsGambit(DocumentContext context, String kind, String side, ParsedData v)
    {
        v.put("name", buildName(v));

        var key = buildNorbertsGambitKey(kind, v.get("currency"), side, v.get("name"), asShares(v.get("shares")));
        context.put(key, String.valueOf(getCount(context, key) + 1));
    }

    /**
     * Checks if the purchase or sale is one side of Norbert's gambit. Both
     * sides must be in the statement: in this currency section the trade and
     * its transfer, in another currency section the opposite trade and its
     * transfer, with the same security name and quantity. Each pair is used
     * once.
     */
    private boolean isNorbertsGambit(ParsedData v, String side, DocumentContext context)
    {
        var currency = v.get("currency");
        var name = v.get("name");
        var shares = asShares(v.get("shares"));
        var otherSide = SIDE_BUY.equals(side) ? SIDE_SELL : SIDE_BUY;

        var thisSection = Math.min(
                        getCount(context, buildNorbertsGambitKey(NORBERTS_GAMBIT_TRANSFER, currency, side, name, shares)),
                        getCount(context, buildNorbertsGambitKey(NORBERTS_GAMBIT_TRADE, currency, side, name, shares)));

        var otherSection = 0;
        var transferPrefix = NORBERTS_GAMBIT + "|" + NORBERTS_GAMBIT_TRANSFER + "|";
        for (var key : context.keySet())
        {
            if (!key.startsWith(transferPrefix))
                continue;

            var otherCurrency = key.substring(transferPrefix.length()).split("\\|")[0];
            if (otherCurrency.equals(currency))
                continue;

            otherSection = Math.max(otherSection, Math.min(
                            getCount(context, buildNorbertsGambitKey(NORBERTS_GAMBIT_TRANSFER, otherCurrency, otherSide, name, shares)),
                            getCount(context, buildNorbertsGambitKey(NORBERTS_GAMBIT_TRADE, otherCurrency, otherSide, name, shares))));
        }

        var usedKey = buildNorbertsGambitKey(NORBERTS_GAMBIT_USED, currency, side, name, shares);
        var used = getCount(context, usedKey);
        if (used >= Math.min(thisSection, otherSection))
            return false;

        context.put(usedKey, String.valueOf(used + 1));
        v.getTransactionContext().putString(NORBERTS_GAMBIT, name);
        return true;
    }

    private static AccountTransaction toNorbertsGambitTransaction(BuySellEntry entry, String name)
    {
        // Norbert's gambit: the purchase is a removal and the sale a deposit
        var tx = entry.getPortfolioTransaction();
        var accountTransaction = new AccountTransaction(tx.getType() == PortfolioTransaction.Type.BUY
                        ? AccountTransaction.Type.REMOVAL
                        : AccountTransaction.Type.DEPOSIT);
        accountTransaction.setDateTime(tx.getDateTime());
        accountTransaction.setCurrencyCode(tx.getCurrencyCode());
        accountTransaction.setAmount(tx.getAmount());
        accountTransaction.setNote("Norbert's gambit: " + name);

        // In postProcessing, the source of the file is already set on the
        // trade and must be kept
        accountTransaction.setSource(tx.getSource());
        return accountTransaction;
    }

    private void addOpenNorbertsGambitTransfers(DocumentContext context)
    {
        var transferPrefix = NORBERTS_GAMBIT + "|" + NORBERTS_GAMBIT_TRANSFER + "|";
        for (var key : new ArrayList<>(context.keySet()))
        {
            if (!key.startsWith(transferPrefix))
                continue;

            // currency|side|name|shares, the name can not contain a "|"
            var parts = key.substring(transferPrefix.length()).split("\\|");
            var currency = parts[0];
            var side = parts[1];
            var shares = Long.parseLong(parts[parts.length - 1]);
            var name = String.join("|", Arrays.copyOfRange(parts, 2, parts.length - 1));

            var open = getCount(context, key) - getCount(context,
                            buildNorbertsGambitKey(NORBERTS_GAMBIT_USED, currency, side, name, shares));

            for (var ii = 0; ii < open; ii++)
                openTransfers.add(new NorbertsGambitLeg(currency, side, name, shares, null));
        }
    }

    /**
     * Matches the sides of Norbert's gambit over all statements imported
     * together. A purchase and a sale with transfers in two different
     * currency sections are converted into removal and deposit. A purchase or
     * sale with a transfer but without counterpart gets a note.
     */
    @Override
    public void postProcessing(List<Item> items)
    {
        try
        {
            // trades with a transfer of their side in the same currency
            var buys = new ArrayList<NorbertsGambitLeg>();
            var sells = new ArrayList<NorbertsGambitLeg>();

            var transfers = new ArrayList<>(openTransfers);
            for (var trade : openTrades)
            {
                var transfer = transfers.stream().filter(trade::matches).findFirst();
                if (transfer.isEmpty())
                    continue;

                transfers.remove(transfer.get());
                (SIDE_BUY.equals(trade.side()) ? buys : sells).add(trade);
            }

            for (var buy : buys)
            {
                var sell = sells.stream() //
                                .filter(s -> !s.currency().equals(buy.currency()) && s.name().equals(buy.name())
                                                && s.shares() == buy.shares())
                                .findFirst();

                if (sell.isEmpty())
                    continue;

                sells.remove(sell.get());
                replaceByNorbertsGambitTransaction(items, buy);
                replaceByNorbertsGambitTransaction(items, sell.get());
            }

            // sides with a transfer but without counterpart
            for (var leg : buys)
                addNoteWithoutCounterpart(items, leg);
            for (var leg : sells)
                addNoteWithoutCounterpart(items, leg);
        }
        finally
        {
            openTransfers.clear();
            openTrades.clear();
        }
    }

    private static void replaceByNorbertsGambitTransaction(List<Item> items, NorbertsGambitLeg leg)
    {
        var index = items.indexOf(leg.item());
        if (index < 0)
            return;

        var entry = (BuySellEntry) leg.item().getSubject();
        items.set(index, new TransactionItem(toNorbertsGambitTransaction(entry, leg.name())));
    }

    private static void addNoteWithoutCounterpart(List<Item> items, NorbertsGambitLeg leg)
    {
        if (!items.contains(leg.item()))
            return;

        var entry = (BuySellEntry) leg.item().getSubject();
        if (entry.getPortfolioTransaction().getNote() == null)
            entry.setNote(NORBERTS_GAMBIT_NOTE_WITHOUT_COUNTERPART);
    }

    private String buildName(ParsedData v)
    {
        var context = v.getTransactionContext();
        var name = new StringBuilder(trim(v.get("name")));

        var continuation = new ArrayList<String>();
        continuation.add(v.get("name1"));
        continuation.add(context.getString(NAME2));
        continuation.add(context.getString(NAME3));

        for (var line : continuation)
        {
            var text = line != null ? trim(line) : "";

            // The name continues after the column header of the next page
            if (PAGE_LINE.matcher(text).matches())
            {
                var nameAfterPageBreak = context.getString(NAME_AFTER_PAGE_BREAK);
                text = nameAfterPageBreak != null ? trim(nameAfterPageBreak) : "";

                if (!text.isEmpty() && !NO_NAME_CONTINUATION.matcher(text).matches())
                    name.append(" ").append(text);
                break;
            }

            if (text.isEmpty() || NO_NAME_CONTINUATION.matcher(text).matches())
                break;

            name.append(" ").append(text);
        }

        var maturity = context.getString(MATURITY);
        if (maturity != null)
            name.append(" ").append(maturity);

        return name.toString();
    }

    private LocalDateTime buildDate(Map<String, String> v)
    {
        // @formatter:off
        // Formatting: Mar. 14 | June 14 | Sept. 14 --> Mar 14, 2019
        // @formatter:on
        return asDate(v.get("month").substring(0, 3) + " " + v.get("day") + ", " + v.get("year"), Locale.US);
    }

    @Override
    protected long asAmount(String value)
    {
        return ExtractorUtils.convertToNumberLong(value, Values.Amount, "en", "CA");
    }

    @Override
    protected long asShares(String value)
    {
        return ExtractorUtils.convertToNumberLong(value, Values.Share, "en", "CA");
    }

    @Override
    protected BigDecimal asBigDecimal(String value)
    {
        return ExtractorUtils.convertToNumberBigDecimal(value, Values.Share, "en", "CA");
    }
}
