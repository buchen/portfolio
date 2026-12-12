package name.abuchen.portfolio.datatransfer.pdf;

import static name.abuchen.portfolio.util.TextUtil.trim;

import name.abuchen.portfolio.datatransfer.ExtractorUtils;
import name.abuchen.portfolio.datatransfer.pdf.PDFParser.Block;
import name.abuchen.portfolio.datatransfer.pdf.PDFParser.DocumentType;
import name.abuchen.portfolio.datatransfer.pdf.PDFParser.Transaction;
import name.abuchen.portfolio.model.BuySellEntry;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.PortfolioTransaction;
import name.abuchen.portfolio.money.Values;

@SuppressWarnings("nls")
public class MeDirectBankPlcPDFExtractor extends AbstractPDFExtractor
{
    public MeDirectBankPlcPDFExtractor(Client client)
    {
        super(client);

        addBankIdentifier("MeDirect Bank");

        addBuySellTransaction();
    }

    @Override
    public String getLabel()
    {
        return "MeDirect Bank (Malta) PLC";
    }

    private void addBuySellTransaction()
    {
        final var type = new DocumentType("(Transactiebevestiging|Confirmation de la transaction)");
        this.addDocumentTyp(type);

        var pdfTransaction = new Transaction<BuySellEntry>();

        var firstRelevantLine = new Block("^(In overeenstemming met uw instructies hebben wij de|Conformément à vos instructions, nous avons exécuté).*$");
        type.addBlock(firstRelevantLine);
        firstRelevantLine.set(pdfTransaction);

        pdfTransaction //

                        .subject(() -> new BuySellEntry(PortfolioTransaction.Type.BUY))

                        // Is type --> "Verkoop" change from BUY to SELL
                        .section("type").optional() //
                        .match("^(?<type>Verkoop) .* [A-Z]{2}[A-Z0-9]{9}[0-9].*$") //
                        .assign((t, v) -> {
                            if ("Verkoop".equals(v.get("type")))
                                t.setType(PortfolioTransaction.Type.SELL);
                        })

                        .oneOf( //
                                        // @formatter:off
                                        // Verkoop UT0001234508 FR0010135103 CARMIGNAC 1.03 € 667,16 € 687,17
                                        // Koop UT0003175054 LU0432616737 INVESCO FUNDS - 38.879 € 17,49 € 679,99
                                        // PATRIMOINE A EUR
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("name", "isin", "currency", "nameContinued") //
                                                        .match("^(Koop|Verkoop) .* (?<isin>[A-Z]{2}[A-Z0-9]{9}[0-9]) (?<name>.*) [\\.,\\d]+ (?<currency>\\p{Sc}) [\\.,\\d]+ \\p{Sc} [\\.,\\d]+$") //
                                                        .match("^(?<nameContinued>.*)$") //
                                                        .assign((t, v) -> t.setSecurity(getOrCreateSecurity(v))),
                                        // @formatter:off
                                        // Acheter ORD000969114 IE0003XJA0J9 AMUNDI PRIME 2 12, 34 24, 67 €
                                        // ALL COUNTRY
                                        // WORLD UCITS
                                        // ETF ACC
                                        // Montant 24, 67 €
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("name", "isin", "currency", //
                                                                        "name1", "name2", "name3") //
                                                        .match("^Acheter .* (?<isin>[A-Z]{2}[A-Z0-9]{9}[0-9]) (?<name>.*) [\\.,\\d]+ [\\.\\d]+, [\\d]{2} [\\.\\d\\s]+,[\\s]?[\\d]{2} (?<currency>\\p{Sc})$") //
                                                        .match("^(?!Montant )(?<name1>.*)$") //
                                                        .match("^(?!Montant )(?<name2>.*)$") //
                                                        .match("^(?!Montant )(?<name3>.*)$") //
                                                        .match("^Montant [\\.\\d\\s]+,[\\s]?[\\d]{2} \\p{Sc}$") //
                                                        .assign((t, v) -> {
                                                            v.put("nameContinued", trim(v.get("name1")) + " " //
                                                                            + trim(v.get("name2")) + " " //
                                                                            + trim(v.get("name3")));
                                                            t.setSecurity(getOrCreateSecurity(v));
                                                        }),
                                        section -> section //
                                                        .attributes("name", "isin", "currency", "name1", "name2") //
                                                        .match("^Acheter .* (?<isin>[A-Z]{2}[A-Z0-9]{9}[0-9]) (?<name>.*) [\\.,\\d]+ [\\.\\d]+, [\\d]{2} [\\.\\d\\s]+,[\\s]?[\\d]{2} (?<currency>\\p{Sc})$") //
                                                        .match("^(?!Montant )(?<name1>.*)$") //
                                                        .match("^(?!Montant )(?<name2>.*)$") //
                                                        .match("^Montant [\\.\\d\\s]+,[\\s]?[\\d]{2} \\p{Sc}$") //
                                                        .assign((t, v) -> {
                                                            v.put("nameContinued", trim(v.get("name1")) + " " //
                                                                            + trim(v.get("name2")));
                                                            t.setSecurity(getOrCreateSecurity(v));
                                                        }),
                                        section -> section //
                                                        .attributes("name", "isin", "currency", "nameContinued") //
                                                        .match("^Acheter .* (?<isin>[A-Z]{2}[A-Z0-9]{9}[0-9]) (?<name>.*) [\\.,\\d]+ [\\.\\d]+, [\\d]{2} [\\.\\d\\s]+,[\\s]?[\\d]{2} (?<currency>\\p{Sc})$") //
                                                        .match("^(?!Montant )(?<nameContinued>.*)$") //
                                                        .match("^Montant [\\.\\d\\s]+,[\\s]?[\\d]{2} \\p{Sc}$") //
                                                        .assign((t, v) -> t.setSecurity(getOrCreateSecurity(v))))

                        .optionalOneOf( //
                                        // @formatter:off
                                        // Verkoop UT0001234508 FR0010135103 CARMIGNAC 1.03 € 667,16 € 687,17
                                        // Koop UT0003175054 LU0432616737 INVESCO FUNDS - 38.879 € 17,49 € 679,99
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("shares") //
                                                        .match("^(Koop|Verkoop) .* [A-Z]{2}[A-Z0-9]{9}[0-9] .* (?<shares>[\\.,\\d]+) \\p{Sc} [\\.,\\d]+ \\p{Sc} [\\.,\\d]+$") //
                                                        .assign((t, v) -> t.setShares(asShares(v.get("shares")))),
                                        // @formatter:off
                                        // Acheter ORD000969114 IE0003XJA0J9 AMUNDI PRIME 2 12, 34 24, 67 €
                                        // Acheter ORD001169125 IE0003XJA0J9 AMUNDI PRIME 103 12, 88 1 327,05 €
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("shares") //
                                                        .match("^Acheter .* [A-Z]{2}[A-Z0-9]{9}[0-9] .* (?<shares>[\\.,\\d]+) [\\.\\d]+, [\\d]{2} [\\.\\d\\s]+,[\\s]?[\\d]{2} \\p{Sc}$") //
                                                        .assign((t, v) -> t.setShares(asShares(v.get("shares")))))

                        // @formatter:off
                        // 18-02-2020 - 09:06:19.000000 (UTC) XOFF N/A
                        // 21-05-2026 - 09:31:58.052 (CET) XETR Limite
                        // @formatter:on
                        .section("date", "time") //
                        .match("^(?<date>[\\d]{2}-[\\d]{2}-[\\d]{4}) \\- (?<time>[\\d]{2}\\:[\\d]{2}\\:[\\d]{2}).*$") //
                        .assign((t, v) -> t.setDate(asDate(v.get("date"), v.get("time"))))

                        .oneOf( //
                                        // @formatter:off
                                        // Totaal € 684,46
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("currency", "amount") //
                                                        .match("^Totaal (?<currency>\\p{Sc}) (?<amount>[\\.,\\d]+)$") //
                                                        .assign((t, v) -> {
                                                            t.setCurrencyCode(asCurrencyCode(v.get("currency")));
                                                            t.setAmount(asAmount(v.get("amount")));
                                                        }),
                                        // @formatter:off
                                        // Total en EUR 24, 70 €
                                        // Total en EUR 1 328,64 €
                                        // @formatter:on
                                        section -> section //
                                                        .attributes("currency", "amount") //
                                                        .match("^Total en (?<currency>[A-Z]{3}) (?<amount>[\\.\\d\\s]+,[\\s]?[\\d]{2}) \\p{Sc}$") //
                                                        .assign((t, v) -> {
                                                            t.setCurrencyCode(asCurrencyCode(v.get("currency")));
                                                            t.setAmount(asAmount(v.get("amount")));
                                                        }))

                        // @formatter:off
                        // Verkoop UT0001234508 FR0010135103 CARMIGNAC 1.03 € 667,16 € 687,17
                        // Koop UT0003175054 LU0432616737 INVESCO FUNDS - 38.879 € 17,49 € 679,99
                        // Acheter ORD000969114 IE0003XJA0J9 AMUNDI PRIME 2 12, 34 24, 67 €
                        // @formatter:on
                        .section("note").optional() //
                        .match("^(Koop|Verkoop|Acheter) (?<note>.*) [A-Z]{2}[A-Z0-9]{9}[0-9].*$") //
                        .assign((t, v) -> t.setNote("Ref.-Nr.: " + trim(v.get("note"))))

                        .wrap(BuySellEntryItem::new);

        addTaxesSectionsTransaction(pdfTransaction, type);
        addFeesSectionsTransaction(pdfTransaction, type);
    }

    private <T extends Transaction<?>> void addTaxesSectionsTransaction(T transaction, DocumentType type)
    {
        transaction //

                        // The cost breakdown on page two lists this amount as TOB (Belgian stock exchange tax)
                        // @formatter:off
                        //    Frais et taxes de bourse 0, 03 €
                        // @formatter:on
                        .section("tax", "currency").optional() //
                        .match("^[\\s]*Frais et taxes de bourse (?<tax>[\\.\\d\\s]+,[\\s]?[\\d]{2}) (?<currency>\\p{Sc})$") //
                        .assign((t, v) -> processTaxEntries(t, v, type));
    }

    private <T extends Transaction<?>> void addFeesSectionsTransaction(T transaction, DocumentType type)
    {
        transaction //

                        // @formatter:off
                        // MeDirect Commissie € 0,00
                        // @formatter:on
                        .section("currency", "fee").optional() //
                        .match("^MeDirect Commissie (?<currency>\\p{Sc}) (?<fee>[\\.,\\d]+)$") //
                        .assign((t, v) -> processFeeEntries(t, v, type))

                        // @formatter:off
                        // Wisselkosten en belastingen € 2,71
                        // @formatter:on
                        .section("currency", "fee").optional() //
                        .match("^Wisselkosten en belastingen (?<currency>\\p{Sc}) (?<fee>[\\.,\\d]+)$") //
                        .assign((t, v) -> processFeeEntries(t, v, type))

                        // @formatter:off
                        //    MeDirect commission 0, 00 €
                        // @formatter:on
                        .section("fee", "currency").optional() //
                        .match("^[\\s]*MeDirect commission (?<fee>[\\.\\d\\s]+,[\\s]?[\\d]{2}) (?<currency>\\p{Sc})$") //
                        .assign((t, v) -> processFeeEntries(t, v, type));
    }

    @Override
    protected long asAmount(String value)
    {
        // French documents put a space after the decimal comma, e.g. "732, 22"
        return ExtractorUtils.convertToNumberLong(value, Values.Amount, "de", "DE");
    }

    @Override
    protected long asShares(String value)
    {
        return ExtractorUtils.convertToNumberLong(value, Values.Share, "en", "US");
    }
}
