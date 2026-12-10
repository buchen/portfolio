package name.abuchen.portfolio.ui.wizards.datatransfer;

import java.text.MessageFormat;
import java.util.List;
import java.util.stream.Collectors;

import name.abuchen.portfolio.datatransfer.Extractor;
import name.abuchen.portfolio.datatransfer.ImportAction;
import name.abuchen.portfolio.datatransfer.ImportAction.Status.Code;
import name.abuchen.portfolio.datatransfer.SecurityCache;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.ui.Messages;

/**
 * Marks the entries whose security matches several existing securities (see
 * {@link SecurityCache.Ambiguity}). The user must choose one of them with "Use
 * existing security".
 */
/* package */ final class AmbiguousSecurityCheck
{
    private AmbiguousSecurityCheck()
    {
    }

    /**
     * The security is a placeholder for several existing securities. It must
     * not be imported as a new security unless only the ticker symbol matches.
     */
    /* package */ static void checkSecurity(ExtractedEntry entry, List<ExtractedEntry> entries)
    {
        var ambiguity = getAmbiguity(entry);
        if (ambiguity == null)
            return;

        // the user already chose an existing security
        if (entries.stream().anyMatch(e -> e.getSecurityDependency() == entry && e.getSecurityOverride() != null))
            return;

        entry.addStatus(new ImportAction.Status(ambiguity.isNewSecurityAllowed() ? Code.WARNING : Code.ERROR,
                        getMessage(ambiguity)));
    }

    /**
     * Explains why a transaction is not imported as long as the user has not
     * chosen its security. Call after all securities have been checked.
     */
    /* package */ static void checkTransaction(ExtractedEntry entry)
    {
        var dependency = entry.getSecurityDependency();
        if (dependency == null || entry.getSecurityOverride() != null || dependency.isImported())
            return;

        var ambiguity = getAmbiguity(dependency);
        if (ambiguity != null)
            entry.addStatus(new ImportAction.Status(Code.WARNING, getMessage(ambiguity)));
    }

    /**
     * Prices carry no currency of their own. If the user chose an existing
     * security with a different currency than the extracted security, the
     * prices might be in the wrong currency: the user must confirm them.
     */
    /* package */ static void checkPriceCurrency(ExtractedEntry entry)
    {
        var dependency = entry.getSecurityDependency();
        var chosen = entry.getSecurityOverride();
        if (!(entry.getItem() instanceof Extractor.SecurityPriceItem) || dependency == null || chosen == null)
            return;

        var extractedCurrency = dependency.getItem().getSecurity().getCurrencyCode();
        var chosenCurrency = chosen.getCurrencyCode();
        if (extractedCurrency != null && chosenCurrency != null && !extractedCurrency.equals(chosenCurrency))
            entry.addStatus(new ImportAction.Status(Code.WARNING, MessageFormat
                            .format(Messages.MsgCheckPriceCurrencyDiffers, extractedCurrency, chosenCurrency)));
    }

    /**
     * Returns the security entry of a transaction if its security matches
     * several existing securities.
     */
    /* package */ static ExtractedEntry getAmbiguousSecurityDependency(ExtractedEntry entry)
    {
        var dependency = entry.getSecurityDependency();
        return dependency != null && getAmbiguity(dependency) != null ? dependency : null;
    }

    /* package */ static SecurityCache.Ambiguity getAmbiguity(ExtractedEntry entry)
    {
        return entry.getItem() instanceof Extractor.SecurityItem securityItem ? securityItem.getAmbiguity() : null;
    }

    /**
     * Returns the name with the currency, e.g. to tell a listing in EUR from
     * one in USD.
     */
    /* package */ static String getLabelWithCurrency(Security security)
    {
        return security.getCurrencyCode() != null
                        ? MessageFormat.format(Messages.LabelWithQualifier, security.getName(),
                                        security.getCurrencyCode())
                        : security.getName();
    }

    /* package */ static String getMessage(SecurityCache.Ambiguity ambiguity)
    {
        var candidates = ambiguity.candidates().stream().map(AmbiguousSecurityCheck::getLabelWithCurrency)
                        .collect(Collectors.joining(", ")); //$NON-NLS-1$

        // the menu label without the trailing ellipsis
        var menuLabel = Messages.LabelUseExistingSecurity //
                        .replaceAll("(\\.\\.\\.|\u2026)$", ""); //$NON-NLS-1$ //$NON-NLS-2$

        return MessageFormat.format(ambiguity.isNewSecurityAllowed() ? Messages.MsgCheckSecurityPossiblyExisting
                        : Messages.MsgCheckSecurityAmbiguous, candidates, menuLabel);
    }
}
