---
paths:
 - "name.abuchen.portfolio/src/name/abuchen/portfolio/datatransfer/*/*CSVExtractor.java"
 - "name.abuchen.portfolio.tests/src/name/abuchen/portfolio/datatransfer/*/*CSVExtractorTest.java"
 - "name.abuchen.portfolio.tests/src/name/abuchen/portfolio/datatransfer/*/*.csv"
---

CSV broker importers read the export of one broker. Each has its own package with an `Extractor` implementation, e.g. `datatransfer/traderepublic/TradeRepublicCSVExtractor` and `datatransfer/xtb/XTBCSVExtractor`. Tests and export files are in the package of the same name below `name.abuchen.portfolio.tests/src/name/abuchen/portfolio/datatransfer/`.

These rules do not apply to the generic CSV import in `datatransfer/csv/` (`CSVImporter`, `CSVExtractor`, `BaseCSVExtractor`, the templates in `csv-config.json`), even though the paths above also match `CSVExtractor.java` and `BaseCSVExtractor.java` there. The generic import maps columns the user defines and knows nothing about the bank behind a file.

> **Required:** Whenever these rules are active, the test cases of the modified importer must be reviewed after every change — both for completeness and correct assertions.

The rules for bookings, messages and test assertions are the same as for PDF importers (`pdfextractors.md`). This file names what is specific to CSV and repeats the rules that CSV importers broke in the past.

# Implementation

- Use `TradeRepublicCSVExtractor` as reference for a new broker importer: parse the file, hand each row to a method for its type (`processTrading`, `processCash`, ...), and turn every row into an item.
- Only implement transaction types, columns and formats that occur in a real export. Do not add alternatives for exports you have not seen.
- Labels and error messages that the user sees go into `Messages` and all `messages*.properties` (see `AGENTS.md`).
- Find securities through the `SecurityCache` with the identifiers of the row (ISIN, WKN, ticker). Do not hard-code a mapping from tickers to ISINs.

## Reading the file

- Remove a UTF-8 byte order mark before reading the header. Write it as `"﻿"` in the code, never as an invisible literal.
- commons-csv reports a malformed file (e.g. an unclosed quote) with an `UncheckedIOException`, not with an `IOException`. Catch both and report the file as an error in the `errors` list, with a translated message. A broken file must not abort the import of the other files.
- An error in one row is reported for that row (failure item or entry in `errors`); the other rows are still imported.
- Detect the delimiter only if real exports of the same broker use different ones (e.g. Excel saves a `;` file with `,` in English locales).
- Parse numbers in the format the export uses. Do not convert them with `replace(',', '.')`, which breaks on thousands separators.
- Take date and time as the export states them. Changing how an existing importer reads the time (e.g. converting UTC to local time) moves already imported transactions to another day, and the duplicate detection no longer finds them: ask the maintainer first.

## Bookings

- No row disappears silently. Every row becomes a transaction, a failure item or a `SkippedItem`; a plain `return` without an item is not allowed.
- Rows with a type the importer does not know become failure items that show the type of the export (see `createFailureItem` in `TradeRepublicCSVExtractor`), not exceptions.
- Zero amounts: purchases, inbound deliveries and deposits with `0.00` are never imported. Mark them as failure or skip them with `MsgErrorTransactionTypeNotSupportedOrRequired`. A dividend whose net amount drops to `0.00` because of taxes or fees is a regular dividend.
- A missing amount is not calculated from shares × price. The booked amount of real exports differs from that product (fractional shares, rounding, costs), so mark the row as failure instead.
- Cancellations get `MsgErrorTransactionOrderCancellationUnsupported`, splits `MsgErrorTransactionSplitUnsupported`, rows that are already part of another transaction a specific message (`MsgErrorTransactionIncludedInOtherTransaction` or an importer-specific one). Use `MsgErrorTransactionTypeNotSupportedOrRequired` only for rows that are not needed at all.
- A sale or maturity without shares is a failure item, never a sale of `0` shares.
- Do not use `Math.abs` to normalize amounts: it turns a negative interest payment or a cancelled maturity into a credit. Decide by the sign what the row is.

## Fees and taxes

- Learn from real rows how the export signs fees and taxes. A fee or tax with the sign of a credit is a refund: book it as a separate `FEES_REFUND` or `TAX_REFUND` transaction, not as a cost.
- Pass fees and taxes as positive units of the transaction they belong to. If the transaction type cannot carry them, book them as a separate `FEES` or `TAXES` transaction: only dividends can carry fees, only dividends and interest can carry taxes (`CheckValidTypesAction`). Fees and taxes of a row are never dropped.
- When rows are combined (e.g. a withholding tax with its dividend), match them by security and time, and only if they fit (tax not larger than the gross amount). If the main row fails, import the other row on its own.
- Values derived from another column (e.g. shares from a dividend per share) are only used if the currencies match; otherwise leave them empty.

## Currencies

- A transaction in another currency than its security needs a `GROSS_VALUE` unit with the exchange rate of the export; it must pass `CheckCurrenciesAction`.
- Without an exchange rate in the file, only the fixed rate of subunit currencies may be used (GBX/GBP, ILA/ILS, ZAC/ZAR: `0.01`). Do not use other fixed rates (legacy euro currencies, the AED peg) and do not estimate a rate.

# Testing

- JUnit 4 and the `ExtractorMatchers`, as in `pdfextractors.md`: count block with all six counts, `results.size()` and `new AssertImportActions().check(results, "EUR")`, transaction assertions in the full form with `hasSource(...)` and `hasNote(...)` on lines of their own, dates in the shortest form, `0.00` for zero amounts.
- Run broker importers on their export file with `TestExtractorHelper.runExtractor(extractor, client, getClass(), filename, errors)`.

```java
@Test
public void testTransactionExport01() throws IOException
{
    var client = new Client();
    var extractor = new TradeRepublicCSVExtractor(client);
    var errors = new ArrayList<Exception>();
    var filename = "TransactionExport01.csv";

    var results = TestExtractorHelper.runExtractor(extractor, client, getClass(), filename, errors);

    assertThat(errors, empty());
    assertThat(countSecurities(results), is(39L));
    assertThat(countBuySell(results), is(185L));
    assertThat(countAccountTransactions(results), is(161L));
    assertThat(countAccountTransfers(results), is(0L));
    assertThat(countItemsWithFailureMessage(results), is(1L));
    assertThat(countSkippedItems(results), is(4L));
    assertThat(results.size(), is(39 + 185 + 161 + 4));
    new AssertImportActions().check(results, "EUR");
```

- Export files are real exports. Only personal data (names, account numbers, transaction IDs) is anonymized; columns, their order, number and date formats and the line layout stay as exported. Add only files that cover something new, save them with LF line endings, and write a test for each of them. File names use ASCII only (`ae`, `oe`, `ue`, `ss` for umlauts and `ß`).
- Tests never make up their input: no invented rows, no changed values, no transactions built by hand. A case without a real export is neither implemented nor tested until such an export turns up.
- Exception: a test of the file format may write a variant of a real export file to a temporary file, changing only the format (byte order mark, delimiter, a broken quote), never values or rows. A comment above the test says which format change it makes.

# Before opening a PR

- Recalculate the rows you assert: gross value ± taxes ± fees = amount.
- Compare the result of all export files of the importer before and after the change: only the intended items may differ.
- Run the new or changed tests against the importer without your change: they must fail exactly where the behaviour changed, and nowhere else.
- No trailing whitespace in Java code; keep new code lines within 120 characters.
