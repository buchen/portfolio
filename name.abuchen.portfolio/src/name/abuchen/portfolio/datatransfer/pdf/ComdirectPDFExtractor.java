package name.abuchen.portfolio.datatransfer.pdf;

import static name.abuchen.portfolio.datatransfer.ExtractorUtils.checkAndSetGrossUnit;
import static name.abuchen.portfolio.util.TextUtil.concatenate;
import static name.abuchen.portfolio.util.TextUtil.replaceMultipleBlanks;
import static name.abuchen.portfolio.util.TextUtil.replaceSingleBlank;
import static name.abuchen.portfolio.util.TextUtil.stripBlanks;
import static name.abuchen.portfolio.util.TextUtil.trim;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.datatransfer.ExtrExchangeRate;
import name.abuchen.portfolio.datatransfer.ExtractorUtils;
import name.abuchen.portfolio.datatransfer.pdf.PDFParser.Block;
import name.abuchen.portfolio.datatransfer.pdf.PDFParser.DocumentType;
import name.abuchen.portfolio.datatransfer.pdf.PDFParser.Transaction;
import name.abuchen.portfolio.model.AccountTransaction;
import name.abuchen.portfolio.model.BuySellEntry;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.model.Transaction.Unit;
import name.abuchen.portfolio.money.Money;
import name.abuchen.portfolio.money.Values;
import name.abuchen.portfolio.util.Pair;
import name.abuchen.portfolio.util.TextUtil;

/**
 * @formatter:off
 * @implNote ComDirect provides two documents for the transaction.
 *           The security transaction and the taxes treatment.
 *           Both documents are provided as one PDF or as two PDFs.
 *
 *           The security transaction includes the fees, but not the correct taxes
 *           and the taxes treatment includes all taxes (including withholding tax),
 *           but not all fees.
 *
 *           Therefore, we use the documents based on their function and merge both documents, if possible, as one transaction.
 *           {@code
 *              matchTransactionPair(List<Item> transactionList,List<Item> taxesTreatmentList)
 *           }
 *
 *           The separate taxes treatment does only contain taxes in the account currency.
 *           However, if the security currency differs, we need to provide the currency conversion.
 *           {@code
 *              applyMissingCurrencyConversionBetweenTaxesAndPurchaseSale(Collection<TransactionTaxesPair> purchaseSaleTaxPairs)
 *           }
 *
 *           Always import the securities transaction and the taxes treatment for a correct transaction.
 *           Due to rounding differences, the correct gross amount is not always shown in the securities transaction.
 *
 *           In postProcessing, we always finally delete the taxes treatment.
 * @formatter:on
 */

@SuppressWarnings("nls")
public class ComdirectPDFExtractor extends AbstractPDFExtractor
{
    private static record TransactionTaxesPair(Item transaction, Item tax)
    {
    }

    private static final String ATTRIBUTE_GROSS_TAXES_TREATMENT = "gross_taxes_treatment";
    private static final String ATTRIBUTE_GROSS_TAX_BASE_BEFORE_LOST_OFFSET = "gross_tax_base_before_lost_offset";

    public ComdirectPDFExtractor(Client client)
    {
        super(client);

        addBankIdentifier("comdirect");

        addBuySellTransaction();
        addSellWithNegativeAmountTransaction();
        addRedemptionTransaction();
        addDividendTransaction();
        addDepositoryFeeTransaction();
        addTaxesTreatmentTransaction();
        addFinancialReport();
    }

    @Override
    public String getLabel()
    {
        return "Comdirect Bank AG";
    }

    private void addBuySellTransaction()
    {
        final var type = new DocumentType("(Wertpapierkauf" //
                        + "|Wertpapierverkauf" //
                        + "|Verkauf .* B.rsenplatz" //
                        + "|Wertpapierumtausch)");
        this.addDocumentTyp(type);

        var pdfTransaction = new Transaction<BuySellEntry>();

        var firstRelevantLine = new Block("^(?!Steuerliche Behandlung:).*" //
                        + "(Wertpapierkauf" //
                        + "|Wertpapierverkauf" //
                        + "|Wertpapierumtausch" //
                        + "|Sie folgendes Gesch.ft ausgef.hrt).*$");
        type.addBlock(firstRelevantLine);
        firstRelevantLine.set(pdfTransaction);

        pdfTransaction //

                        .subject(() -> new BuySellEntry(PortfolioTransaction.Type.BUY))

                        // Is type --> "Wertpapierverkauf" change from BUY to SELL
                        .section().optional() //
                        .match("^.*(Wertpapierverkauf|Verkauf .*B.rsenplatz).*$") //
                        .assign((t, v) -> t.setType(PortfolioTransaction.Type.SELL))

                        .oneOf( //
                                        // @formatter:off
                                        // Wertpapier-Bezeichnung                                               WPKNR/ISIN
                                        // ARERO   Der Weltfonds - ESG                                              DWS26Y
                                        // Inhaber-Anteile LC o.N.                                            LU2114851830
                                        //                           Kurswert                    : EUR              999,90
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("name", "wkn", "nameContinued", "isin", "currency") //
                                                        .prepareLine(TextUtil::trim) //
                                                        .find("Wertpapier\\-Bezeichnung .*") //
                                                        .match("^(?<name>.*)\\s+(?<wkn>[A-Z0-9]{6}).*$") //
                                                        .match("^(?<nameContinued>.*)\\s+(?<isin>[A-Z]{2}[A-Z0-9]{9}[0-9])$") //
                                                        .match("^.*Kurswert\\s+:\\s+(?<currency>[A-Z]{3})\\s+[\\.,\\d]+.*$") //
                                                        .assign((t, v) -> {
                                                            v.put("name", trim(replaceMultipleBlanks(v.get("name"))));
                                                            v.put("nameContinued", trim(replaceMultipleBlanks(v.get("nameContinued"))));

                                                            t.setSecurity(getOrCreateSecurity(v));
                                                        }),
                                        // @formatter:off
                                        // Wertpapier-Bezeichnung                                               WPKNR/ISIN
                                        // Medtronic PLC                                                            A14M2J
                                        // Registered Shares DL -,0001                                        IE00BTN1Y115
                                        //  Summe        St.  20                 EUR  71,00        EUR            1.420,00
                                        //
                                        // Wertpapier-Bezeichnung WPKNR/ISIN
                                        // Vanguard S&P 500 UCITS ETF A1JX53
                                        // Registered Shares USD Dis.oN IE00B3XXRP09
                                        // Summe St. 120 EUR 124,345 EUR 14.921,40
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("name", "wkn", "nameContinued", "isin", "currency") //
                                                        .prepareLine(TextUtil::trim) //
                                                        .find("Wertpapier\\-Bezeichnung .*") //
                                                        .match("^(?<name>.*)\\s+(?<wkn>[A-Z0-9]{6}).*$") //
                                                        .match("^(?<nameContinued>.*)\\s+(?<isin>[A-Z]{2}[A-Z0-9]{9}[0-9])$") //
                                                        .match("^[\\s]*Summe[\\s]{1,}St\\.[\\s]{1,}[\\.,\\d]+[\\s]{1,}(?<currency>[A-Z]{3}).*$") //
                                                        .assign((t, v) -> {
                                                            v.put("name", trim(replaceMultipleBlanks(v.get("name"))));
                                                            v.put("nameContinued", trim(replaceMultipleBlanks(v.get("nameContinued"))));

                                                            t.setSecurity(getOrCreateSecurity(v));
                                                        }),
                                        // @formatter:off
                                        // Wertpapier-Bezeichnung                                               WPKNR/ISIN
                                        // LVMH Moët Henn. L. Vuitton SA                                            853292
                                        // Actions Port. (C.R.) EO 0,3                                        FR0000121014
                                        //               St.  100                EUR  86,00
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("name", "wkn", "nameContinued", "isin", "currency") //
                                                        .prepareLine(TextUtil::trim) //
                                                        .find("Wertpapier\\-Bezeichnung .*") //
                                                        .match("^(?<name>.*)\\s+(?<wkn>[A-Z0-9]{6}).*$") //
                                                        .match("^(?<nameContinued>.*)\\s+(?<isin>[A-Z]{2}[A-Z0-9]{9}[0-9])$") //
                                                        .match("^\\s*St\\.\\s+[\\.,\\d]+\\s+(?<currency>[A-Z]{3}).*$") //
                                                        .assign((t, v) -> {
                                                            v.put("name", trim(replaceMultipleBlanks(v.get("name"))));
                                                            v.put("nameContinued", trim(replaceMultipleBlanks(v.get("nameContinued"))));

                                                            t.setSecurity(getOrCreateSecurity(v));
                                                        }),
                                        // @formatter:off
                                        // zum Kurs von : EUR  33,47
                                        //                           Wertpapierbezeichnung          WPK-Nr.
                                        // St. 16                    iShares PLC-MSCI Wo.UC.ETF DIS A0HGV0
                                        //                           Registered Shares o.N.         IE00B0M62Q58
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("currency", "name", "wkn", "nameContinued", "isin") //
                                                        .prepareLine(TextUtil::trim) //
                                                        .match("^zum Kurs von : (?<currency>[A-Z]{3})[\\s]{1,}[\\.,\\d]+.*$") //
                                                        .find("\\s*Wertpapierbezeichnung .* WPK\\-Nr\\..*") //
                                                        .match("^St\\. [\\.,\\d]+ (?<name>.*) (?<wkn>[A-Z0-9]{6}).*$") //
                                                        .match("^(?<nameContinued>.*)\\s+(?<isin>[A-Z]{2}[A-Z0-9]{9}[0-9])$") //
                                                        .assign((t, v) -> t.setSecurity(getOrCreateSecurity(v))))

                        .oneOf( //
                                        // @formatter:off
                                        // St.  8,544                EUR  117,03
                                        //               St.  100                EUR  86,00
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("shares") //
                                                        .match("^[\\s]*St\\.[\\s]{1,}(?<shares>[\\.,\\d]+)[\\s]{1,}[A-Z]{3}[\\s]{1,}[\\.,\\d]+.*$") //
                                                        .assign((t, v) -> t.setShares(asShares(v.get("shares")))),
                                        // @formatter:off
                                        //  Summe        St.  20                 EUR  71,00        EUR            1.420,00
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("shares") //
                                                        .match("^[\\s]*Summe[\\s]{1,}St\\.[\\s]{1,}(?<shares>[\\.,\\d]+)[\\s]{1,}[A-Z]{3}.*$") //
                                                        .assign((t, v) -> t.setShares(asShares(v.get("shares")))),
                                        // @formatter:off
                                        // St. 16                    iShares PLC-MSCI Wo.UC.ETF DIS A0HGV0
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("shares") //
                                                        .match("^St\\. (?<shares>[\\.,\\d]+) .* [A-Z0-9]{6}.*$") //
                                                        .assign((t, v) -> t.setShares(asShares(v.get("shares")))),
                                        // @formatter:off
                                        // EUR  1.000                100%
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("shares") //
                                                        .match("^[A-Z]{3}[\\s]{1,}(?<shares>[\\.,\\d]+)[\\s]{1,}[\\.,\\d]+%.*$") //
                                                        .assign((t, v) -> {
                                                            // @formatter:off
                                                            // Percentage quotation, workaround for bonds
                                                            // @formatter:on
                                                            var shares = asBigDecimal(v.get("shares"));
                                                            t.setShares(Values.Share.factorize(shares.doubleValue() / 100));
                                                        }))

                        // @formatter:off
                        // Handelszeit       : 20:06 Uhr (MEZ/MESZ)
                        // @formatter:on
                        .section("time").optional() //
                        .match("^Handelszeit[\\s]{1,}: (?<time>[\\d]{2}:[\\d]{2}).*$") //
                        .assign((t, v) -> type.getCurrentContext().put("time", v.get("time")))

                        // @formatter:off
                        // Geschäftstag      : 02.01.2023        Ausführung          comdirect
                        // @formatter:on
                        .section("date") //
                        .match("^Gesch.ftstag[\\s]{1,}: (?<date>[\\d]{2}\\.[\\d]{2}\\.[\\d]{4}).*$") //
                        .assign((t, v) -> {
                            if (type.getCurrentContext().get("time") != null)
                                t.setDate(asDate(v.get("date"), type.getCurrentContext().get("time")));
                            else
                                t.setDate(asDate(v.get("date")));
                        })

                        // @formatter:off
                        // If the type of transaction is "SELL" and the amount negative, then the gross amount set.
                        // Fees are processed in a separate transaction.
                        //
                        //                           Kurswert                    : EUR                3,54
                        // IBAN                                  Valuta         Zu Ihren Lasten vor Steuern
                        // XXXX XXXX XXXX XXXX XXXX XX   EUR     27.08.2020        EUR                8,86-
                        // @formatter:on
                        .section("negative").optional() //
                        .find(".* Zu Ihren Lasten.*") //
                        .match("^.*[\\d]{2}\\.[\\d]{2}\\.[\\d]{4} [\\s]{2,}[A-Z]{3}[\\s]{1,}[\\.,\\d]+(?<negative>\\-).*$") //
                        .assign((t, v) -> {
                            if (t.getPortfolioTransaction().getType().isLiquidation())
                                type.getCurrentContext().putBoolean("negative", true);
                        })

                        .oneOf( //
                                        // @formatter:off
                                        // zum Kurs von : EUR  33,47
                                        // St. 16                    iShares PLC-MSCI Wo.UC.ETF DIS A0HGV0
                                        // wird über IBAN DE36 6026 6370 0968 8056 79  ( EUR ) gebucht.
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("currencyPerShare", "amountPerShare", "shares", "currency") //
                                                        .match("^zum Kurs von : (?<currencyPerShare>[A-Z]{3})[\\s]{1,}(?<amountPerShare>[\\.,\\d]+).*$") //
                                                        .match("^St\\. (?<shares>[\\.,\\d]+) .* [A-Z0-9]{6}.*$") //
                                                        .match("^wird .ber .* \\( (?<currency>[A-Z]{3}) \\) gebucht\\..*$") //
                                                        .assign((t, v) -> {
                                                            var amountPerShare = Money.of(asCurrencyCode(v.get("currencyPerShare")), asAmount(v.get("amountPerShare")));
                                                            var shares = asBigDecimal(v.get("shares"));

                                                            var amount = Money.of(asCurrencyCode(v.get("currency")), //
                                                                            BigDecimal.valueOf(amountPerShare.getAmount()) //
                                                                                            .multiply(shares, Values.MC) //
                                                                                            .setScale(0, RoundingMode.HALF_UP).longValue());

                                                            t.setMonetaryAmount(amount);
                                                        }),
                                        // @formatter:off
                                        // IBAN                                  Valuta         Zu Ihren Lasten vor Steuern
                                        // DE02 0588 9054 7570 3258 87   EUR     04.01.2023        EUR              999,90
                                        //
                                        // IBAN                                  Valuta        Zu Ihren Gunsten vor Steuern
                                        // DE36 4148 7227 3022 3056 95   EUR     10.02.2020        EUR              616,18
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("currency", "amount") //
                                                        .find(".*Zu Ihren (Lasten|Gunsten).*") //
                                                        .match("^.*[\\d]{2}\\.[\\d]{2}\\.[\\d]{4}[\\s]{1,}(?<currency>[A-Z]{3})[\\s]{1,}(?<amount>[\\.,\\d]+)[\\s]*$") //
                                                        .assign((t, v) -> {
                                                            t.setAmount(asAmount(v.get("amount")));
                                                            t.setCurrencyCode(asCurrencyCode(v.get("currency")));
                                                        }),
                                        section -> section //
                                                        .attributes("termCurrency", "fxGross", "exchangeRate", "baseCurrency") //
                                                        .match("^.*Kurswert[\\s]{1,}: (?<termCurrency>[A-Z]{3})[\\s]{1,}(?<fxGross>[\\.,\\d]+).*$") //
                                                        .match("^.*Umrechnung zum Devisenkurs (?<exchangeRate>[\\.,\\d]+)[\\s]{1,}: (?<baseCurrency>[A-Z]{3})[\\s]{1,}[\\.,\\d]+.*$") //
                                                        .find(".*Zu Ihren Lasten.*") //
                                                        .match("^.*[\\d]{2}\\.[\\d]{2}\\.[\\d]{4}[\\s]{1,}[A-Z]{3}[\\s]{1,}[\\.,\\d]+\\-.*$") //
                                                        .assign((t, v) -> {
                                                            var rate = asExchangeRate(v);
                                                            type.getCurrentContext().putType(rate);

                                                            var fxGross = Money.of(rate.getTermCurrency(), asAmount(v.get("fxGross")));
                                                            var gross = rate.convert(rate.getBaseCurrency(), fxGross);

                                                            t.setMonetaryAmount(gross);

                                                            checkAndSetGrossUnit(t.getPortfolioTransaction().getMonetaryAmount(), fxGross, t, type.getCurrentContext());
                                                        }),
                                        // @formatter:off
                                        //                          Kurswert                    : USD                2,90
                                        //        Umrechn. zum Dev. kurs 1,222500 vom 16.12.2020 : EUR                5,73-
                                        // IBAN                                  Valuta         Zu Ihren Lasten vor Steuern
                                        //                XXXX XXXX XXXX XXXX XXXX XX   EUR     27.08.2020        EUR                8,23-
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("termCurrency", "fxGross", "exchangeRate", "baseCurrency") //
                                                        .match("^.*Kurswert[\\s]{1,}: (?<termCurrency>[A-Z]{3})[\\s]{1,}(?<fxGross>[\\.,\\d]+).*$") //
                                                        .match("^.*Umrechn\\. zum Dev\\. kurs (?<exchangeRate>[\\.,\\d]+) .*[\\s]{1,}: (?<baseCurrency>[A-Z]{3})[\\s]{1,}[\\.,\\d]+.*$") //
                                                        .find(".*Zu Ihren Lasten.*") //
                                                        .match("^.*[\\d]{2}\\.[\\d]{2}\\.[\\d]{4} [\\s]{2,}[A-Z]{3}[\\s]{1,}[\\.,\\d]+\\-.*$") //
                                                        .assign((t, v) -> {
                                                            var rate = asExchangeRate(v);
                                                            type.getCurrentContext().putType(rate);

                                                            var fxGross = Money.of(rate.getTermCurrency(), asAmount(v.get("fxGross")));
                                                            var gross = rate.convert(rate.getBaseCurrency(), fxGross);

                                                            t.setMonetaryAmount(gross);

                                                            checkAndSetGrossUnit(t.getPortfolioTransaction().getMonetaryAmount(), fxGross, t, type.getCurrentContext());
                                                        }),
                                        // @formatter:off
                                        //                                      Kurswert                    : EUR                3,54
                                        // IBAN                                  Valuta         Zu Ihren Lasten vor Steuern
                                        // XXXX XXXX XXXX XXXX XXXX XX   EUR     27.08.2020        EUR                8,86-
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("currency", "gross", "baseCurrency") //
                                                        .match("^.*Kurswert [\\s]*:[\\s]{1,}(?<currency>[A-Z]{3})[\\s]{1,}(?<gross>[\\.,\\d]+).*$")
                                                        .find(".*Zu Ihren Lasten.*") //
                                                        .match("^.*[\\d]{2}\\.[\\d]{2}\\.[\\d]{4}[\\s]{1,}(?<baseCurrency>[A-Z]{3})[\\s]{1,}[\\.,\\d]+\\-.*$") //
                                                        .assign((t, v) -> {
                                                            var forex = asCurrencyCode(v.get("baseCurrency"));
                                                            if (t.getPortfolioTransaction().getSecurity().getCurrencyCode().equals(forex))
                                                            {
                                                                t.setAmount(asAmount(v.get("gross")));
                                                                t.setCurrencyCode(asCurrencyCode(v.get("fxCurrency")));
                                                            }
                                                        }))

                        .optionalOneOf( //
                                        // @formatter:off
                                        //                           Kurswert                    : USD               28,74
                                        //            Umrechnung zum Devisenkurs 1,123400        : EUR               24,97
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("termCurrency", "fxGross", "exchangeRate", "baseCurrency") //
                                                        .match("^.*Kurswert[\\s]{1,}: (?<termCurrency>[A-Z]{3})[\\s]{1,}(?<fxGross>[\\.,\\d]+).*$") //
                                                        .match("^.*Umrechnung zum Devisenkurs (?<exchangeRate>[\\.,\\d]+)[\\s]{1,}: (?<baseCurrency>[A-Z]{3})[\\s]{1,}[\\.,\\d]+.*$") //
                                                        .assign((t, v) -> {
                                                            if (!type.getCurrentContext().getBoolean("negative"))
                                                            {
                                                                var rate = asExchangeRate(v);
                                                                type.getCurrentContext().putType(rate);

                                                                var fxGross = Money.of(rate.getTermCurrency(), asAmount(v.get("fxGross")));
                                                                var gross = rate.convert(rate.getBaseCurrency(), fxGross);

                                                                checkAndSetGrossUnit(gross, fxGross, t, type.getCurrentContext());
                                                            }
                                                        }),
                                        // @formatter:off
                                        //                           Kurswert                    : USD            4.768,00
                                        //        Umrechn. zum Dev. kurs 1,080600 vom 17.04.2020 : EUR            4.425,22
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("termCurrency", "fxGross", "exchangeRate", "baseCurrency") //
                                                        .match("^.*Kurswert[\\s]{1,}: (?<termCurrency>[A-Z]{3})[\\s]{1,}(?<fxGross>[\\.,\\d]+).*$") //
                                                        .match("^.*Umrechn\\. zum Dev\\. kurs (?<exchangeRate>[\\.,\\d]+) .*[\\s]{1,}: (?<baseCurrency>[A-Z]{3})[\\s]{1,}[\\.,\\d]+.*$") //
                                                        .assign((t, v) -> {
                                                            if (!type.getCurrentContext().getBoolean("negative"))
                                                            {
                                                                var rate = asExchangeRate(v);
                                                                type.getCurrentContext().putType(rate);

                                                                var fxGross = Money.of(rate.getTermCurrency(), asAmount(v.get("fxGross")));
                                                                var gross = rate.convert(rate.getBaseCurrency(), fxGross);

                                                                checkAndSetGrossUnit(gross, fxGross, t, type.getCurrentContext());
                                                            }
                                                        }),
                                        // @formatter:off
                                        // St. 400                   USD  50,722432
                                        //        Umrechn. zum Dev. kurs 1,045200 vom 06.01.2025
                                        // IBAN                                  Valuta        Zu Ihren Gunsten vor Steuern
                                        // DE87 2004 1111 0131 9599 00   EUR     08.01.2025        EUR           19.411,57
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("termCurrency", "exchangeRate", "baseCurrency", "gross") //
                                                        .match("^[\\s]*St\\.[\\s]{1,}[\\.,\\d]+[\\s]{1,}(?<termCurrency>[A-Z]{3})[\\s]{1,}[\\.,\\d]+.*$") //
                                                        .match("^.*Umrechn\\. zum Dev\\. kurs (?<exchangeRate>[\\.,\\d]+).*$") //
                                                        .find(".*Zu Ihren (Gunsten|Lasten).*") //
                                                        .match("^.*[\\d]{2}\\.[\\d]{2}\\.[\\d]{4}[\\s]{1,}(?<baseCurrency>[A-Z]{3})[\\s]{1,}(?<gross>[\\.,\\d]+).*$") //
                                                        .assign((t, v) -> {
                                                            if (!type.getCurrentContext().getBoolean("negative"))
                                                            {
                                                                var rate = asExchangeRate(v);
                                                                type.getCurrentContext().putType(rate);

                                                                var gross = Money.of(rate.getBaseCurrency(), asAmount(v.get("gross")));
                                                                var fxGross = rate.convert(rate.getTermCurrency(), gross);

                                                                checkAndSetGrossUnit(gross, fxGross, t, type.getCurrentContext());
                                                            }
                                                        }),
                                        // @formatter:off
                                        //  Summe        St.  720                USD  40,098597    USD           28.870,99
                                        //        Umrechn. zum Dev. kurs 1,120800 vom 12.03.2020 : EUR           25.784,17
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("termCurrency", "fxGross", "exchangeRate", "baseCurrency") //
                                                        .match("^[\\s]*Summe[\\s]{1,}St\\.[\\s]{1,}[\\.,\\d]+[\\s]{1,}[A-Z]{3}[\\s]{1,}[\\.,\\d]+[\\s]{1,}(?<termCurrency>[A-Z]{3})[\\s]{1,}(?<fxGross>[\\.,\\d]+).*$") //
                                                        .match("^.*Umrechn\\. zum Dev\\. kurs (?<exchangeRate>[\\.,\\d]+) .*[\\s]{1,}: (?<baseCurrency>[A-Z]{3})[\\s]{1,}[\\.,\\d]+.*$") //
                                                        .assign((t, v) -> {
                                                            if (!type.getCurrentContext().getBoolean("negative"))
                                                            {
                                                                var rate = asExchangeRate(v);
                                                                type.getCurrentContext().putType(rate);

                                                                var fxGross = Money.of(rate.getTermCurrency(), asAmount(v.get("fxGross")));
                                                                var gross = rate.convert(rate.getBaseCurrency(), fxGross);

                                                                checkAndSetGrossUnit(gross, fxGross, t, type.getCurrentContext());
                                                            }
                                                        }))

                        .optionalOneOf( //
                                        // @formatter:off
                                        // Ordernummer       : 000117637940-001  Rechnungsnummer   : 508104401078D295
                                        //                     592581219254      Rechnungsnummer   : 878649826981vsP4
                                        // 119817162670 Rechnungsnummer : 705006160048DB25
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("note") //
                                                        .match("^(?:.* )?(?<note>[\\-\\d]+)[\\s]{1,}Rechnungsnummer.*$") //
                                                        .assign((t, v) -> t.setNote("Ord.-Nr.: " + v.get("note"))),
                                        // @formatter:off
                                        // Geschäftstag : 08.06.2015         Order-Nr.   : 71871368321 / 001
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("note") //
                                                        .match("^.* Order\\-Nr\\.[\\s]{1,}: (?<note>[\\/\\d\\s]+).*$")
                                                        .assign((t, v) -> t.setNote("Ord.-Nr.: " + trim(v.get("note")))))

                        // @formatter:off
                        //                     592581219254      Rechnungsnummer   : 878649826981vsP4
                        // @formatter:on
                        .section("note").optional() //
                        .match("^.* Rechnungsnummer[\\s]{1,}: (?<note>.*)$") //
                        .assign((t, v) -> t.setNote(concatenate(t.getNote(), "R.-Nr.: " + trim(v.get("note")), " | ")))

                        .conclude(ExtractorUtils.fixGrossValueBuySell())

                        .wrap(t -> {
                            // If we have multiple entries in the document,
                            // then the "negative" flag must be removed.
                            type.getCurrentContext().remove("negative");

                            return new BuySellEntryItem(t);
                        });

        addTaxesSectionsTransaction(pdfTransaction, type);
        addFeesSectionsTransaction(pdfTransaction, type);
    }

    private void addSellWithNegativeAmountTransaction()
    {
        final var type = new DocumentType("Wertpapierverkauf");
        this.addDocumentTyp(type);

        var pdfTransaction = new Transaction<AccountTransaction>();

        var firstRelevantLine = new Block("^(?!Steuerliche Behandlung:).*Wertpapierverkauf.*$");
        type.addBlock(firstRelevantLine);
        firstRelevantLine.set(pdfTransaction);

        pdfTransaction //

                        .subject(() -> new AccountTransaction(AccountTransaction.Type.FEES))

                        .oneOf( //
                                        // @formatter:off
                                        // Wertpapier-Bezeichnung                                               WPKNR/ISIN
                                        // ARERO   Der Weltfonds - ESG                                              DWS26Y
                                        // Inhaber-Anteile LC o.N.                                            LU2114851830
                                        //                           Kurswert                    : EUR              999,90
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("name", "wkn", "nameContinued", "isin", "currency") //
                                                        .find("Wertpapier\\-Bezeichnung.*") //
                                                        .match("^(?<name>.*)[\\s]{1,}(?<wkn>[A-Z0-9]{6}).*$") //
                                                        .match("^(?<nameContinued>.*)[\\s]{1,}(?<isin>[A-Z]{2}[A-Z0-9]{9}[0-9]).*$") //
                                                        .match("^.* Kurswert[\\s]{1,}: (?<currency>[A-Z]{3})[\\s]{1,}[\\.,\\d]+.*$") //
                                                        .assign((t, v) -> {
                                                            v.put("name", trim(replaceMultipleBlanks(v.get("name"))));
                                                            v.put("nameContinued", trim(replaceMultipleBlanks(v.get("nameContinued"))));

                                                            t.setSecurity(getOrCreateSecurity(v));
                                                        }),
                                        // @formatter:off
                                        // Wertpapier-Bezeichnung                                               WPKNR/ISIN
                                        // Medtronic PLC                                                            A14M2J
                                        // Registered Shares DL -,0001                                        IE00BTN1Y115
                                        //  Summe        St.  20                 EUR  71,00        EUR            1.420,00
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("name", "wkn", "nameContinued", "isin", "currency") //
                                                        .find("Wertpapier\\-Bezeichnung.*") //
                                                        .match("^(?<name>.*)[\\s]{1,}(?<wkn>[A-Z0-9]{6}).*$") //
                                                        .match("^(?<nameContinued>.*)[\\s]{1,}(?<isin>[A-Z]{2}[A-Z0-9]{9}[0-9]).*$") //
                                                        .match("^[\\s]*Summe[\\s]{1,}St\\.[\\s]{1,}[\\.,\\d]+[\\s]{1,}(?<currency>[A-Z]{3}).*$") //
                                                        .assign((t, v) -> {
                                                            v.put("name", trim(replaceMultipleBlanks(v.get("name"))));
                                                            v.put("nameContinued", trim(replaceMultipleBlanks(v.get("nameContinued"))));

                                                            t.setSecurity(getOrCreateSecurity(v));
                                                        }),
                                        // @formatter:off
                                        // Wertpapier-Bezeichnung                                               WPKNR/ISIN
                                        // AB SICAV I-Concentr.US Equ.Ptf                                           A1XBWG
                                        // Actions Nom. I Acc. USD o.N.                                       LU1011999676
                                        // St. 400                   USD  50,722432
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("name", "wkn", "nameContinued", "isin", "currency") //
                                                        .find("Wertpapier\\-Bezeichnung.*") //
                                                        .match("^(?<name>.*)[\\s]{1,}(?<wkn>[A-Z0-9]{6}).*$") //
                                                        .match("^(?<nameContinued>.*)[\\s]{1,}(?<isin>[A-Z]{2}[A-Z0-9]{9}[0-9]).*$") //
                                                        .match("^[\\s]*St\\.[\\s]{1,}[\\.,\\d]+[\\s]{1,}(?<currency>[A-Z]{3}).*$") //
                                                        .assign((t, v) -> {
                                                            v.put("name", trim(replaceMultipleBlanks(v.get("name"))));
                                                            v.put("nameContinued", trim(replaceMultipleBlanks(v.get("nameContinued"))));

                                                            t.setSecurity(getOrCreateSecurity(v));
                                                        }))

                        .oneOf( //
                                        // @formatter:off
                                        // St.  8,544                EUR  117,03
                                        //               St.  100                EUR  86,00
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("shares") //
                                                        .match("^[\\s]*St\\.[\\s]{1,}(?<shares>[\\.,\\d]+)[\\s]{1,}[A-Z]{3}[\\s]{1,}[\\.,\\d]+.*$") //
                                                        .assign((t, v) -> t.setShares(asShares(v.get("shares")))),
                                        // @formatter:off
                                        //  Summe        St.  20                 EUR  71,00        EUR            1.420,00
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("shares") //
                                                        .match("^[\\s]*Summe[\\s]{1,}St\\.[\\s]{1,}(?<shares>[\\.,\\d]+)[\\s]{1,}[A-Z]{3}.*$") //
                                                        .assign((t, v) -> t.setShares(asShares(v.get("shares")))))

                        // @formatter:off
                        // Handelszeit       : 20:06 Uhr (MEZ/MESZ)
                        // @formatter:on
                        .section("time").optional() //
                        .match("^Handelszeit[\\s]{1,}: (?<time>[\\d]{2}:[\\d]{2}).*$") //
                        .assign((t, v) -> type.getCurrentContext().put("time", v.get("time")))

                        // @formatter:off
                        // Geschäftstag      : 02.01.2023        Ausführung          comdirect
                        // @formatter:on
                        .section("date") //
                        .match("^Gesch.ftstag[\\s]{1,}: (?<date>[\\d]{2}\\.[\\d]{2}\\.[\\d]{4}).*$") //
                        .assign((t, v) -> {
                            if (type.getCurrentContext().get("time") != null)
                                t.setDateTime(asDate(v.get("date"), type.getCurrentContext().get("time")));
                            else
                                t.setDateTime(asDate(v.get("date")));
                        })

                        .optionalOneOf( //
                                        // @formatter:off
                                        //                           Kurswert                    : USD                2,90
                                        //        Umrechn. zum Dev. kurs 1,222500 vom 16.12.2020 : EUR                5,73-
                                        // IBAN                                  Valuta         Zu Ihren Lasten vor Steuern
                                        // XXXX XXXX XXXX XXXX XXXX XX   EUR     27.08.2020        EUR                8,23-
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("termCurrency", "fxGross", "exchangeRate", "baseCurrency", "currency", "amount") //
                                                        .match("^.*Kurswert[\\s]{1,}: (?<termCurrency>[A-Z]{3})[\\s]{1,}(?<fxGross>[\\.,\\d]+).*$") //
                                                        .match("^.*Umrechn\\. zum Dev\\. kurs (?<exchangeRate>[\\.,\\d]+) .*[\\s]{1,}: (?<baseCurrency>[A-Z]{3})[\\s]{1,}[\\.,\\d]+.*$") //
                                                        .find(".*Zu Ihren Lasten.*") //
                                                        .match("^.*[\\d]{2}\\.[\\d]{2}\\.[\\d]{4}[\\s]{1,}(?<currency>[A-Z]{3})[\\s]{1,}(?<amount>[\\.,\\d]+)\\-.*$") //
                                                        .assign((t, v) -> {
                                                            var amount = Money.of(asCurrencyCode(v.get("currency")), asAmount(v.get("amount")));

                                                            var rate = asExchangeRate(v);
                                                            type.getCurrentContext().putType(rate);

                                                            var fxGross = Money.of(rate.getTermCurrency(), asAmount(v.get("fxGross")));
                                                            var gross = rate.convert(rate.getBaseCurrency(), fxGross);

                                                            t.setMonetaryAmount(gross.add(amount));

                                                            gross = Money.of(rate.getBaseCurrency(), t.getAmount());
                                                            fxGross = rate.convert(rate.getTermCurrency(), gross);

                                                            checkAndSetGrossUnit(t.getMonetaryAmount(), fxGross, t, type.getCurrentContext());
                                                        }),
                                        section -> section //
                                                        .attributes("termCurrency", "fxGross", "exchangeRate", "baseCurrency", "currency", "amount") //
                                                        .match("^.*Kurswert[\\s]{1,}: (?<termCurrency>[A-Z]{3})[\\s]{1,}(?<fxGross>[\\.,\\d]+).*$") //
                                                        .match("^.*Umrechnung zum Devisenkurs (?<exchangeRate>[\\.,\\d]+)[\\s]{1,}: (?<baseCurrency>[A-Z]{3})[\\s]{1,}[\\.,\\d]+.*$") //
                                                        .find(".*Zu Ihren Lasten.*") //
                                                        .match("^.*[\\d]{2}\\.[\\d]{2}\\.[\\d]{4}[\\s]{1,}(?<currency>[A-Z]{3})[\\s]{1,}(?<amount>[\\.,\\d]+)\\-.*$") //
                                                        .assign((t, v) -> {
                                                            var amount = Money.of(asCurrencyCode(v.get("currency")), asAmount(v.get("amount")));

                                                            var rate = asExchangeRate(v);
                                                            type.getCurrentContext().putType(rate);

                                                            var fxGross = Money.of(rate.getTermCurrency(), asAmount(v.get("fxGross")));
                                                            var gross = rate.convert(rate.getBaseCurrency(), fxGross);

                                                            t.setMonetaryAmount(gross.add(amount));

                                                            gross = Money.of(rate.getBaseCurrency(), t.getAmount());
                                                            fxGross = rate.convert(rate.getTermCurrency(), gross);

                                                            checkAndSetGrossUnit(t.getMonetaryAmount(), fxGross, t, type.getCurrentContext());
                                                        }),
                                        // @formatter:off
                                        //                                      Kurswert                    : EUR                3,54
                                        // IBAN                                  Valuta         Zu Ihren Lasten vor Steuern
                                        // XXXX XXXX XXXX XXXX XXXX XX   EUR     27.08.2020        EUR                8,86-
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("fxCurrency", "fxGross", "currency", "amount") //
                                                        .match("^.*Kurswert [\\s]*:[\\s]{1,}(?<fxCurrency>[A-Z]{3})[\\s]{1,}(?<fxGross>[\\.,\\d]+).*$")
                                                        .find(".*Zu Ihren Lasten.*") //
                                                        .match("^.*[\\d]{2}\\.[\\d]{2}\\.[\\d]{4}[\\s]{1,}(?<currency>[A-Z]{3})[\\s]{1,}(?<amount>[\\.,\\d]+)\\-.*$") //
                                                        .assign((t, v) -> {
                                                            var fxGross = Money.of(asCurrencyCode(v.get("fxCurrency")), asAmount(v.get("fxGross")));
                                                            var amount = Money.of(asCurrencyCode(v.get("currency")), asAmount(v.get("amount")));

                                                            t.setMonetaryAmount(fxGross.add(amount));
                                                        }))

                        // @formatter:off
                        // Ordernummer       : 000117637940-001  Rechnungsnummer   : 508104401078D295
                        //                     592581219254      Rechnungsnummer   : 878649826981vsP4
                        // @formatter:on
                        .section("note").optional() //
                        .match("^.* (?<note>[\\-\\d]+)[\\s]{1,}Rechnungsnummer.*$") //
                        .assign((t, v) -> t.setNote("Ord.-Nr.: " + v.get("note")))

                        // @formatter:off
                        //                     592581219254      Rechnungsnummer   : 878649826981vsP4
                        // @formatter:on
                        .section("note").optional() //
                        .match("^.* Rechnungsnummer[\\s]{1,}: (?<note>.*)$") //
                        .assign((t, v) -> t.setNote(concatenate(t.getNote(), "R.-Nr.: " + trim(v.get("note")), " | ")))

                        .wrap(t -> {
                            if (t.getCurrencyCode() != null && t.getAmount() != 0)
                                return new TransactionItem(t);

                            // Do *not* return a skipped item here. The
                            // addSellWithNegativeAmountTransaction method
                            // creates an *additional* transaction in case the
                            // fees are bigger than the proceeds of a sale. That
                            // scenario is not supported by PP and requires two
                            // separate transactions.
                            return null;
                        });
    }

    /**
     * @formatter:off
     * @implNote Redemption of matured bonds ("Abrechnung fälliger Wertpapiere").
     *           The document states the nominal value in the security currency,
     *           so the percentage quotation workaround for bonds applies.
     *
     *           Parts of the text are rendered glyph by glyph, e.g.
     *           "R - L o g i t e c h  S . A . R . L .", which is why the
     *           security name is post-processed with replaceSingleBlank().
     *
     *           Taxes are not part of this document; they are stated on a
     *           separate "Steuerliche Behandlung: Einlösung" document which is
     *           handled by addTaxesTreatmentTransaction().
     * @formatter:on
     */
    private void addRedemptionTransaction()
    {
        final var type = new DocumentType("Einlösung zum Kurs von");
        this.addDocumentTyp(type);

        var pdfTransaction = new Transaction<BuySellEntry>();

        // @formatter:off
        // The block starts at the invoice number, not at the holdings table:
        // the invoice number precedes the table and would otherwise be outside
        // the block, leaving the note empty.
        // @formatter:on
        var firstRelevantLine = new Block("^Rechnungsnummer:.*$");
        type.addBlock(firstRelevantLine);
        firstRelevantLine.set(pdfTransaction);

        pdfTransaction //

                        .subject(() -> new BuySellEntry(PortfolioTransaction.Type.SELL))

                        // @formatter:off
                        // Depotbestand             Zinssatz     Wertpapier-Bezeichnung               WKN/ISIN
                        // per 28.03.2023                         R - L o g i t e c h  S . A . R . L .                    A19WVN
                        // EUR           1.000,000                E O - A n l .  2 0 1 8 ( 2 1 / 2 3 )              DE000A19WVN8
                        // @formatter:on
                        .section("name", "wkn", "currency", "shares", "nameContinued", "isin") //
                        .prepareLine(TextUtil::trim) //
                        .find("Depotbestand[\\s]{1,}Zinssatz[\\s]{1,}Wertpapier\\-Bezeichnung.*") //
                        .match("^per [\\d]{2}\\.[\\d]{2}\\.[\\d]{4}[\\s]{2,}(?<name>.*)[\\s]{2,}(?<wkn>[A-Z0-9]{6})$") //
                        .match("^(?<currency>[A-Z]{3})[\\s]{1,}(?<shares>[\\.,\\d]+)[\\s]{1,}(?<nameContinued>.*)[\\s]{2,}(?<isin>[A-Z]{2}[A-Z0-9]{9}[0-9])$") //
                        .assign((t, v) -> {
                            v.put("name", trim(replaceMultipleBlanks(replaceSingleBlank(v.get("name")))));
                            v.put("nameContinued",
                                            trim(replaceMultipleBlanks(replaceSingleBlank(v.get("nameContinued")))));

                            t.setSecurity(getOrCreateSecurity(v));

                            t.setShares(asBondNominal(v.get("shares")));
                        })

                        // @formatter:off
                        // Verrechnung über Konto (IBAN)           Valuta       Zu Ihren Gunsten vor Steuern
                        // DE12 3456 7890 1234 5678 90   EUR       29.03.2023         EUR           1.000,00
                        // @formatter:on
                        .section("date", "currency", "amount") //
                        .prepareLine(TextUtil::trim) //
                        .match("^.*[\\s]{1,}[A-Z]{3}[\\s]{1,}(?<date>[\\d]{2}\\.[\\d]{2}\\.[\\d]{4})" //
                                        + "[\\s]{1,}(?<currency>[A-Z]{3})[\\s]{1,}(?<amount>[\\.,\\d]+)$") //
                        .assign((t, v) -> {
                            t.setDate(asDate(v.get("date")));
                            t.setAmount(asAmount(v.get("amount")));
                            t.setCurrencyCode(asCurrencyCode(v.get("currency")));
                        })

                        // @formatter:off
                        // Rechnungsnummer: 147184030711GF57
                        // @formatter:on
                        .section("note").optional() //
                        .prepareLine(TextUtil::trim) //
                        .match("^Rechnungsnummer:[\\s]{1,}(?<note>.*)$") //
                        .assign((t, v) -> t.setNote("R.-Nr.: " + trim(v.get("note"))))

                        .wrap(BuySellEntryItem::new);

        addTaxesSectionsTransaction(pdfTransaction, type);
        addFeesSectionsTransaction(pdfTransaction, type);
    }

    private void addDividendTransaction()
    {
        final var type = new DocumentType("(Dividendengutschrift" //
                        + "|Ertragsgutschrift" //
                        + "|Zinsgutschrift" //
                        + "|Ertragsthesaurierung)");
        this.addDocumentTyp(type);

        var pdfTransaction = new Transaction<AccountTransaction>();

        var firstRelevantLine = new Block("^(Dividendengutschrift" //
                        + "|Ertragsgutschrift" //
                        + "|Zinsgutschrift" //
                        + "|Ertragsthesaurierung).*$");
        type.addBlock(firstRelevantLine);
        firstRelevantLine.set(pdfTransaction);

        pdfTransaction //

                        .subject(() -> new AccountTransaction(AccountTransaction.Type.DIVIDENDS))

                        .oneOf( //
                                        // @formatter:off
                                        // per 06.01.2026 ING Groep N.V. A2ANV3
                                        // STK 2.000,000 Aandelen op naam EO -,01 NL0011821202
                                        // EUR 0,172 Dividende pro Stück
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("name", "wkn", "nameContinued", "isin", "currency") //
                                                        .match("^per [\\d]{2}\\.[\\d]{2}\\.[\\d]{4} (?<name>.*) (?<wkn>[A-Z0-9]{6})$") //
                                                        .match("^STK [\\.,\\d]+ (?<nameContinued>.*) (?<isin>[A-Z]{2}[A-Z0-9]{9}[0-9])$") //
                                                        .match("^(?<currency>[A-Z]{3}) [\\.,\\d]+ Dividende pro St.ck$") //
                                                        .assign((t, v) -> t.setSecurity(getOrCreateSecurity(v))),
                                        // @formatter:off
                                        // p e r   1 7.  01 .  20 1 8                         P r  oc t  e r  & G a m b l e  C o  .,   T he                85 2 0 6  2
                                        // ST K                0  , 3 1 6                R e gi  st  er  ed  S  ha r  e s  o .N  .            U S 7 4 27  18  10 9  1
                                        // USD 0,6896     Dividende pro Stück für Geschäftsjahr        01.07.17 bis 30.06.18
                                        //
                                        // p e r  1 3 . 0 5.  20 2  0                         U n i l ev e  r  N.  V .                           A 0 JM  Q 9
                                        // S T  K              1  3 , 94 4                 Aa  nd e l e  n  o p n  aa  m E O   -,  16          N  L0  00 0 3  88 6  1 9
                                        // EUR 0,4104     Dividende pro Stück für Geschäftsjahr        01.01.20 bis 31.12.20
                                        //
                                        // p e r  2  5.  02  .2  0 1 5                        i  S ha r  e s P L C  - M SC I  W  o . U C . E T F D  IS           A 0H  GV 0
                                        // S T K                11  ,9  71                 R eg i  s t er  e d  S ha  re  s o  .N  .            IE 0  0B 0 M  6 2 Q5 8
                                        // EUR 0,4104     Dividende pro Stück für Geschäftsjahr        01.01.20 bis 31.12.20
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("name", "wkn", "nameContinued", "isin", "currency") //
                                                        .match("^[\\s]*p[\\s]*e[\\s]*r[\\s]{1,}[\\.,\\d\\s]+[\\s]{1,}(?<name>.*)[\\s]{1,}(?<wkn>(?:[A-Z0-9][\\s]*){6}).*$") //
                                                        .match("^[\\s]*S[\\s]*T[\\s]*K[\\s]{1,}[\\.,\\d\\s]+[\\s]{1,}(?<nameContinued>.*)[\\s]{1,}(?<isin>(?:[A-Z0-9][\\s]*){12}).*$") //
                                                        .match("^(?<currency>[A-Z]{3}) [\\.,\\d]+[\\s]{1,}Dividende pro St.ck .*$") //
                                                        .assign((t, v) -> {
                                                            v.put("wkn", stripBlanks(v.get("wkn")));
                                                            v.put("isin", stripBlanks(v.get("isin")));
                                                            v.put("name", trim(replaceMultipleBlanks(v.get("name"))));
                                                            v.put("nameContinued", trim(replaceMultipleBlanks(v.get("nameContinued"))));

                                                            t.setSecurity(getOrCreateSecurity(v));
                                                        }),
                                        // @formatter:off
                                        // p e r  2  5.  02  .2  0 1 5                        i  S ha r  e s P L C  - M SC I  W  o . U C . E T F D  IS           A 0H  GV 0
                                        // S T K                11  ,9  71                 R eg i  s t er  e d  S ha  re  s o  .N  .            IE 0  0B 0 M  6 2 Q5 8
                                        // USD 0,0947     Ausschüttung pro Stück für Geschäftsjahr     01.03.14 bis 28.02.15
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("name", "wkn", "nameContinued", "isin", "currency") //
                                                        .match("^[\\s]*p[\\s]*e[\\s]*r[\\s]{1,}[\\.,\\d\\s]+[\\s]{1,}(?<name>.*)[\\s]{1,}(?<wkn>(?:[A-Z0-9][\\s]*){6})$") //
                                                        .match("^[\\s]*S[\\s]*T[\\s]*K[\\s]{1,}[\\.,\\d\\s]+[\\s]{1,}(?<nameContinued>.*)[\\s]{1,}(?<isin>(?:[A-Z0-9][\\s]*){12})$") //
                                                        .match("^(?<currency>[A-Z]{3}) [\\.,\\d]+[\\s]{1,}Aussch.ttung pro St.ck .*$") //
                                                        .assign((t, v) -> {
                                                            v.put("wkn", stripBlanks(v.get("wkn")));
                                                            v.put("isin", stripBlanks(v.get("isin")));
                                                            v.put("name", trim(replaceMultipleBlanks(v.get("name"))));
                                                            v.put("nameContinued", trim(replaceMultipleBlanks(v.get("nameContinued"))));

                                                            t.setSecurity(getOrCreateSecurity(v));
                                                        }),
                                        // @formatter:off
                                        // p e r   3 1. 0  8 . 2 01 7                          Ly  x o r  F T S E A T  HE  X  L a . C ap   U.  ET  F           L Y X 0 BF
                                        // S T  K           3 . 1  0 0, 0 0  0               A  ct i  o ns   au  P o  rt e  u r o . N .           F R 0 0 1 0 4 0  5 4 3 1
                                        // EUR 0,00       Thesaurierung pro Stück für Geschäftsjahr    01.09.16 bis 31.08.17
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("name", "wkn", "nameContinued", "isin", "currency") //
                                                        .match("^[\\s]*p[\\s]*e[\\s]*r[\\s]{1,}[\\.,\\d\\s]+[\\s]{1,}(?<name>.*)[\\s]{1,}(?<wkn>(?:[A-Z0-9][\\s]*){6})$") //
                                                        .match("^[\\s]*S[\\s]*T[\\s]*K[\\s]{1,}[\\.,\\d\\s]+[\\s]{1,}(?<nameContinued>.*)[\\s]{1,}(?<isin>(?:[A-Z0-9][\\s]*){12})$") //
                                                        .match("^(?<currency>[A-Z]{3}) [\\.,\\d]+[\\s]{1,}Thesaurierung pro St.ck.*$") //
                                                        .assign((t, v) -> {
                                                            v.put("wkn", stripBlanks(v.get("wkn")));
                                                            v.put("isin", stripBlanks(v.get("isin")));
                                                            v.put("name", trim(replaceMultipleBlanks(v.get("name"))));
                                                            v.put("nameContinued", trim(replaceMultipleBlanks(v.get("nameContinued"))));

                                                            t.setSecurity(getOrCreateSecurity(v));

                                                            v.markAsFailure(Messages.MsgErrorTransactionTypeNotSupportedOrRequired);
                                                        }),
                                        // @formatter:off
                                        // Zinsgutschrift
                                        // p  e r 2  2 .0  6 . 20  16             6 ,0  0          Co m  me  r zb  a nk   A G                          CN  2 V KP
                                        // E  U R           1 .  0 0 0, 0  0 0                AA L   P R OT E C  T 0  6 . 16  P  AH 3             D E 0 0 0C N  2 V K P 9
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("name", "wkn", "currency", "nameContinued", "isin") //
                                                        .find("Zinsgutschrift.*")
                                                        .match("^[\\s]*p[\\s]*e[\\s]*r[\\s]{1,}[\\.,\\d\\s]+[\\s]{1,}(?<name>.*)[\\s]{1,}(?<wkn>(?:[A-Z0-9][\\s]*){6})$") //
                                                        .match("^(?<currency>(?:[A-Z][\\s]*){3})[\\s]{1,}[\\.,\\d\\s]+[\\s]{1,}(?<nameContinued>.*)[\\s]{1,}(?<isin>(?:[A-Z0-9][\\s]*){12})$") //
                                                        .assign((t, v) -> {
                                                            v.put("wkn", stripBlanks(v.get("wkn")));
                                                            v.put("isin", stripBlanks(v.get("isin")));
                                                            v.put("currency", asCurrencyCode(stripBlanks(v.get("currency"))));
                                                            v.put("name", trim(replaceMultipleBlanks(v.get("name"))));
                                                            v.put("nameContinued", trim(replaceMultipleBlanks(v.get("nameContinued"))));

                                                            t.setSecurity(getOrCreateSecurity(v));
                                                        }))

                        // @formatter:off
                        //  ST K                0  , 3 1 6                R e gi  st  er  ed  S  ha r  e s  o .N  .            U S 7 4 27  18  10 9  1
                        // E  U R           1 .  0 0 0, 0  0 0                AA L   P R OT E C  T 0  6 . 16  P  AH 3             D E 0 0 0C N  2 V K P 9
                        // @formatter:on
                        .section("notation", "shares") //
                        .match("^[\\s]*(?<notation>(?:[A-Z][\\s]*){3})[\\s]{1,}(?<shares>[\\.,\\d\\s]+).*$") //
                        .assign((t, v) -> {
                            v.put("notation", stripBlanks(v.get("notation")));
                            v.put("shares", stripBlanks(v.get("shares")));

                            // Percentage quotation, workaround for bonds
                            if (v.get("notation") != null && !"STK".equalsIgnoreCase(v.get("notation")))
                            {
                                var shares = asBigDecimal(v.get("shares"));
                                t.setShares(Values.Share.factorize(shares.doubleValue() / 100));
                            }
                            else
                            {
                                t.setShares(asShares(v.get("shares")));
                            }
                        })

                        .oneOf( //
                                        // @formatter:off
                                        // Verrechnung über Konto (IBAN)           Valuta       Zu Ihren Gunsten vor Steuern
                                        // DE36 3095 7353 0890 1239 79   EUR       19.02.2018         EUR               0,15
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("date") //
                                                        .find(".*Zu Ihren Gunsten.*") //
                                                        .match("^.*(?<date>[\\d]{2}\\.[\\d]{2}\\.[\\d]{4})[\\s]{1,}[A-Z]{3}[\\s]{1,}[\\.,\\d]+.*$") //
                                                        .assign((t, v) -> t.setDateTime(asDate(v.get("date")))),
                                        // @formatter:off
                                        // p e r   3 1. 0  8 . 2 01 7                          Ly  x o r  F T S E A T  HE  X  L a . C ap   U.  ET  F           L Y X 0 BF
                                        // EUR 0,00       Thesaurierung pro Stück für Geschäftsjahr    01.09.16 bis 31.08.17
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("date") //
                                                        .match("^[\\s]*p[\\s]*e[\\s]*r[\\s]{1,}(?<date>[\\.,\\d\\s]+)[\\s]{1,}.*[\\s]{1,}(?:[A-Z0-9][\\s]*){6}$") //
                                                        .match("^[\\s]*S[\\s]*T[\\s]*K[\\s]{1,}[\\.,\\d\\s]+[\\s]{1,}.*[\\s]{1,}[A-Z0-9\\s]+$") //
                                                        .match("^[A-Z]{3} [\\.,\\d]+[\\s]{1,}Thesaurierung pro St.ck.*$") //
                                                        .assign((t, v) -> t.setDateTime(asDate(stripBlanks(v.get("date"))))))

                        .oneOf( //
                                        // @formatter:off
                                        // Verrechnung über Konto (IBAN)           Valuta       Zu Ihren Gunsten vor Steuern
                                        // DE36 3095 7353 0890 1239 79   EUR       19.02.2018         EUR               0,15
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("currency", "amount") //
                                                        .find(".*Zu Ihren Gunsten.*") //
                                                        .match("^.*[\\d]{2}\\.[\\d]{2}\\.[\\d]{4}[\\s]{1,}(?<currency>[A-Z]{3})[\\s]{1,}(?<amount>[\\.,\\d]+).*$") //
                                                        .assign((t, v) -> {
                                                            t.setCurrencyCode(asCurrencyCode(v.get("currency")));
                                                            t.setAmount(asAmount(v.get("amount")));
                                                        }),
                                        // @formatter:off
                                        // p e r   3 1. 0  8 . 2 01 7                          Ly  x o r  F T S E A T  HE  X  L a . C ap   U.  ET  F           L Y X 0 BF
                                        // EUR 0,00       Thesaurierung pro Stück für Geschäftsjahr    01.09.16 bis 31.08.17
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("currency", "amount") //
                                                        .match("^[\\s]*p[\\s]*e[\\s]*r[\\s]{1,}[\\.,\\d\\s]+[\\s]{1,}.*[\\s]{1,}(?:[A-Z0-9][\\s]*){6}$") //
                                                        .match("^[\\s]*S[\\s]*T[\\s]*K[\\s]{1,}[\\.,\\d\\s]+[\\s]{1,}.*[\\s]{1,}(?:[A-Z0-9][\\s]*){6}$") //
                                                        .match("^(?<currency>[A-Z]{3}) (?<amount>[\\.,\\d]+)[\\s]{1,}Thesaurierung pro St.ck .*$") //
                                                        .assign((t, v) -> {
                                                            t.setCurrencyCode(asCurrencyCode(v.get("currency")));
                                                            t.setAmount(0L);
                                                        }))

                        .optionalOneOf(
                                        // @formatter:off
                                        // Bruttobetrag:                     USD               0,22
                                        //     zum Devisenkurs: EUR/USD      1,250200                 EUR               0,15
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("fxGross", "baseCurrency", "termCurrency", "exchangeRate") //
                                                        .match("^Bruttobetrag:[\\s]{1,}[A-Z]{3}[\\s]{1,}(?<fxGross>[\\.,\\d]+).*$") //
                                                        .match("^.*zum Devisenkurs: (?<baseCurrency>[A-Z]{3})\\/(?<termCurrency>[A-Z]{3})[\\s]{1,}(?<exchangeRate>[\\.,\\d]+).*$") //
                                                        .assign((t, v) -> {
                                                            var rate = asExchangeRate(v);
                                                            type.getCurrentContext().putType(rate);

                                                            var fxGross = Money.of(rate.getTermCurrency(), asAmount(v.get("fxGross")));
                                                            var gross = rate.convert(rate.getBaseCurrency(), fxGross);

                                                            checkAndSetGrossUnit(gross, fxGross, t, type.getCurrentContext());
                                                        }))

                        // @formatter:off
                        // Add withHolding tax and set correct gross amount
                        // @formatter:on
                        .optionalOneOf( //
                                        // @formatter:off
                                        // Bruttobetrag:                     USD               0,22
                                        // 15,000 % Quellensteuer            USD               0,03 -
                                        //     zum Devisenkurs: EUR/USD      1,084100                 EUR               4,65
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("fxCurrency", "fxGross", "currencyWithHoldingTax", "withHoldingTax", "baseCurrency", "termCurrency", "exchangeRate") //
                                                        .match("^Bruttobetrag:[\\s]{1,}(?<fxCurrency>[A-Z]{3})[\\s]{1,}(?<fxGross>[\\.,\\d]+).*$") //
                                                        .match("^[\\.,\\d]+ % Quellensteuer[\\s]{1,}(?<currencyWithHoldingTax>[A-Z]{3})[\\s]{1,}(?<withHoldingTax>[\\.,\\d]+) \\-.*$") //
                                                        .match("^.*zum Devisenkurs: (?<baseCurrency>[A-Z]{3})\\/(?<termCurrency>[A-Z]{3})[\\s]{1,}(?<exchangeRate>[\\.,\\d]+).*$") //
                                                        .assign((t, v) -> {
                                                            var rate = asExchangeRate(v);
                                                            type.getCurrentContext().putType(rate);

                                                            var fxWithHoldingTax = Money.of(asCurrencyCode(v.get("currencyWithHoldingTax")), asAmount(v.get("withHoldingTax")));
                                                            var withHoldingTax = rate.convert(rate.getBaseCurrency(), fxWithHoldingTax);

                                                            t.setMonetaryAmount(t.getMonetaryAmount().add(withHoldingTax));

                                                            var fxGross = Money.of(asCurrencyCode(v.get("fxCurrency")), asAmount(v.get("fxGross")));

                                                            checkAndSetGrossUnit(t.getMonetaryAmount(), fxGross, t, type.getCurrentContext());
                                                        }),
                                        // @formatter:off
                                        // 15,000 % Quellensteuer                                     EUR               0,86 -
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("currency", "withHoldingTax") //
                                                        .match("^[\\.,\\d]+ % Quellensteuer[\\s]{1,}(?<currency>[A-Z]{3})[\\s]{1,}(?<withHoldingTax>[\\.,\\d]+) \\-.*$") //
                                                        .assign((t, v) -> {
                                                            var withHoldingTax = Money.of(asCurrencyCode(v.get("currency")), asAmount(v.get("withHoldingTax")));

                                                            if (t.getMonetaryAmount().getCurrencyCode().equals(withHoldingTax.getCurrencyCode()))
                                                                t.setMonetaryAmount(t.getMonetaryAmount().add(withHoldingTax));
                                                        }))

                        // @formatter:off
                        // Subtract Non-refundable withholding tax and set correct gross amount
                        // @formatter:on
                        .optionalOneOf( //
                                        // @formatter:off
                                        // Bruttobetrag:                     USD              50,00
                                        //     zum Devisenkurs: EUR/USD      1,552700                 EUR              27,37
                                        // Die nicht erstattungsfähige Quellensteuer in Höhe von      USD               7,50
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("fxCurrency", "fxGross", "baseCurrency", "termCurrency", "exchangeRate", "currencyWithHoldingTax", "withHoldingTax") //
                                                        .match("^Bruttobetrag:[\\s]{1,}(?<fxCurrency>[A-Z]{3})[\\s]{1,}(?<fxGross>[\\.,\\d]+).*$") //
                                                        .match("^.*zum Devisenkurs: (?<baseCurrency>[A-Z]{3})\\/(?<termCurrency>[A-Z]{3})[\\s]{1,}(?<exchangeRate>[\\.,\\d]+) .*$") //
                                                        .match("^.*nicht erstattungsf.hige Quellensteuer .*[\\s]{1,}(?<currencyWithHoldingTax>[A-Z]{3})[\\s]{1,}(?<withHoldingTax>[\\.,\\d]+).*$") //
                                                        .assign((t, v) -> {
                                                            var rate = asExchangeRate(v);
                                                            type.getCurrentContext().putType(rate);

                                                            var fxWithHoldingTax = Money.of(rate.getTermCurrency(), asAmount(v.get("withHoldingTax")));
                                                            var withHoldingTax = rate.convert(rate.getBaseCurrency(), fxWithHoldingTax);

                                                            t.setMonetaryAmount(t.getMonetaryAmount().subtract(withHoldingTax));

                                                            var fxGross = rate.convert(rate.getTermCurrency(), t.getMonetaryAmount());

                                                            checkAndSetGrossUnit(t.getMonetaryAmount(), fxGross, t, type.getCurrentContext());
                                                        }))

                        // @formatter:off
                        // (Referenz-Nr. 0SID3MHIVFT000ZN).
                        // @formatter:on
                        .section("note").optional() //
                        .match("^\\(Referenz\\-Nr\\. (?<note>.*)\\).*$") //
                        .assign((t, v) -> t.setNote("Ref.-Nr.: " + trim(v.get("note"))))

                        // @formatter:off
                        // zahlbar ab 22.07.2026 Halbjahresdividende
                        // zahlbar ab 15.02.2018                 Quartalsdividende
                        // zahlbar ab 22.04.2013                 Zwischendividende
                        // zahlbar ab 21.03.2023                 Schlussdividende
                        // zahlbar ab 19.10.2017                 monatl. Dividende
                        // @formatter:on
                        .section("note").optional() //
                        .match("^zahlbar ab [\\d]{2}\\.[\\d]{2}\\.[\\d]{4}\\s+" //
                                        + "(?<note>(Quartalsdividende" //
                                        + "|Halbjahresdividende" //
                                        + "|Zwischendividende" //
                                        + "|Schlussdividende" //
                                        + "|monatl\\. Dividende))" //
                                        + ".*$") //
                        .assign((t, v) -> t.setNote(concatenate(t.getNote(), v.get("note"), " | ")))

                        .wrap(TransactionItem::new);

        addTaxesSectionsTransaction(pdfTransaction, type);
        addFeesSectionsTransaction(pdfTransaction, type);
    }

    private void addTaxesTreatmentTransaction()
    {
        final var type = new DocumentType("Steuerliche Behandlung: " //
                        + "(Wertpapierkauf" //
                        + "|Verkauf" //
                        + "|Wertpapierverkauf" //
                        + "|Inl.ndische Dividende" //
                        + "|Inl.ndische Investment\\-Aussch.ttung" //
                        + "|Ausl.ndische Dividende" //
                        + "|Ausl.ndische Investment\\-Aussch.ttung" //
                        + "|Einl.sung" //
                        + "|Einbuchung Sachaussch.ttung" //
                        + "|Vorabpauschale)");
        this.addDocumentTyp(type);

        var block = new Block("^Kundennr\\. .*$");
        type.addBlock(block);

        var pdfTransaction = new Transaction<AccountTransaction>();
        block.set(pdfTransaction);

        pdfTransaction //

                        .subject(() -> new AccountTransaction(AccountTransaction.Type.TAXES))

                        .oneOf( //
                                        // @formatter:off
                                        // Stk.             400 IQIYI INC. ADR  DL-,00001 , WKN / ISIN: A2JGN8  / US46267X1081
                                        //  Zu  Ih r e n G u n s t e n v o r S te u e r n :                                                        E  U   R                         9  .  1   1  0 , 3 5  U S D          1  0.  86 1 , 3  6
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("name", "wkn", "isin", "currency") //
                                                        .match("^Stk\\.[\\-\\s]{1,}[\\.,\\d]+ (?<name>.*), WKN \\/ ISIN: (?<wkn>[A-Z0-9]{6})[\\s]{1,}\\/[\\s]{1,}(?<isin>[A-Z]{2}[A-Z0-9]{9}[0-9]).*$") //
                                                        .match("^[\\s]*Z[\\s]*u[\\s]*I[\\s]*h[\\s]*r[\\s]*e[\\s]*n[\\s]*" //
                                                                        + "(G[\\s]*u[\\s]*n[\\s]*s[\\s]*t[\\s]*e[\\s]*n|L[\\s]*a[\\s]*s[\\s]*t[\\s]*e[\\s]*n)" //
                                                                        + "[\\s]*v[\\s]*o[\\s]*r[\\s]*S[\\s]*t[\\s]*e[\\s]*u[\\s]*e[\\s]*r[\\s]*n[\\s]*:[\\s]{1,}(?:[A-Z][\\s]*){3}[\\s]{1,}[\\.,\\d\\s]+[\\s]{1,}(?<currency>(?:[A-Z][\\s]*){3})[\\-\\s]{1,}[\\.,\\d\\s]+.*$") //
                                                        .assign((t, v) -> {
                                                            v.put("currency", asCurrencyCode(stripBlanks(v.get("currency"))));
                                                            v.put("name", trim(replaceMultipleBlanks(v.get("name"))));

                                                            t.setSecurity(getOrCreateSecurity(v));
                                                        }),
                                        // @formatter:off
                                        // Stk.               8 BAYER AG NA O.N. , WKN / ISIN: BAY001  / DE000BAY0017
                                        //  Zu  Ih r e n G u n s t e n v o r S te u e r n :                                                                                                    E U R             616,1 8
                                        //
                                        // Stk.               8,544 ARERO-WELTFDS-ESG LC , WKN / ISIN: DWS26Y  / LU2114851830
                                        //  Zu  Ih r e n L a s te n  v o r  S te u e r n:
                                        //
                                        // Stk. 0,193 PALANTIR TECHNOLOGIES INC , WKN / ISIN: A2QA4J / US69608A1088
                                        // Zu Ihren Lasten vor Steuern: EUR -25,00
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("name", "wkn", "isin", "currency") //
                                                        .match("^Stk\\.[\\-\\s]{1,}[\\.,\\d]+ (?<name>.*), WKN \\/ ISIN: (?<wkn>[A-Z0-9]{6})[\\s]{1,}\\/[\\s]{1,}(?<isin>[A-Z]{2}[A-Z0-9]{9}[0-9]).*$") //
                                                        .match("^[\\s]*Z[\\s]*u[\\s]*I[\\s]*h[\\s]*r[\\s]*e[\\s]*n[\\s]*" //
                                                                        + "(G[\\s]*u[\\s]*n[\\s]*s[\\s]*t[\\s]*e[\\s]*n|L[\\s]*a[\\s]*s[\\s]*t[\\s]*e[\\s]*n)" //
                                                                        + "[\\s]*v[\\s]*o[\\s]*r[\\s]*S[\\s]*t[\\s]*e[\\s]*u[\\s]*e[\\s]*r[\\s]*n[\\s]*:[\\s]{1,}(?<currency>(?:[A-Z][\\s]*){3})[\\-\\s]{1,}[\\.,\\d\\s]+.*$") //
                                                        .assign((t, v) -> {
                                                            v.put("currency", asCurrencyCode(stripBlanks(v.get("currency"))));
                                                            v.put("name", trim(replaceMultipleBlanks(v.get("name"))));

                                                            t.setSecurity(getOrCreateSecurity(v));
                                                        }),
                                        // @formatter:off
                                        // EUR           5.000 COBA CAM.PART.-ANL.09/15 , WKN / ISIN: CB89VM  / DE000CB89VM3
                                        //  Zu  Ih r e n G u n s t e n v o r S te u e r n :                                                                                                    E U R           6.584,4 5
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("currency", "name", "wkn", "isin") //
                                                        .match("^(?<currency>[A-Z]{3})[\\-\\s]{1,}(?<shares>[\\.,\\d]+) (?<name>.*), WKN \\/ ISIN: (?<wkn>[A-Z0-9]{6})[\\s]{1,}\\/[\\s]{1,}(?<isin>[A-Z]{2}[A-Z0-9]{9}[0-9]).*$") //
                                                        .match("^[\\s]*Z[\\s]*u[\\s]*I[\\s]*h[\\s]*r[\\s]*e[\\s]*n[\\s]*" //
                                                                        + "(G[\\s]*u[\\s]*n[\\s]*s[\\s]*t[\\s]*e[\\s]*n|L[\\s]*a[\\s]*s[\\s]*t[\\s]*e[\\s]*n)" //
                                                                        + "[\\s]*v[\\s]*o[\\s]*r[\\s]*S[\\s]*t[\\s]*e[\\s]*u[\\s]*e[\\s]*r[\\s]*n[\\s]*:[\\s]{1,}(?:[A-Z][\\s]*){3}[\\-\\s]{1,}[\\.,\\d\\s]+.*$") //
                                                        .assign((t, v) -> {
                                                            v.put("currency", asCurrencyCode(stripBlanks(v.get("currency"))));
                                                            v.put("name", trim(replaceMultipleBlanks(v.get("name"))));

                                                            t.setSecurity(getOrCreateSecurity(v));
                                                        }))

                        .oneOf( //
                                        // @formatter:off
                                        // Stk.               8 BAYER AG NA O.N. , WKN / ISIN: BAY001  / DE000BAY0017
                                        // Stk.              -0,049 GOOGLE INC.C      DL-,001 , WKN / ISIN: A110NH  / US38259P7069
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("shares") //
                                                        .match("^Stk\\.[\\-\\s]{1,}(?<shares>[\\.,\\d]+) .*, WKN \\/ ISIN: [A-Z0-9]{6}[\\s]{1,}\\/[\\s]{1,}[A-Z]{2}[A-Z0-9]{9}[0-9].*$") //
                                                        .assign((t, v) -> t.setShares(asShares(v.get("shares")))),
                                        // @formatter:off
                                        // EUR           5.000 COBA CAM.PART.-ANL.09/15 , WKN / ISIN: CB89VM  / DE000CB89VM3
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("shares") //
                                                        .match("^[A-Z]{3}[\\-\\s]{1,}(?<shares>[\\.,\\d]+) .*, WKN \\/ ISIN: [A-Z0-9]{6}[\\s]{1,}\\/[\\s]{1,}[A-Z]{2}[A-Z0-9]{9}[0-9].*$") //
                                                        .assign((t, v) -> {
                                                            // Percentage quotation, workaround for bonds
                                                            var shares = asBigDecimal(v.get("shares"));
                                                            t.setShares(Values.Share.factorize(shares.doubleValue() / 100));
                                                        }))

                        .oneOf( //
                                        // @formatter:off
                                        // Steuerliche Behandlung: Wertpapierkauf Nr. 71112853 vom 02.01.2023
                                        // Steuerliche Behandlung: Wertpapierverkauf Nr. 91023920 vom 06.02.2020
                                        // Steuerliche Behandlung: Verkauf Investmentfonds Nr. 91000684 vom 05.06.2018
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("date") //
                                                        .match("^Steuerliche Behandlung: (Wertpapierkauf|Verkauf|Wertpapierverkauf) .* (?<date>[\\d]{2}.[\\d]{2}.[\\d]{4}).*$") //
                                                        .assign((t, v) -> t.setDateTime(asDate(v.get("date")))),
                                        // @formatter:off
                                        // Die Gutschrift erfolgt mit Valuta 10.02.2020 auf Konto EUR mit der IBAN DE36 9902 2167 9152 6272 27
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("date") //
                                                        .match("^Die Gutschrift erfolgt mit Valuta (?<date>[\\d]{2}.[\\d]{2}.[\\d]{4}).*$") //
                                                        .assign((t, v) -> t.setDateTime(asDate(v.get("date")))),
                                        // @formatter:off
                                        // Die Belastung erfolgt mit Valuta 14.01.2020 auf Konto EUR mit der IBAN XXXXXX
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("date") //
                                                        .match("^Die Belastung erfolgt mit Valuta (?<date>[\\d]{2}.[\\d]{2}.[\\d]{4}).*$") //
                                                        .assign((t, v) -> t.setDateTime(asDate(v.get("date")))),
                                        // @formatter:off
                                        // Steuerliche Behandlung: Vorabpauschale Ausland vom 04.01.2021
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("date") //
                                                        .match("^Steuerliche Behandlung: Vorabpauschale .* (?<date>[\\d]{2}.[\\d]{2}.[\\d]{4}).*$") //
                                                        .assign((t, v) -> t.setDateTime(asDate(v.get("date")))))

                        .optionalOneOf( //
                                        // @formatter:off
                                        // I n v e st m e n t -A u s s c h ü tt un g                                                                                                              E  U   R                         2   .  1  3  1  ,  2   0
                                        // T ei lf re is t e llu n g  (3 0 % )                                                                                                                E_  U_   R_  _  _  _  _  _  _   _  _  _  _  _  _   -_  6_  3_  9_  ,_  3_   6_
                                        // S te u e r b e m e s s u n g s g r u n d la g e  v o r  V er l u s tv e r re c h n u n g                                                                 E  U   R                         1   .  4  9  1  ,  8   4
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("currencyTaxBaseBeforeLossOffset", "grossTaxBaseBeforeLossOffset") //
                                                        .prepareLine(TextUtil::stripBlanksAndUnderscores) //
                                                        .match("^Investment\\-Aussch.ttung(?<currencyTaxBaseBeforeLossOffset>[A-Z]{3})\\-?(?<grossTaxBaseBeforeLossOffset>[\\.,\\d]+)$") //
                                                        .assign((t, v) -> {
                                                            var grossTaxBaseBeforeLossOffset = Money.of(asCurrencyCode(v.get("currencyTaxBaseBeforeLossOffset")), asAmount(v.get("grossTaxBaseBeforeLossOffset")));

                                                            v.getTransactionContext().put(ATTRIBUTE_GROSS_TAX_BASE_BEFORE_LOST_OFFSET, grossTaxBaseBeforeLossOffset);
                                                        }))

                        .oneOf( //
                                        // @formatter:off
                                        // Z u  Ih r e n G u n s t e n v o r S te u e r n :                                                                                                    E U R               0,2 4
                                        //  S te u e rb e m  e ss u n g s g r u n d la g e                                                            E  U   R                                  0 , 2 8
                                        // (angerechnete ausländische Quellensteuer:       EUR               0,04  )
                                        // a b g e f ü h rt e S t e u er n                                                                                                                    _E _U R_ _ _ _ _ _ _ _ _ _ _  _ __ -__0,_0_ _3
                                        // Z u  Ih r e n G u n s t e n n a c h S t e u er n :                                                                                                   E U R               0,2 1
                                        //
                                        // Z u  Ih r e n G u n s t e n v o r S te u e r n :                                                                                                    E U R               2,7 4
                                        // S te u e rb e m e ss u n g s g r u n d la g e                                                            E  U   R                                  3 , 2 2
                                        // (angerechnete ausländische Quellensteuer:       EUR               0,81  )
                                        // a b g e f ü h rt e S t e u er n                                                                                                                    E_ U_ R_ _ _ _ _ _ _ _  _ _ _ _ _ _ _0_,_0_ 0_
                                        // Z u  Ih r e n G u n s t e n n a c h S t e u er n :                                                                                                   E U R               2,7 4
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("currencyBeforeTaxes", "grossBeforeTaxes", "currencyAssessmentBasis", "currencyCreditedForeignWithholdingTax", "creditedForeignWithholdingTax", "grossAssessmentBasis", "currencyDeductedTaxes", "deductedTaxes", "currencyAfterTaxes", "grossAfterTaxes") //
                                                        .prepareLine(TextUtil::stripBlanksAndUnderscores) //
                                                        .match("^ZuIhrenGunstenvorSteuern:(?<currencyBeforeTaxes>[A-Z]{3})\\-?(?<grossBeforeTaxes>[\\.,\\d]+).*$") //
                                                        .match("^Steuerbemessungsgrundlage.*?(?<currencyAssessmentBasis>[A-Z]{3})\\-?(?<grossAssessmentBasis>[\\.,\\d]+).*$") //
                                                        .match("^\\(angerechneteausl.ndischeQuellensteuer:(?<currencyCreditedForeignWithholdingTax>[A-Z]{3})(?<creditedForeignWithholdingTax>[\\.,\\d]+)\\).*$") //
                                                        .match("^abgef.hrteSteuern(?<currencyDeductedTaxes>[A-Z]{3})\\-?(?<deductedTaxes>[\\.,\\d]+).*$") //
                                                        .match("^ZuIhrenGunstennachSteuern:(?<currencyAfterTaxes>[A-Z]{3})\\-?(?<grossAfterTaxes>[\\.,\\d]+).*$") //
                                                        .assign((t, v) -> {
                                                            var grossBeforeTaxes = Money.of(asCurrencyCode(v.get("currencyBeforeTaxes")), asAmount(v.get("grossBeforeTaxes")));
                                                            var grossAssessmentBasis = Money.of(asCurrencyCode(v.get("currencyAssessmentBasis")), asAmount(v.get("grossAssessmentBasis")));
                                                            var creditedForeignWithholdingTax = Money.of(asCurrencyCode(v.get("currencyCreditedForeignWithholdingTax")), asAmount(v.get("creditedForeignWithholdingTax")));
                                                            var deductedTaxes = Money.of(asCurrencyCode(v.get("currencyDeductedTaxes")), asAmount(v.get("deductedTaxes")));
                                                            var grossAfterTaxes = Money.of(asCurrencyCode(v.get("currencyAfterTaxes")), asAmount(v.get("grossAfterTaxes")));

                                                            var totalDeductedTaxes = deductedTaxes.add(creditedForeignWithholdingTax);
                                                            var totalDeductedTaxesFromAmounts = grossAssessmentBasis.subtract(grossAfterTaxes);
                                                            // Use tax base before loss offset if it's higher than regular assessment basis
                                                            if (v.getTransactionContext().get(ATTRIBUTE_GROSS_TAX_BASE_BEFORE_LOST_OFFSET) != null)
                                                            {
                                                                var grossTaxBaseBeforeLostOffset = (Money) v.getTransactionContext().get(ATTRIBUTE_GROSS_TAX_BASE_BEFORE_LOST_OFFSET);
                                                                if (grossTaxBaseBeforeLostOffset.isGreaterThan(grossAssessmentBasis))
                                                                    grossAssessmentBasis = grossTaxBaseBeforeLostOffset;
                                                            }

                                                            // When no German taxes were deducted (e.g. allowances or loss offset), the
                                                            // effective burden is the gap between the assessment basis and the gross amount.
                                                            // When the document-derived figure is higher (e.g. non-creditable foreign
                                                            // withholding exceeds the DTA credit limit), that figure takes precedence.
                                                            var taxes = totalDeductedTaxes;
                                                            if (deductedTaxes.isZero() && grossAssessmentBasis.isGreaterThan(grossBeforeTaxes))
                                                                taxes = grossAssessmentBasis.subtract(grossBeforeTaxes);

                                                            if (totalDeductedTaxesFromAmounts.isGreaterThan(totalDeductedTaxes))
                                                                taxes = totalDeductedTaxesFromAmounts;

                                                            t.setMonetaryAmount(taxes);

                                                            // Store gross amount for transaction context (use higher of the two)
                                                            if (!grossBeforeTaxes.isZero() && grossAssessmentBasis.isGreaterThan(grossBeforeTaxes))
                                                                v.getTransactionContext().put(ATTRIBUTE_GROSS_TAXES_TREATMENT, grossAssessmentBasis);
                                                            else
                                                                v.getTransactionContext().put(ATTRIBUTE_GROSS_TAXES_TREATMENT, grossBeforeTaxes);
                                                        }),
                                        // @formatter:off
                                        //  Zu  Ih r e n G u n s t e n v o r S te u e r n :                                                                                                    E U R               5,0 3
                                        // S  te u e rb e m  e ss u n g s g r u n d la g e v o r V e r lu s tv e r re c h n u n g                  E  U   R                                  6 , 7 1
                                        // a b g e f ü h rt e S t e u er n                                                                                                                    E_ U_ _R _ _ _ _ _ _ _  __ _  _ __ _ _0_,_0 0_
                                        //
                                        //  Zu  Ih r e n G u n s t e n v o r S te u e r n :                                                                                                    E U R             616,1 8
                                        //  S te u e rb e m  e ss u n g s g r u n d la g e v o r V e r lu s tv e r re c h n u n g  ( 1 )                 E    U     R                                         -   2  4 , 8 7
                                        // a b g e f ü h rt e S t e u er n                                                                                                                    E_ _U R_ _ _ _ _ _ _ _ _  __  _ __  __0_,_0 0_
                                        //
                                        // Z u  Ih r e n G u n s t e n v o r S te u e r n :                                                                                                    E U R              31,0 0
                                        // S  te u e rb e m  e ss u n g s g r u n d la g e v o r V e r lu s tv e r re c h n u n g  ( 1 ) (2 2 )     E   U  R                                  0 , 3 1
                                        //  ab g e f ü h rt e S t e u er n                                                                                                                    _E _U R_ _ _ _ _ _ _ _  _ _ _ _ __  __0_,_0 _0
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("currencyBeforeTaxes", "grossBeforeTaxes", "currencyTaxesBaseBeforeLossOffset", "type", "grossTaxesBaseBeforeLossOffset", "currencyDeductedTaxes", "deductedTaxes") //
                                                        .prepareLine(TextUtil::stripBlanksAndUnderscores) //
                                                        .match("^ZuIhren(Gunsten|Lasten)vorSteuern:(?<currencyBeforeTaxes>[A-Z]{3})\\-?(?<grossBeforeTaxes>[\\.,\\d]+).*$") //
                                                        .match("^SteuerbemessungsgrundlagevorVerlustverrechnung(\\(\\d+\\))*(?<currencyTaxesBaseBeforeLossOffset>[A-Z]{3})(?<type>\\-?)(?<grossTaxesBaseBeforeLossOffset>[\\.,\\d]+).*$") //
                                                        .match("^abgef.hrteSteuern(?<currencyDeductedTaxes>[A-Z]{3})\\-?(?<deductedTaxes>[\\.,\\d]+).*$") //
                                                        .assign((t, v) -> {
                                                            var grossBeforeTaxes = Money.of(asCurrencyCode(v.get("currencyBeforeTaxes")), asAmount(v.get("grossBeforeTaxes")));
                                                            var grossTaxesBaseBeforeLossOffset = Money.of(asCurrencyCode(v.get("currencyTaxesBaseBeforeLossOffset")), asAmount(v.get("grossTaxesBaseBeforeLossOffset")));
                                                            var deductedTaxes = Money.of(asCurrencyCode(v.get("currencyDeductedTaxes")), asAmount(v.get("deductedTaxes")));

                                                            // Calculate the taxes
                                                            if (!grossBeforeTaxes.isZero() && grossTaxesBaseBeforeLossOffset.isGreaterThan(grossBeforeTaxes) && !"-".equals(trim(v.get("type"))))
                                                            {
                                                                t.setMonetaryAmount(grossTaxesBaseBeforeLossOffset.subtract(grossBeforeTaxes).add(deductedTaxes));

                                                                // Store in transaction context
                                                                v.getTransactionContext().put(ATTRIBUTE_GROSS_TAXES_TREATMENT, grossTaxesBaseBeforeLossOffset);
                                                            }
                                                            else
                                                            {
                                                                t.setMonetaryAmount(deductedTaxes);
                                                            }
                                                        }),
                                        // @formatter:off
                                        //  Zu  Ih r e n G u n s t e n v o r S te u e r n :                                                        E  U   R                         9  .  1   1  0 , 3 5  U S D          1  0.  86 1 , 3  6
                                        // S  te u e rb e m  e ss u n g s g r u n d la g e ( 1 )                                                     E  U   R                         3  .  0   4  7 , 7 1
                                        //  ab g e f ü h rt e S t e u er n                                                                        E  U   R                           -  8   0  3 , 8 3  U_ _S D_ _ _ _ _ _ _ _  _ _ _ _- _9_ 5_  8__,  3_ 4_
                                        // Umrechnungen zum Devisenkurs       1,192200
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("currencyBeforeTaxes", "grossBeforeTaxes", "fxCurrencyAssessmentBasis", "fxGrossAssessmentBasis", "currencyDeductedTaxes", "deductedTaxes", "exchangeRate") //
                                                        .prepareLine(TextUtil::stripBlanksAndUnderscores) //
                                                        .match("^ZuIhren(Gunsten|Lasten)vorSteuern:[A-Z]{3}[\\.,\\d]+(?<currencyBeforeTaxes>[A-Z]{3})\\-?(?<grossBeforeTaxes>[\\.,\\d]+).*$") //
                                                        .match("^Steuerbemessungsgrundlage(\\(\\d+\\))*(?<fxCurrencyAssessmentBasis>[A-Z]{3})(?<fxGrossAssessmentBasis>[\\.,\\d]+).*$") //
                                                        .match("^abgef.hrteSteuern[A-Z]{3}\\-?[\\.,\\d]+(?<currencyDeductedTaxes>[A-Z]{3})\\-?(?<deductedTaxes>[\\.,\\d]+).*$") //
                                                        .match("^UmrechnungenzumDevisenkurs(?<exchangeRate>[\\.,\\d]+).*$") //
                                                        .assign((t, v) -> {
                                                            var grossBeforeTaxes = Money.of(asCurrencyCode(v.get("currencyBeforeTaxes")), asAmount(v.get("grossBeforeTaxes")));
                                                            var fxGrossAssessmentBasis = Money.of(asCurrencyCode(v.get("fxCurrencyAssessmentBasis")), asAmount(v.get("fxGrossAssessmentBasis")));
                                                            var deductedTaxes = Money.of(asCurrencyCode(v.get("currencyDeductedTaxes")), asAmount(v.get("deductedTaxes")));

                                                            var exchangeRate = asExchangeRate(v.get("exchangeRate"));
                                                            var inverseRate = BigDecimal.ONE.divide(exchangeRate, 10, RoundingMode.HALF_DOWN);

                                                            var grossAssessmentBasis = Money.of(grossBeforeTaxes.getCurrencyCode(), BigDecimal.valueOf(fxGrossAssessmentBasis.getAmount())
                                                                            .multiply(inverseRate).setScale(0, RoundingMode.HALF_UP).longValue());

                                                            // Calculate the taxes and store gross amount
                                                            if (!grossBeforeTaxes.isZero() && grossAssessmentBasis.isGreaterThan(grossBeforeTaxes))
                                                            {
                                                                // Store in transaction context
                                                                v.getTransactionContext().put(ATTRIBUTE_GROSS_TAXES_TREATMENT, grossAssessmentBasis);

                                                                t.setMonetaryAmount(grossAssessmentBasis.subtract(grossBeforeTaxes).add(deductedTaxes));
                                                            }
                                                            else
                                                            {
                                                                // Store in transaction context
                                                                v.getTransactionContext().put(ATTRIBUTE_GROSS_TAXES_TREATMENT, grossBeforeTaxes);

                                                                t.setMonetaryAmount(deductedTaxes);
                                                            }
                                                        }),
                                        // @formatter:off
                                        //  Zu  Ih r e n G u n s t e n v o r S te u e r n :                                                                                                    E U R               4,6 5
                                        // S  te u e rb e m  e ss u n g s g r u n d la g e                                                            E  U   R                                  5 , 4 7
                                        // a b g e f ü h rt e S t e u er n                                                                                                                    _E U_ _R _ _ _ _ _ _ _  __ _ _  _ __-_0_,5_ _8
                                        //
                                        //  Zu  Ih r e n G u n s t e n v o r S te u e r n :                                                                                                    E U R             115,8 6
                                        //  S te u e rb e m  e ss u n g s g r u n d la g e ( 1 )                                                     E  U   R                                8  1 , 1 0
                                        // a b g e f ü h rt e S t e u er n                                                                                                                    E_ U_ _R _ _ _ _ _ _ _  __ _ _ _ -__2_1,__3 9_
                                        //
                                        // Z u  Ih r e n G u n s t e n v o r S te u e r n :                                                                                                    E U R             250,0 1
                                        // S  te u e rb e m  e ss u n g s g r u n d la g e ( 1 )                                                     E  U   R                             -   2  7 , 0 1
                                        // a b g e f ü h rt e S t e u er n                                                                                                                    E_ U_ R_ _ _ _ _ _ _ _  _ _ _ _ _ _ _0_,_0_ 0_
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("currencyBeforeTaxes", "grossBeforeTaxes", "currencyAssessmentBasis", "type", "grossAssessmentBasis", "currencyDeductedTaxes", "deductedTaxes") //
                                                        .prepareLine(TextUtil::stripBlanksAndUnderscores) //
                                                        .match("^ZuIhren(Gunsten|Lasten)vorSteuern:(?<currencyBeforeTaxes>[A-Z]{3})\\-?(?<grossBeforeTaxes>[\\.,\\d]+).*$") //
                                                        .match("^Steuerbemessungsgrundlage(\\(\\d+\\))*(?<currencyAssessmentBasis>[A-Z]{3})(?<type>\\-?)(?<grossAssessmentBasis>[\\.,\\d]+).*$") //
                                                        .match("^abgef.hrteSteuern(?<currencyDeductedTaxes>[A-Z]{3})\\-?(?<deductedTaxes>[\\.,\\d]+).*$") //
                                                        .assign((t, v) -> {
                                                            var grossBeforeTaxes = Money.of(asCurrencyCode(v.get("currencyBeforeTaxes")), asAmount(v.get("grossBeforeTaxes")));
                                                            var grossAssessmentBasis = Money.of(asCurrencyCode(v.get("currencyAssessmentBasis")), asAmount(v.get("grossAssessmentBasis")));
                                                            var deductedTaxes = Money.of(asCurrencyCode(v.get("currencyDeductedTaxes")), asAmount(v.get("deductedTaxes")));

                                                            // Calculate the taxes and store gross amount
                                                            if (!grossBeforeTaxes.isZero() && grossAssessmentBasis.isGreaterThan(grossBeforeTaxes) && !"-".equals(trim(v.get("type"))))
                                                            {
                                                                // Store in transaction context
                                                                v.getTransactionContext().put(ATTRIBUTE_GROSS_TAXES_TREATMENT, grossAssessmentBasis);

                                                                t.setMonetaryAmount(grossAssessmentBasis.subtract(grossBeforeTaxes).add(deductedTaxes));
                                                            }
                                                            else
                                                            {
                                                                // Store in transaction context
                                                                v.getTransactionContext().put(ATTRIBUTE_GROSS_TAXES_TREATMENT, grossBeforeTaxes);

                                                                t.setMonetaryAmount(deductedTaxes);
                                                            }
                                                        }),
                                        // @formatter:off
                                        // Z u  Ih r e n G u n s t e n v o r S te u e r n :                                                                                                    E U R           1.263,0 5
                                        // S  te u e rb e m  e ss u n g s g r u n d la g e                                                            E  U   R                             -   3  8 , 7 2
                                        //  er s ta t te t e S t e ue r n                                                                                                                     E_ U_ R_ _ _ _ _ _ _ _ _  __  _ __ _10_,_8_ 4_
                                        //
                                        // Z  u     I h  r e   n    G  u   n   s  t e   n   v  o  r    S  t e  u   e   r n  :                                                         E  U   R                      1   0  .  5   8  3 , 9 9  U S D           11  .9 5 8 ,  8 5
                                        // S  te u e rb e m  e ss u n g s g r u n d la g e                                                            E  U   R                    -  1   2  .  6   4  4 , 1 7
                                        // e r s ta t te t e S t e ue r n                                                                         E  U   R                         3  .  5   3  9 , 5 8  U_ S_ D_ _ _ _ _ _ _ _  _ __ 3_ ._ _ 9_9 _ 9, _3 _ 7_
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("currencyRefundedTaxes", "refundedTaxes") //
                                                        .prepareLine(TextUtil::stripBlanksAndUnderscores) //
                                                        .match("^ZuIhrenGunstenvorSteuern:[A-Z]{3}\\-?[\\.,\\d]+.*$") //
                                                        .match("^Steuerbemessungsgrundlage(\\(\\d+\\))*[A-Z]{3}\\-?[\\.,\\d]+.*$") //
                                                        .match("^erstatteteSteuern([A-Z]{3}\\-?[\\.,\\d]+)?(?<currencyRefundedTaxes>[A-Z]{3})\\-?(?<refundedTaxes>[\\.,\\d]+)$") //
                                                        .assign((t, v) -> {
                                                            t.setType(AccountTransaction.Type.TAX_REFUND);

                                                            t.setCurrencyCode(asCurrencyCode(v.get("currencyRefundedTaxes")));
                                                            t.setAmount(asAmount(v.get("refundedTaxes")));
                                                    }),
                                        // @formatter:off
                                        // Z u  Ih r e n G u n s t e n v o r S te u e r n :                                                                                                    E U R               1,4 0
                                        // S  te u e rb e m  e ss u n g s g r u n d la g e n a c h V e r lu s t ve r r ec h n u n g  (8 )         E  U  R                                 -  0 , 1 0
                                        // K  ap i ta le r tr a gs t e ue r  ( 8 )                                                                   E  U   R                                  0 , 0 3
                                        // S ol id a ri tä t sz u s c hl a g                                                                      E  U   R                                  0 , 0 0
                                        // K irc h e n s te u e r                                                                              _E  _U   R_  _  _  _   _  _  _   _  _  _  _   _  _  _   _  0_ _, 0_ 0_
                                        // e r s ta t te t e S t e ue r n                                                                                                                     _E _U _R _ _ _ _ _ _ _  __  __  _ _ _0_,__0 _3
                                        //
                                        // Zu Ihren Gunsten vor Steuern: EUR 130,85
                                        // Steuerbemessungsgrundlage nach Verlustverrechnung (8) EUR -4,12
                                        // Kapitalertragsteuer (8) EUR 1,03
                                        // Solidaritätszuschlag EUR 0,05
                                        // Kirchensteuer E_U_R_______________0_,_0_0_
                                        // erstattete Steuern E_U_R_______________1_,_0_8_
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("currencyRefundedTaxes", "refundedTaxes") //
                                                        .prepareLine(TextUtil::stripBlanksAndUnderscores)
                                                        .match("^ZuIhren(Gunsten|Lasten)vorSteuern:(?:[A-Z]){3}\\-?[\\.,\\d]+.*$") //
                                                        .match("^SteuerbemessungsgrundlagenachVerlustverrechnung([\\(\\d\\)]+)?(?:[A-Z]){3}\\-?[\\.,\\d]+.*$") //
                                                        .match("^erstatteteSteuern(?<currencyRefundedTaxes>[A-Z]+)\\-?(?<refundedTaxes>[\\.,\\d]+)$") //
                                                        .assign((t, v) -> {
                                                            t.setType(AccountTransaction.Type.TAX_REFUND);

                                                            t.setCurrencyCode(asCurrencyCode(
                                                                            v.get("currencyRefundedTaxes")));
                                                            t.setAmount(asAmount(v.get("refundedTaxes")));
                                                        }))

                        // @formatter:off
                        // XXXXX XXXXX               R   e  f e  r e  n  z  - N   u mmer:     0 8  I F  L  C  B   P  Y 1000J7B
                        // Steuerliche Behandlung: Vorabpauschale Ausland vom 02.01.2020
                        // @formatter:on
                        .section("note").optional() //
                        .prepareLine(TextUtil::stripBlanksAndUnderscores)
                        .match("^.*Referenz\\-Nummer:(?<note>.*)$")
                        .find("SteuerlicheBehandlung:Vorabpauschale.*") //
                        .assign((t, v) -> {
                            var note = Objects.toString(v.get("note"), "");
                            note = note.substring(0, Math.min(16, note.length()));

                            t.setNote("Vorabpauschale | Ref.-Nr.: " + note);
                        })

                        // @formatter:off
                        // 643  R  e  f e  r e  n  z  - N   u mmer:    2 G   I G   7  N   0  V  BSQ00112
                        // 38342 qSrhP                       R   e  f e  r e  n  z  - Nummer:     1   Z  I L  B  M   LW99T00 0
                        // 04299 Bad BCyPEWXdrf Referenz-Nummer: 0tsYra6xyu5195BC
                        // @formatter:on
                        .section("note").optional() //
                        .prepareLine(TextUtil::stripBlanksAndUnderscores) //
                        .match("^.*Referenz\\-Nummer:(?<note>.*)$")
                        .assign((t, v) -> {
                            var note = Objects.toString(v.get("note"), "");
                            note = note.substring(0, Math.min(16, note.length()));

                            if (t.getType().isCredit())
                                t.setNote(concatenate(t.getNote(), "Ref.-Nr.: " + note, " | "));
                        })

                        .wrap((t, ctx) -> {
                            var item = new TransactionItem(t);

                            // Store attribute in item data map
                            item.setData(ATTRIBUTE_GROSS_TAXES_TREATMENT, ctx.get(ATTRIBUTE_GROSS_TAXES_TREATMENT));

                            if (t.getCurrencyCode() != null && t.getAmount() == 0)
                                ctx.markAsFailure(Messages.MsgErrorTransactionTypeNotSupportedOrRequired);

                            return item;
                        });
    }

    private void addDepositoryFeeTransaction()
    {
        final var type = new DocumentType("Verwahrentgelt", "Finanzreport");
        this.addDocumentTyp(type);

        var pdfTransaction = new Transaction<AccountTransaction>();

        var firstRelevantLine = new Block("^.*Verwahrentgelt.*$");
        type.addBlock(firstRelevantLine);
        firstRelevantLine.set(pdfTransaction);

        pdfTransaction //

                        .subject(() -> new AccountTransaction(AccountTransaction.Type.FEES))

                        // @formatter:off
                        // Abrechnung Verwahrentgelt Xetra Gold, WKN A0S9GB 06.01.2020
                        // @formatter:on
                        .section("name", "wkn") //
                        .match("^.*Verwahrentgelt (?<name>.*), WKN (?<wkn>[A-Z0-9]{6}) (?<date>[\\d]{2}\\.[\\d]{2}\\.[\\d]{4})$") //
                        .assign((t, v) -> {
                            t.setSecurity(getOrCreateSecurity(v));

                            t.setShares(0L);
                        })

                        // @formatter:off
                        // Abrechnung Verwahrentgelt Xetra Gold, WKN A0S9GB 06.01.2020
                        // @formatter:on
                        .section("date") //
                        .match("^.*Verwahrentgelt (?<name>.*), WKN [A-Z0-9]{6} (?<date>[\\d]{2}\\.[\\d]{2}\\.[\\d]{4})$") //
                        .assign((t, v) -> t.setDateTime(asDate(v.get("date"))))

                        // @formatter:off
                        // Die Buchung von 0,01 Euro für den vorherigen Monat erfolgte über das Abrechnungskonto für
                        // den vorherigen Monat mit einem Entgelt in Höhe von 123,45 Euro. Das entspricht 0,0298 %
                        // @formatter:on
                        .section("currency", "amount") //
                        .match("^.*(Buchung|H.he) von (?<amount>[\\.,\\d]+) (?<currency>[A-Za-z\\s\\-\\'\\.,]+).*$") //
                        .assign((t, v) -> {
                            v.put("currency", asCurrencyCode(v.get("currency")));

                            t.setAmount(asAmount(v.get("amount")));
                            t.setCurrencyCode(asCurrencyCode(v.get("currency")));
                        })

                        .optionalOneOf(
                                        // @formatter:off
                                        // Abrechnung Verwahrentgelt Xetra Gold, WKN A0S9GB 06.05.2019
                                        // den vorherigen Monat mit einem Entgelt in Höhe von 123,45 Euro. Das entspricht 0,0298 %
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("note1", "note2") //
                                                        .match("^.* (?<note1>Verwahrentgelt .*), WKN [A-Z0-9]{6} [\\d]{2}\\.[\\d]{2}\\.[\\d]{4}$") //
                                                        .match("^.* (?<note2>[\\.,\\d]+ %)(?! MwSt\\.).*$") //
                                                        .assign((t, v) -> t.setNote(v.get("note1") + " (" + v.get("note2") + ")")),
                                        // @formatter:off
                                        // Abrechnung Verwahrentgelt Xetra Gold, WKN A0S9GB 06.01.2020
                                        // Entgelt von 0,0298 % (0,025 % zzgl. 19 % MwSt.) auf Ihren Wert in der Gattung.
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("note1", "note2") //
                                                        .match("^.* (?<note1>Verwahrentgelt .*), WKN [A-Z0-9]{6} [\\d]{2}\\.[\\d]{2}\\.[\\d]{4}$") //
                                                        .match("^.* (?<note2>[\\.,\\d]+ %).*$") //
                                                        .assign((t, v) -> t.setNote(v.get("note1") + " (" + v.get("note2") + ")")))

                        .wrap(TransactionItem::new);
    }

    private void addFinancialReport()
    {
        final var type = new DocumentType("Finanzreport", (context, lines) -> {
            var pCurrency = Pattern.compile("^Kontow.hrung (?<currency>[A-Z]{3})$");
            var pForeignCurrencyAccount = Pattern.compile("^W.hrungsanlagekonto \\((?<foreignCurrency>[A-Z]{3})\\) .*$");
            var pAccountingBillDate = Pattern.compile("^(?<date>[\\d]{2}\\.[\\d]{2}\\.[\\d]{4}) Kontoabschluss .*$");
            var pStartForeignCurrency = Pattern.compile("^W.hrungsanlagekonto \\([A-Z]{3}\\)$");
            var pEndForeignCurrency = Pattern.compile("^Neuer Saldo .*$");

            var foreignCurrencyAccount = false;
            var startInForeignCurrencyIndex = -1;
            var endInForeignCurrencyIndex = -1;

            for (var i = 0; i < lines.length; i++)
            {
                var line = lines[i];

                switch (line)
                {
                    case "Ihre aktuellen Salden IBAN Saldo in":
                        context.put("currency", asCurrencyCode(lines[i + 1]));
                        break;

                    case "Ihre aktuellen Salden Saldo in":
                        context.put("currency", asCurrencyCode(lines[i + 1].substring(5, 8)));
                        break;

                    default:
                        var mCurrency = pCurrency.matcher(line);
                        if (mCurrency.matches())
                            context.put("currency", asCurrencyCode(mCurrency.group("currency")));

                        var mForeignCurrencyAccount = pForeignCurrencyAccount.matcher(line);
                        if (mForeignCurrencyAccount.matches())
                            context.put("foreignCurrency", asCurrencyCode(mForeignCurrencyAccount.group("foreignCurrency")));

                        var mStartForeignCurrency = pStartForeignCurrency.matcher(line);
                        if (mStartForeignCurrency.matches())
                        {
                            startInForeignCurrencyIndex = i;
                            foreignCurrencyAccount = true;
                        }

                        var mEndForeignCurrency = pEndForeignCurrency.matcher(line);
                        if (mEndForeignCurrency.matches() && foreignCurrencyAccount)
                        {
                            endInForeignCurrencyIndex = i;
                            foreignCurrencyAccount = false;
                        }

                        var mAccountingBillDate = pAccountingBillDate.matcher(line);
                        if (mAccountingBillDate.matches())
                            context.put("accountingBillDate", mAccountingBillDate.group("date"));

                        break;
                }
            }

            if (startInForeignCurrencyIndex != -1)
                context.put("startInForeignCurrency", Integer.toString(startInForeignCurrencyIndex));

            if (endInForeignCurrencyIndex != -1)
                context.put("endInForeignCurrency", Integer.toString(endInForeignCurrencyIndex));
        });
        this.addDocumentTyp(type);

        var removalBlock = new Block("(^|^A)[\\d]{2}\\.[\\d]{2}\\.[\\d]{4} " //
                        + "(Konto.bertrag" //
                        + "|.bertrag" //
                        + "|Lastschrift" //
                        + "|Visa\\-Umsatz" //
                        + "|Auszahlung" //
                        + "|Barauszahlung" //
                        + "|Kartenverf.gun" //
                        + "|Guthaben.bertr" //
                        + "|Devisen" //
                        + "|Wechselgeld\\-).*" //
                        + "\\-[\\.,\\d]+$");
        type.addBlock(removalBlock);
        removalBlock.setMaxSize(3);
        removalBlock.set(new Transaction<AccountTransaction>()

                        .subject(() -> new AccountTransaction(AccountTransaction.Type.REMOVAL))

                        .section("note1", "note2", "amount", "date") //
                        .match("(^|^A)[\\d]{2}\\.[\\d]{2}\\.[\\d]{4} " //
                                        + "(?<note1>Konto.bertrag" //
                                        + "|.bertrag" //
                                        + "|Lastschrift" //
                                        + "|Visa\\-Umsatz" //
                                        + "|Auszahlung" //
                                        + "|Barauszahlung" //
                                        + "|Kartenverf.gun" //
                                        + "|Guthaben.bertr" //
                                        + "|Devisen" //
                                        + "|Wechselgeld\\-)" //
                                        + "(?<note2>.*) " //
                                        + "\\-(?<amount>[\\.,\\d]+)$")
                        .match("^(?<date>[\\d]{2}\\.[\\d]{2}\\.[\\d]{4}).*$") //
                        .assign((t, v) -> {
                            Map<String, String> context = type.getCurrentContext();
                            t.setDateTime(asDate(v.get("date")));
                            t.setAmount(asAmount(v.get("amount")));
                            t.setCurrencyCode(context.get("currency"));

                            // When we recognize a foreign currency account,
                            // we change from currency to foreign currency

                            var hasForeignCurrencyBlock = context.containsKey("startInForeignCurrency")
                                            && context.containsKey("endInForeignCurrency");

                            if (hasForeignCurrencyBlock
                                            && v.getStartLineNumber() >= Integer
                                                            .parseInt(context.get("startInForeignCurrency"))
                                            && v.getEndLineNumber() <= Integer
                                                            .parseInt(context.get("endInForeignCurrency")))
                            {
                                t.setCurrencyCode(context.get("foreignCurrency"));
                            }

                            // Formatting some notes
                            if (v.get("note1").startsWith("Kartenverfügun"))
                                v.put("note", "Kartenverfügung Kartenzahlung");
                            else if (v.get("note2").matches("^(?i).*Wechselgeld\\-.*$"))
                                v.put("note", "Wechselgeld-Sparen");
                            else if (v.get("note2").matches("^(?i).*Uebertrag auf Girokonto.*$"))
                                v.put("note", "Übertrag auf Girokonto");
                            else if (v.get("note2").matches("^(?i).*Uebertrag auf Tagesgeld PLUS\\-Konto.*$"))
                                v.put("note", "Übertrag auf Tagesgeld PLUS-Konto");
                            else if (v.get("note2").matches("^(?i).*Uebertrag auf Visa\\-Karte.*$"))
                                v.put("note", "Übertrag auf Visa-Karte");
                            else
                                v.put("note", v.get("note1"));

                            t.setNote(v.get("note"));
                        })

                        .wrap(TransactionItem::new));

        var depositBlock = new Block("(^|^A)[\\d]{2}\\.[\\d]{2}\\.[\\d]{4} " //
                        + "(Konto.bertrag" //
                        + "|.bertrag" //
                        + "|Guthaben.bertr" //
                        + "|Gutschrift" //
                        + "|Bar" //
                        + "|Visa\\-Kartenabre" //
                        + "|Korrektur Barauszahlung" //
                        + "|.*Lastschr" //
                        + "|.*Sparplan).* " //
                        + "\\+[\\.\\d]+,[\\d]{2}$");
        type.addBlock(depositBlock);
        depositBlock.setMaxSize(3);
        depositBlock.set(new Transaction<AccountTransaction>()

                        .subject(() -> new AccountTransaction(AccountTransaction.Type.DEPOSIT))

                        .section("note1", "note2", "amount", "date") //
                        .match("(^|^A)[\\d]{2}\\.[\\d]{2}\\.[\\d]{4} " //
                                        + "(?<note1>Konto.bertrag" //
                                        + "|.bertrag" //
                                        + "|Guthaben.bertr" //
                                        + "|Gutschrift" //
                                        + "|Bar" //
                                        + "|Visa\\-Kartenabre" //
                                        + "|Korrektur Barauszahlung" //
                                        + "|.*Lastschr" //
                                        + "|.*Sparplan)" //
                                        + "(?<note2>.*) " //
                                        + "\\+(?<amount>[\\.,\\d]+)$") //
                        .match("(^|^A)(?<date>[\\d]{2}\\.[\\d]{2}\\.[\\d]{4}).*$") //
                        .assign((t, v) -> {
                            Map<String, String> context = type.getCurrentContext();
                            t.setDateTime(asDate(v.get("date")));
                            t.setAmount(asAmount(v.get("amount")));
                            t.setCurrencyCode(context.get("currency"));

                            // When we recognize a foreign currency account,
                            // we change from currency to foreign currency

                            var hasForeignCurrencyBlock = context.containsKey("startInForeignCurrency")
                                            && context.containsKey("endInForeignCurrency");

                            if (hasForeignCurrencyBlock
                                            && v.getStartLineNumber() >= Integer
                                                            .parseInt(context.get("startInForeignCurrency"))
                                            && v.getEndLineNumber() <= Integer
                                                            .parseInt(context.get("endInForeignCurrency")))
                            {
                                t.setCurrencyCode(context.get("foreignCurrency"));
                            }

                            // Formatting some notes
                            if (v.get("note2").matches("^(?i).*Uebertrag auf Girokonto.*$"))
                                v.put("note", "Übertrag auf Girokonto");
                            else if (v.get("note2").matches("^(?i).*Uebertrag auf Tagesgeld PLUS\\-Konto.*$"))
                                v.put("note", "Übertrag auf Tagesgeld PLUS-Konto");
                            else if (v.get("note2").matches("^(?i).*Uebertrag auf Visa\\-Karte.*$"))
                                v.put("note", "Übertrag auf Visa-Karte");
                            else if (v.get("note2").matches("^(?i).*Bargeldeinzahlung Karte.*$"))
                                v.put("note", "Bargeldeinzahlung Karte");
                            else if (v.get("note2").matches("^(?i).*Gutschrift aus Bonus\\-Sparen.*$"))
                                v.put("note", "Gutschrift aus Bonus-Sparen");
                            else if (v.get("note2").matches("^(?i).*Gutschr\\. Wechselgeld\\-Sparen.*$"))
                                v.put("note", "Gutschrift Wechselgeld-Sparen");
                            else if (v.get("note1").matches("^(?i).*Visa\\-Kartenabre.*$"))
                                v.put("note", "Visa-Kartenabrechnung");
                            else if (v.get("note1").matches("^(?i).*Lastschr.*$"))
                                v.put("note", "Lastschrift");
                            else if (v.get("note1").matches("^(?i).*Sparplan.*$"))
                                v.put("note", "Sparplan");
                            else
                                v.put("note", v.get("note1"));

                            t.setNote(v.get("note"));
                        })

                        .wrap(TransactionItem::new));

        var feesBlock = new Block("^[\\d]{2}\\.[\\d]{2}\\.[\\d]{4} " //
                        + "(Geb.hren\\/Spesen" //
                        + "|Geb.hr Barauszahlung" //
                        + "|Entgelte(?! Verwahrentgelt)" //
                        + "|Kontof.hrungse" //
                        + "|Auslandsentgelt).*" //
                        + "\\-[\\.,\\d]+$");
        type.addBlock(feesBlock);
        feesBlock.set(new Transaction<AccountTransaction>()

                        .subject(() -> new AccountTransaction(AccountTransaction.Type.FEES))

                        .section("date", "amount", "note") //
                        .match("^[\\d]{2}\\.[\\d]{2}\\.[\\d]{4} " //
                                        + "(?<note>Geb.hren\\/Spesen" //
                                        + "|Geb.hr Barauszahlung" //
                                        + "|Entgelte" //
                                        + "|Kontof.hrungse" //
                                        + "|Auslandsentgelt).*" //
                                        + "\\-(?<amount>[\\.,\\d]+)$") //
                        .match("^(?<date>[\\d]{2}\\.[\\d]{2}\\.[\\d]{4}).*$") //
                        .assign((t, v) -> {
                            Map<String, String> context = type.getCurrentContext();
                            t.setDateTime(asDate(v.get("date")));
                            t.setAmount(asAmount(v.get("amount")));
                            t.setCurrencyCode(context.get("currency"));

                            // Formatting some notes
                            if (v.get("note").startsWith("Kontoführungse"))
                                v.put("note", "Kontoführungsentgelt");

                            t.setNote(v.get("note"));
                        })

                        .wrap(TransactionItem::new));

        var accountingBillFeeBlock = new Block("^Versandpauschale [\\.,\\d]+\\- [A-Z]{3}$");
        type.addBlock(accountingBillFeeBlock);
        accountingBillFeeBlock.set(new Transaction<AccountTransaction>()

                        .subject(() -> new AccountTransaction(AccountTransaction.Type.FEES))

                        .section("note", "amount", "currency") //
                        .match("^(?<note>Versandpauschale) " //
                                        + "(?<amount>[\\.,\\d]+)\\- " //
                                        + "(?<currency>[A-Z]{3})$") //
                        .assign((t, v) -> {
                            Map<String, String> context = type.getCurrentContext();
                            t.setDateTime(asDate(context.get("accountingBillDate")));
                            t.setAmount(asAmount(v.get("amount")));
                            t.setCurrencyCode(asCurrencyCode(v.get("currency")));
                            t.setNote(v.get("note"));
                        })

                        .wrap(TransactionItem::new));

        // @formatter:off
        // 28.09.2018 Kontoabschluss Abschluss Zinsen Kto 000000005EUR +0,14
        // 052/2794 Habenzinsen
        // 0,010% ab 30.06. 0,19 EUR
        // vom 30.06.2018 bis 30.09.2018
        // Kapitalertragsteuer 0,05- EUR
        // Solidaritätszuschlag 0,00 EUR
        //
        // 30.06.2017 Kontoabschluss Abschluss Zinsen Kto 12345678EUR +0,02
        // 30.06.2017 1AA11111A1111 von 31.03.2017 bis 30.06.2017
        // 111/1111 Habenzinsen
        // 0,010% ab 31.03. 0,02 EUR
        // @formatter:on
        var interestBlock = new Block("^[\\d]{2}\\.[\\d]{2}\\.[\\d]{4} Kontoabschluss Abschluss Zinsen.* [\\-|\\+][\\.,\\d]+$");
        type.addBlock(interestBlock);
        interestBlock.set(new Transaction<AccountTransaction>()

                        .subject(() -> new AccountTransaction(AccountTransaction.Type.INTEREST))

                        .section("date", "type", "amount") //
                        .documentContext("currency") //
                        .match("^(?<date>[\\d]{2}\\.[\\d]{2}\\.[\\d]{4}) .* " //
                                        + "(?<type>[\\-|\\+])(?<amount>[\\.,\\d]+)$")
                        .assign((t, v) -> {
                            Map<String, String> context = type.getCurrentContext();

                            // @formatter:off
                            // Is type --> "-" change from INTEREST to INTEREST_CHARGE
                            // @formatter:on
                            if ("-".equals(v.get("type")))
                                t.setType(AccountTransaction.Type.INTEREST_CHARGE);

                            t.setDateTime(asDate(v.get("date")));
                            t.setAmount(asAmount(v.get("amount")));
                            t.setCurrencyCode(context.get("currency"));
                            t.setNote(v.get("note"));
                        })

                        .section("tax", "currency").optional() //
                        .match("^Kapitalertragsteuer (?<tax>[\\.,\\d]+)\\- (?<currency>[A-Z]{3})$")
                        .assign((t, v) -> {
                            var tax = Money.of(asCurrencyCode(v.get("currency")), asAmount(v.get("tax")));
                            t.addUnit(new Unit(Unit.Type.TAX, tax));
                        })

                        .section("tax", "currency").optional() //
                        .match("^Solidarit.tszuschlag (?<tax>[\\.,\\d]+)\\- (?<currency>[A-Z]{3})$")
                        .assign((t, v) -> {
                            var tax = Money.of(asCurrencyCode(v.get("currency")), asAmount(v.get("tax")));
                            t.addUnit(new Unit(Unit.Type.TAX, tax));
                        })

                        .section("tax", "currency").optional() //
                        .match("^Kirchensteuer (?<tax>[\\.,\\d]+)\\- (?<currency>[A-Z]{3})$")
                        .assign((t, v) -> {
                            var tax = Money.of(asCurrencyCode(v.get("currency")), asAmount(v.get("tax")));
                            t.addUnit(new Unit(Unit.Type.TAX, tax));
                        })

                        .section("note").optional()
                        .match("^.*(von|vom) (?<note>[\\d]{2}\\.[\\d]{2}\\.[\\d]{4} bis [\\d]{2}\\.[\\d]{2}\\.[\\d]{4}).*$")
                        .assign((t, v) -> t.setNote(v.get("note")))

                        .wrap(TransactionItem::new));

        // @formatter:off
        // 11.11.2024   Steuerverrechnu                                         -0.01
        // 11.11.2024   ng
        // @formatter:on
        var taxesBlock = new Block("^.*Steuerverrechnu(ng)?.*$");
        type.addBlock(taxesBlock);
        taxesBlock.set(new Transaction<AccountTransaction>()

                        .subject(() -> new AccountTransaction(AccountTransaction.Type.TAX_REFUND))

                        .section("date", "type", "amount") //
                        .match("^(?<date>[\\d]{2}\\.[\\d]{2}\\.[\\d]{4}) " //
                                        + "Steuerverrechnu(ng)? " //
                                        + "(?<type>[\\-|\\+])" //
                                        + "(?<amount>[\\.,\\d]+).*$") //
                        .assign((t, v) -> {
                            Map<String, String> context = type.getCurrentContext();

                            // @formatter:off
                            // Is type --> "-" change from TAX_REFUND to TAXES
                            // @formatter:on
                            if ("-".equals(v.get("type")))
                                t.setType(AccountTransaction.Type.TAXES);

                            t.setDateTime(asDate(v.get("date")));
                            t.setAmount(asAmount(v.get("amount")));
                            t.setCurrencyCode(context.get("currency"));
                            t.setNote("Steuerverrechnung");
                        })

                        .wrap(TransactionItem::new));
    }

    private <T extends Transaction<?>> void addTaxesSectionsTransaction(T transaction, DocumentType type)
    {
        transaction
                        // @formatter:off
                        //                           Transaktionssteuer          : GBP              213,60
                        // @formatter:on
                        .section("currency", "tax").optional() //
                        .match("^.*Transaktionssteuer[\\s]{1,}: (?<currency>[A-Z]{3})[\\s]{1,}(?<tax>[\\.,\\d]+)([\\-\\s]+)?$") //
                        .assign((t, v) -> processTaxEntries(t, v, type))

                        // @formatter:off
                        // Die nicht erstattungsfähige Quellensteuer in Höhe von      USD               7,50
                        // @formatter:on
                        .section("currency", "tax").optional() //
                        .match("^.*nicht erstattungsf.hige Quellensteuer in H.he von[\\s]{1,}(?<currency>[A-Z]{3})[\\s]{1,}(?<tax>[\\.,\\d]+).*$") //
                        .assign((t, v) -> processTaxEntries(t, v, type))

                        // @formatter:off
                        // 25,000 % Kapitalertragsteuer auf  EUR           2.100,00   EUR             525,00 -
                        // @formatter:on
                        .section("currency", "tax").optional() //
                        .match("^.*Kapitalertragsteuer auf[\\s]{1,}[A-Z]{3}[\\s]{1,}[\\.,\\d]+[\\s]{1,}(?<currency>[A-Z]{3})[\\s]{1,}(?<tax>[\\.,\\d]+)([\\-\\s]+)?$") //
                        .assign((t, v) -> processTaxEntries(t, v, type))

                        // @formatter:off
                        //  5,500 % Solidaritätszuschl. auf  EUR             525,00   EUR              28,87 -
                        // @formatter:on
                        .section("currency", "tax").optional() //
                        .match("^.*Solidarit.tszuschl\\. auf[\\s]{1,}[A-Z]{3}[\\s]{1,}[\\.,\\d]+[\\s]{1,}(?<currency>[A-Z]{3})[\\s]{1,}(?<tax>[\\.,\\d]+)([\\-\\s]+)?$") //
                        .assign((t, v) -> processTaxEntries(t, v, type));
    }

    private <T extends Transaction<?>> void addFeesSectionsTransaction(T transaction, DocumentType type)
    {
        transaction
                        // @formatter:off
                        // fremde Spesen                     USD               0,08 -
                        // @formatter:on
                        .section("currency", "fee").optional() //
                        .match("^fremde Spesen[\\s]{1,}(?<currency>[A-Z]{3})[\\s]{1,}(?<fee>[\\.,\\d]+)([\\-\\s]+)?$") //
                        .assign((t, v) -> {
                            if (!type.getCurrentContext().getBoolean("negative"))
                                processFeeEntries(t, v, type);
                        })

                        // @formatter:off
                        //                           Fremde Spesen               : USD               27,90
                        //                           Fremde Spesen               : USD               13,90-
                        // @formatter:on
                        .section("currency", "fee").optional() //
                        .match("^.*Fremde Spesen[\\s]{1,}: (?<currency>[A-Z]{3})[\\s]{1,}(?<fee>[\\.,\\d]+)([\\-\\s]+)?$") //
                        .assign((t, v) -> {
                            if (!type.getCurrentContext().getBoolean("negative"))
                                processFeeEntries(t, v, type);
                        })

                        // @formatter:off
                        //                  0,08000% Maklercourtage              : EUR                0,88-
                        //                           Maklercourtage              : EUR                0,75-
                        // @formatter:on
                        .section("currency", "fee").optional() //
                        .match("^.*Maklercourtage[\\s]{1,}: (?<currency>[A-Z]{3})[\\s]{1,}(?<fee>[\\.,\\d]+)([\\-\\s]+)?$") //
                        .assign((t, v) -> {
                            if (!type.getCurrentContext().getBoolean("negative"))
                                processFeeEntries(t, v, type);
                        })

                        // @formatter:off
                        //                           Abwickl.entgelt Clearstream : EUR                2,90-
                        // @formatter:on
                        .section("currency", "fee").optional() //
                        .match("^.*Abwickl\\.entgelt Clearstream[\\s]{1,}: (?<currency>[A-Z]{3})[\\s]{1,}(?<fee>[\\.,\\d]+)([\\-\\s]+)?$") //
                        .assign((t, v) -> {
                            if (!type.getCurrentContext().getBoolean("negative"))
                                processFeeEntries(t, v, type);
                        })

                        // @formatter:off
                        //                           Variable Börsenspesen       : EUR                3,00
                        // @formatter:on
                        .section("currency", "fee").optional() //
                        .match("^.*Variable B.rsenspesen[\\s]{1,}: (?<currency>[A-Z]{3})[\\s]{1,}(?<fee>[\\.,\\d]+)([\\-\\s]+)?$") //
                        .assign((t, v) -> {
                            if (!type.getCurrentContext().getBoolean("negative"))
                                processFeeEntries(t, v, type);
                        })

                        // @formatter:off
                        //                           Gesamtprovision             : EUR                9,90
                        // @formatter:on
                        .section("currency", "fee").optional() //
                        .match("^.*Gesamtprovision[\\s]{1,}: (?<currency>[A-Z]{3})[\\s]{1,}(?<fee>[\\.,\\d]+)([\\-\\s]+)?$") //
                        .assign((t, v) -> {
                            if (!type.getCurrentContext().getBoolean("negative"))
                                processFeeEntries(t, v, type);
                        })

                        // @formatter:off
                        //                           Börsenplatzabhäng. Entgelt  : EUR                1,50-
                        // @formatter:on
                        .section("currency", "fee").optional() //
                        .match("^.*B.rsenplatzabh.ng\\. Entgelt[\\s]{1,}: (?<currency>[A-Z]{3})[\\s]{1,}(?<fee>[\\.,\\d]+)([\\-\\s]+)?$") //
                        .assign((t, v) -> {
                            if (!type.getCurrentContext().getBoolean("negative"))
                                processFeeEntries(t, v, type);
                        })

                        // @formatter:off
                        //                           Umschreibeentgelt           : EUR                0,95
                        // @formatter:on
                        .section("currency", "fee").optional() //
                        .match("^.*Umschreibeentgelt[\\s]{1,}: (?<currency>[A-Z]{3})[\\s]{1,}(?<fee>[\\.,\\d]+)([\\-\\s]+)?$") //
                        .assign((t, v) -> {
                            if (!type.getCurrentContext().getBoolean("negative"))
                                processFeeEntries(t, v, type);
                        })

                        // @formatter:off
                        //                           Provision                   : EUR                9,90-
                        //                           Provision                   : EUR                0,37
                        // @formatter:on
                        .section("currency", "fee").optional() //
                        .match("^.*Provision[\\s]{1,}: (?<currency>[A-Z]{3})[\\s]{1,}(?<fee>[\\.,\\d]+)([\\-\\s]+)?$") //
                        .assign((t, v) -> {
                            if (!type.getCurrentContext().getBoolean("negative"))
                                processFeeEntries(t, v, type);
                        });
    }

    /**
     * @formatter:off
     * This method performs post-processing on a list transaction items, categorizing and
     * modifying them based on their types and associations. It follows several steps:
     *
     * 1. Filters the input list to isolate taxes treatment transactions, purchase/sale transactions, and dividend transactions.
     * 2. Matches purchase/sale transactions with their corresponding taxes treatment and dividend transactions with their corresponding taxes treatment.
     * 3. Adjusts purchase/sale transactions by adding/subtracting tax amounts, adding tax units, combining source information, appending tax-related notes,
     *    and removing taxes treatment's from the list of items.
     * 4. Adjusts dividend transactions by updating the gross amount if necessary, adding/subtracting tax amounts, adding tax units,
     *    combining source information, appending taxes treatment notes, and removing taxes treatment's from the list of items.
     *
     * The goal of this method is to process transactions and ensure that taxes treatment is accurately reflected
     * in purchase/sale and dividend transactions, making the transaction's more comprehensive and accurate.
     *
     * @param items The list of transaction items to be processed.
     * @return A modified list of transaction items after post-processing.
     * @formatter:on
     */
    @Override
    public void postProcessing(List<Item> items)
    {
        // Filter transactions by taxes treatment's
        var taxesTreatmentList = items.stream() //
                        .filter(TransactionItem.class::isInstance) //
                        .filter(i -> i.getSubject() instanceof AccountTransaction) //
                        .filter(i -> { //
                            var type = ((AccountTransaction) i.getSubject()).getType(); //
                            return type == AccountTransaction.Type.TAXES || type == AccountTransaction.Type.TAX_REFUND; //
                        }) //
                        .toList();

        // Filter transactions by buySell transactions
        var purchaseSaleTransactionList = items.stream() //
                        .filter(BuySellEntryItem.class::isInstance) //
                        .filter(i -> i.getSubject() instanceof BuySellEntry) //
                        .filter(i -> { //
                            var type = ((BuySellEntry) i.getSubject()).getPortfolioTransaction().getType(); //
                            return PortfolioTransaction.Type.SELL.equals(type)
                                            || PortfolioTransaction.Type.BUY.equals(type); //
                        }) //
                        .toList();

        // Filter transactions by dividend transactions
        var dividendTransactionList = items.stream() //
                        .filter(TransactionItem.class::isInstance) //
                        .filter(i -> i.getSubject() instanceof AccountTransaction) //
                        .filter(i -> AccountTransaction.Type.DIVIDENDS //
                                        .equals((((AccountTransaction) i.getSubject()).getType()))) //
                        .toList();

        var purchaseSaleListTaxPairs = matchTransactionPair(purchaseSaleTransactionList, taxesTreatmentList);

        // A taxes treatment belongs to one transaction only: one already
        // paired with a purchase or sale (e.g. a redemption) is not offered
        // to an interest credit or dividend of the same day and security
        var pairedTaxesTreatments = purchaseSaleListTaxPairs.stream() //
                        .map(TransactionTaxesPair::tax) //
                        .filter(Objects::nonNull) //
                        .toList();
        var dividendTaxesTreatmentList = taxesTreatmentList.stream() //
                        .filter(i -> !pairedTaxesTreatments.contains(i)) //
                        .toList();

        var dividendTaxPairs = matchTransactionPair(dividendTransactionList, dividendTaxesTreatmentList);

        applyMissingCurrencyConversionBetweenTaxesAndPurchaseSale(purchaseSaleListTaxPairs);

        // @formatter:off
        // This loop iterates through a list of purchase/sale and tax pairs and processes them.
        //
        // For each pair, it adds/subtracts the tax amount from the purchase/sale transaction's total amount,
        // adds the tax as a tax unit to the purchase/sale transaction, combines source information if needed,
        // appends taxes treatment notes to the purchase/sale transaction, and removes the tax treatment from the 'items' list.
        //
        // It performs these operations when a valid tax transaction is found.
        // @formatter:on
        for (TransactionTaxesPair pair : purchaseSaleListTaxPairs)
        {
            var purchaseSaleTransaction = (BuySellEntry) pair.transaction.getSubject();
            var taxesTransaction = pair.tax() != null ? (AccountTransaction) pair.tax().getSubject() : null;

            if (taxesTransaction != null && taxesTransaction.getType() == AccountTransaction.Type.TAXES)
            {
                if (purchaseSaleTransaction.getPortfolioTransaction().getType().isLiquidation())
                {
                    purchaseSaleTransaction.setMonetaryAmount(purchaseSaleTransaction.getPortfolioTransaction()
                                    .getMonetaryAmount().subtract(taxesTransaction.getMonetaryAmount()));
                }
                else
                {
                    purchaseSaleTransaction.setMonetaryAmount(purchaseSaleTransaction.getPortfolioTransaction()
                                    .getMonetaryAmount().add(taxesTransaction.getMonetaryAmount()));
                }

                purchaseSaleTransaction.getPortfolioTransaction()
                                .addUnit(new Unit(Unit.Type.TAX, taxesTransaction.getMonetaryAmount()));

                purchaseSaleTransaction.setSource(
                                concatenate(purchaseSaleTransaction.getSource(), taxesTransaction.getSource(), "; "));

                purchaseSaleTransaction.setNote(
                                concatenate(purchaseSaleTransaction.getNote(), taxesTransaction.getNote(), " | "));

                ExtractorUtils.fixGrossValueBuySell().accept(purchaseSaleTransaction);

                items.remove(pair.tax());
            }
        }

        // @formatter:off
         // This loop processes a list of dividend and tax pairs, adjusting the gross amount of dividend transactions as needed.
         //
         // For each pair, it checks if there is a corresponding tax transaction. If present, it considers the gross taxes treatment,
         // adjusting the gross amount of the dividend transaction if necessary. If taxes amount is zero and gross taxes treatment
         // is less than the dividend amount, it adjusts the taxes and sets the dividend amount to the gross taxes treatment.
         // If taxes amount is not zero, it sets the dividend amount to the gross taxes treatment and fixes the gross value.
         //
         // If there is no tax transaction, it simply fixes the gross value of the dividend transaction.
         // @formatter:on
        for (TransactionTaxesPair pair : dividendTaxPairs)
        {
            var dividendTransaction = (AccountTransaction) pair.transaction().getSubject();
            var taxesTransaction = pair.tax() != null ? (AccountTransaction) pair.tax().getSubject() : null;

            if (taxesTransaction != null)
            {
                var grossTaxesTreatment = (Money) pair.tax().getData(ATTRIBUTE_GROSS_TAXES_TREATMENT);

                if (grossTaxesTreatment != null)
                {
                    var dividendAmount = dividendTransaction.getMonetaryAmount();
                    var taxesAmount = taxesTransaction.getMonetaryAmount();

                    if (taxesAmount.isZero() && grossTaxesTreatment.isLessThan(dividendAmount))
                    {
                        var adjustedTaxes = dividendAmount.subtract(grossTaxesTreatment);
                        dividendTransaction.addUnit(new Unit(Unit.Type.TAX, adjustedTaxes));
                        dividendTransaction.setMonetaryAmount(grossTaxesTreatment);
                    }
                    else
                    {
                        dividendTransaction.setMonetaryAmount(grossTaxesTreatment);
                    }
                }

                ExtractorUtils.fixGrossValue().accept(dividendTransaction);

                dividendTransaction.setMonetaryAmount(dividendTransaction.getMonetaryAmount() //
                                .subtract(taxesTransaction.getMonetaryAmount()));

                dividendTransaction.addUnit(new Unit(Unit.Type.TAX, taxesTransaction.getMonetaryAmount()));

                dividendTransaction.setSource(
                                concatenate(dividendTransaction.getSource(), taxesTransaction.getSource(), "; "));

                dividendTransaction
                                .setNote(concatenate(dividendTransaction.getNote(), taxesTransaction.getNote(), " | "));

                ExtractorUtils.fixGrossValue().accept(dividendTransaction);

                items.remove(pair.tax());
            }
            else
            {
                ExtractorUtils.fixGrossValue().accept(dividendTransaction);
            }
        }
    }

    /**
     * @formatter:off
     * Matches transactions and taxes treatment's, ensuring unique pairs based on date and security.
     *
     * This method matches transactions and taxes treatment's by creating a Pair consisting of the transaction's
     * date and security. It uses a Set called 'keys' to prevent duplicates based on these Pair keys,
     * ensuring that the same combination of date and security is not processed multiple times.
     * Duplicate transactions for the same security on the same day are avoided.
     *
     * @param transactionList      A list of transactions to be matched.
     * @param taxesTreatmentList   A list of taxes treatment's to be considered for matching.
     * @return A collection of TransactionTaxesPair objects representing matched transactions and taxes treatment's.
     * @formatter:on
     */
    private Collection<TransactionTaxesPair> matchTransactionPair(List<Item> transactionList,
                    List<Item> taxesTreatmentList)
    {
        // Use a Set to prevent duplicates
        Set<Pair<LocalDate, Security>> keys = new HashSet<>();
        Map<Pair<LocalDate, Security>, TransactionTaxesPair> pairs = new HashMap<>();

        // Match identified transactions and taxes treatment's
        transactionList.forEach( //
                        transaction -> {
                            var key = new Pair<>(transaction.getDate().toLocalDate(), transaction.getSecurity());

                            // Prevent duplicates
                            if (keys.add(key))
                                pairs.put(key, new TransactionTaxesPair(transaction, null));
                        } //
        );

        // Iterate through the list of taxes treatment's to match them with
        // transactions
        taxesTreatmentList.forEach( //
                        tax -> {
                            // Check if the taxes treatment has a security
                            if (tax.getSecurity() == null)
                                return;

                            // Create a key based on the taxes treatment date
                            // and security
                            var key = new Pair<>(tax.getDate().toLocalDate(), tax.getSecurity());

                            // Retrieve the TransactionTaxesPair associated with
                            // this key, if it exists
                            var pair = pairs.get(key);

                            // Skip if no transaction is found or if a taxes
                            // treatment already exists
                            if (pair != null && pair.tax() == null)
                                pairs.put(key, new TransactionTaxesPair(pair.transaction(), tax));
                        } //
        );

        return pairs.values();
    }

    /**
     * @formatter:off
     * Resolves missing currency conversions between taxes and purchase/sale transactions based on existing exchange rates.
     *
     * For each TransactionTaxesPair, this method checks for currency mismatches between:
     * - the monetary amount and security currency of the taxes transaction, and
     * - the monetary amount and security currency of the purchase/sale transaction.
     *
     * If either side shows a mismatch, and if the opposite side contains a valid exchange rate,
     * a corresponding GROSS_VALUE unit with the appropriate FX conversion will be added to ensure consistency.
     *
     * This helps ensure that both tax and purchase/sale transactions carry correct currency conversion data
     * when working across multi-currency portfolios.
     *
     * @param purchaseSaleTaxPairs A collection of TransactionTaxesPair objects containing associated taxes and purchase/sale transactions.
     * @formatter:on
     */
    private void applyMissingCurrencyConversionBetweenTaxesAndPurchaseSale(
                    Collection<TransactionTaxesPair> purchaseSaleTaxPairs)
    {
        purchaseSaleTaxPairs.forEach(pair -> {
            if (pair.tax != null && pair.transaction != null)
            {
                var tax = (AccountTransaction) pair.tax.getSubject();
                var purchaseSale = (BuySellEntry) pair.transaction.getSubject();
                var purchaseSalePortfolioTx = purchaseSale.getPortfolioTransaction();

                // Determine currency of monetary amounts and associated
                // securities
                var taxCurrency = tax.getMonetaryAmount().getCurrencyCode();
                var taxSecurityCurrency = tax.getSecurity().getCurrencyCode();

                var purchaseSaleCurrency = purchaseSalePortfolioTx.getMonetaryAmount().getCurrencyCode();
                var purchaseSaleSecurityCurrency = purchaseSalePortfolioTx.getSecurity().getCurrencyCode();

                var taxHasMismatch = !taxCurrency.equals(taxSecurityCurrency);
                var purchaseSaleHasMismatch = !purchaseSaleCurrency.equals(purchaseSaleSecurityCurrency);

                // Proceed only if at least one of the transactions has a
                // currency mismatch
                if (taxHasMismatch || purchaseSaleHasMismatch)
                {
                    var taxAmount = tax.getMonetaryAmount();

                    var taxGrossValue = tax.getUnit(Unit.Type.GROSS_VALUE);
                    var purchaseSaleGrossValue = purchaseSalePortfolioTx.getUnit(Unit.Type.GROSS_VALUE);

                    // If the taxes transaction contains a usable exchange rate,
                    // apply the conversion to the sales transaction. Otherwise,
                    // if the purchase/sales transaction contains a usable
                    // exchange rate,
                    // apply the conversion to the taxes transaction.
                    if (taxGrossValue.isPresent() && taxGrossValue.get().getExchangeRate() != null)
                    {
                        var rate = new ExtrExchangeRate(taxGrossValue.get().getExchangeRate(),
                                        purchaseSaleSecurityCurrency, taxCurrency);
                        var fxGross = rate.convert(purchaseSaleSecurityCurrency,
                                        purchaseSalePortfolioTx.getMonetaryAmount());

                        purchaseSalePortfolioTx.addUnit(new Unit(Unit.Type.GROSS_VALUE,
                                        purchaseSalePortfolioTx.getMonetaryAmount(), fxGross, rate.getRate()));
                    }
                    else if (purchaseSaleGrossValue.isPresent()
                                    && purchaseSaleGrossValue.get().getExchangeRate() != null)
                    {
                        var rate = new ExtrExchangeRate(purchaseSaleGrossValue.get().getExchangeRate(),
                                        purchaseSaleSecurityCurrency, taxCurrency);
                        var fxGross = rate.convert(purchaseSaleSecurityCurrency, taxAmount);

                        tax.addUnit(new Unit(Unit.Type.GROSS_VALUE, taxAmount, fxGross, rate.getRate()));
                    }
                }
            }
        });
    }
}
