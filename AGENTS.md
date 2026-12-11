# Repository Guidelines

## Project Structure & Module Organization

This repository is an Eclipse RCP application built as modular OSGi bundles. Use `portfolio-app/` as the Maven/Tycho entry point. Core business logic lives in `name.abuchen.portfolio/src/`, UI code in `name.abuchen.portfolio.ui/src/`, shared test helpers in `name.abuchen.portfolio.junit/`, core tests in `name.abuchen.portfolio.tests/src/`, REST API tests in `name.abuchen.portfolio.rest.tests/`, and UI tests in `name.abuchen.portfolio.ui.tests/`. Packaging and installers are under `portfolio-product/`; target platform definitions live in `portfolio-target-definition/`. Docs and contributor references live in `docs/` and `CONTRIBUTING.md`.

## Build, Test, and Development Commands

Set `JAVA_HOME` to a Java 21 JDK before building.

- `mvn -f portfolio-app/pom.xml clean verify`: full CI-style Maven/Tycho build.
- `mvn -f portfolio-app/pom.xml clean verify -Plocal-dev`: faster local build; skips coverage, Checkstyle, and translation-related checks.
- `mvn -f portfolio-app/pom.xml verify -Plocal-dev -o -pl :portfolio-target-definition,:name.abuchen.portfolio.pdfbox1,:name.abuchen.portfolio.pdfbox3,:name.abuchen.portfolio,:name.abuchen.portfolio.junit,:name.abuchen.portfolio.tests -am -amd`: run core tests offline.
- `mvn -f portfolio-app/pom.xml verify -Plocal-dev -o -pl :portfolio-target-definition,:name.abuchen.portfolio.pdfbox1,:name.abuchen.portfolio.pdfbox3,:name.abuchen.portfolio,:name.abuchen.portfolio.junit,:name.abuchen.portfolio.tests -am -amd -Dtest=<fully.qualified.CoreTestClass>`: run one core test class, for example `... -Dtest=name.abuchen.portfolio.datatransfer.pdf.baaderbank.BaaderBankPDFExtractorTest`.
- `mvn -f portfolio-app/pom.xml verify -Plocal-dev -o -pl :portfolio-target-definition,:name.abuchen.portfolio.pdfbox1,:name.abuchen.portfolio.pdfbox3,:name.abuchen.portfolio,:name.abuchen.portfolio.rest,:name.abuchen.portfolio.bootstrap,:name.abuchen.portfolio.ui,:name.abuchen.portfolio.junit,:name.abuchen.portfolio.ui.tests -am -amd -Dtest=<fully.qualified.UITestClass>`: run one UI test class. Include `:name.abuchen.portfolio.rest` and `:name.abuchen.portfolio.bootstrap` because `name.abuchen.portfolio.ui` requires those OSGi bundles and Tycho does not infer it from `-Dtest`.
- `mvn -f portfolio-app/pom.xml verify -Plocal-dev -o -pl :portfolio-target-definition,:name.abuchen.portfolio.pdfbox1,:name.abuchen.portfolio.pdfbox3,:name.abuchen.portfolio,:name.abuchen.portfolio.junit,:name.abuchen.portfolio.rest,:name.abuchen.portfolio.rest.tests -am -amd`: run the REST API tests. `name.abuchen.portfolio.rest.tests` is a fragment of `name.abuchen.portfolio.rest`; add `-Dtest=<fully.qualified.RestTestClass>` to run one class.
- To compile without running tests, use `clean compile` with the same `-pl` list, leaving out the test bundles (`.junit`, `.tests`, `.rest.tests`, `.ui.tests`).

Eclipse is the preferred IDE for launching the RCP app and JUnit Plug-in Tests.

## Coding Style & Naming Conventions

Follow the existing Eclipse formatter and organize imports automatically. Use Java 21 features conservatively; prefer `var` for obvious local types. Keep package names lowercase and mirror the existing bundle structure. Name tests `*Test.java`; PDF importer pairs should follow `BankNamePDFExtractor.java` and `BankNamePDFExtractorTest.java`. Do not mass-reformat unrelated files. For PDF extractor sources, preserve manual alignment and use `@formatter:off` only where necessary.

## Comments

Comment the *why* the code cannot say: a workaround, a side effect, an ordering constraint, a surprise from SWT, Eclipse, or a bank's document format. One line; link the issue for the rest. Names and types carry the *what*. Write Javadoc only for a contract the signature hides (units, sign, null, threading).

Comments describe the code as it stands, not the change. The history belongs in the commit message.

Leave existing comments alone unless your change makes them wrong. In reviews, flag comments that restate the code or narrate the change.

## Externalized Strings

- Externalize user-visible text to `Messages` and translate it into every `messages_xx.properties`, in any bundle. That means labels, columns, menus, dialogs, tooltips, and error messages that reach a dialog or the error log view. This also holds inside a class annotated `@SuppressWarnings("nls")`, where the compiler does not flag it.
- Mark literals that are not visible: keys, identifiers, regular expressions, formats, log-only diagnostics, messages of internal exceptions. This applies in `name.abuchen.portfolio`, `.ui`, and `.bootstrap`, where the compiler warns. `rest` exposes an API and does not translate keys.
  - Up to about three literals: `//$NON-NLS-n$` on each line.
  - More: `@SuppressWarnings("nls")` on the narrowest method, field, or class that covers them.
  - Class level is fine for importers (`AbstractPDFExtractor` subclasses, `IBFlexStatementExtractor`, `XTBCSVExtractor`), key or enum tables (`FieldCode`), and test classes.
- Unmarked literals are fine while work is in progress. When you hand work back, and in every review, each literal in the changed code is either translated or marked as not visible.
- Leave existing suppressions, markers, and untranslated text alone unless your edit makes one wrong (for example, a marked literal becomes visible text). If code you change contains visible text that is untranslated on purpose, keep it as is and name it in your summary.

## Testing Guidelines

Add or update tests for any business logic change, especially in `name.abuchen.portfolio`. Core coverage belongs in `name.abuchen.portfolio.tests`; UI behavior belongs in `name.abuchen.portfolio.ui.tests`. Prefer focused regression tests over broad fixture churn. If changing importers, include realistic sanitized samples and matching extractor tests.

Rules for importers: PDF importers follow `.claude/rules/pdfextractors.md`, CSV broker importers (e.g. `TradeRepublicCSVExtractor`) follow `.claude/rules/csvextractors.md`; the generic CSV import in `datatransfer/csv/` has no rules file. Read the matching file before changing or reviewing an importer.
