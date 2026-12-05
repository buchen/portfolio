package name.abuchen.portfolio.datatransfer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import name.abuchen.portfolio.datatransfer.Extractor.Item;
import name.abuchen.portfolio.datatransfer.Extractor.SecurityItem;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Security;

/**
 * Finds the security of an imported document in the client.
 * <p/>
 * A security is a candidate if at least one identifier (ISIN, WKN, ticker
 * symbol) matches the document and no identifier contradicts it. If several
 * securities are equally plausible, the cache does not guess. It returns a
 * placeholder security which carries the candidates (see
 * {@link #getAmbiguity(Security)}) and the user picks the security in the
 * import dialog.
 */
public class SecurityCache
{
    /**
     * Securities of the client which match an imported document equally well.
     *
     * @param candidates
     *            the matching securities
     * @param isNewSecurityAllowed
     *            true if only the ticker symbol matches while the document
     *            carries an ISIN or WKN unknown to these securities. Then the
     *            user may also import the placeholder as a new security.
     */
    public record Ambiguity(List<Security> candidates, boolean isNewSecurityAllowed)
    {
    }

    private enum Match
    {
        NONE, TICKER_ONLY, FULL
    }

    private record Identifiers(String isin, String wkn, String ticker)
    {
    }

    /**
     * Identifies a placeholder. The set compares the candidates by identity
     * because {@link Security} does not override equals and hashCode. If only
     * the ticker symbol matches, documents with different ISIN or WKN must not
     * share the placeholder, because the user may import it as a new security.
     */
    private record AmbiguityKey(Set<Security> candidates, boolean isNewSecurityAllowed, String isin, String wkn)
    {
    }

    /**
     * German ISINs are built from the WKN: DE000 + WKN + check digit.
     */
    private static final Pattern GERMAN_ISIN = Pattern.compile("^DE000([A-Z0-9]{6})[0-9]$"); //$NON-NLS-1$

    private final Client client;

    private final Map<String, List<Security>> isinIndex = new HashMap<>();
    private final Map<String, List<Security>> wknIndex = new HashMap<>();
    private final Map<String, List<Security>> tickerIndex = new HashMap<>();
    private final Map<String, List<Security>> nameIndex = new HashMap<>();

    private final Set<Security> created = new HashSet<>();
    private final Map<Security, Ambiguity> ambiguities = new HashMap<>();
    private final Map<AmbiguityKey, Security> placeholders = new HashMap<>();

    public SecurityCache(Client client) // NOSONAR
    {
        this.client = client;

        for (Security security : client.getSecurities())
        {
            index(security, true);

            if (security.getName() != null && !security.getName().isEmpty())
                add(nameIndex, security.getName(), security);
        }
    }

    private void index(Security security, boolean includeTicker)
    {
        add(isinIndex, normalize(security.getIsin()), security);
        add(wknIndex, effectiveWkn(security.getWkn(), security.getIsin()), security);

        if (includeTicker)
            add(tickerIndex, normalize(security.getTickerSymbolWithoutStockMarket()), security);
    }

    private static void add(Map<String, List<Security>> index, String key, Security security)
    {
        if (key != null)
            index.computeIfAbsent(key, k -> new ArrayList<>()).add(security);
    }

    public Security lookup(String isin, String tickerSymbol, String wkn, String name,
                    Supplier<Security> creationFunction)
    {
        var document = new Identifiers(normalize(isin), effectiveWkn(wkn, isin), normalize(prefix(tickerSymbol)));

        var candidates = new LinkedHashSet<Security>();
        candidates.addAll(isinIndex.getOrDefault(document.isin(), List.of()));
        candidates.addAll(wknIndex.getOrDefault(document.wkn(), List.of()));
        candidates.addAll(tickerIndex.getOrDefault(document.ticker(), List.of()));

        var fullMatches = new ArrayList<Security>();
        var tickerOnlyMatches = new ArrayList<Security>();

        for (Security candidate : candidates)
        {
            var match = match(document, candidate);
            if (match == Match.FULL)
                fullMatches.add(candidate);
            else if (match == Match.TICKER_ONLY)
                tickerOnlyMatches.add(candidate);
        }

        // first: the identifying attributes (ISIN, WKN, ticker symbol)

        if (!fullMatches.isEmpty())
        {
            // As before, an existing security wins over a security created
            // during this import. Only existing securities are offered to the
            // user, because a new security might not be imported at all.
            var existing = fullMatches.stream().filter(s -> !created.contains(s)).toList();
            if (existing.isEmpty())
                return fullMatches.get(0);

            var active = existing.stream().filter(s -> !s.isRetired()).toList();

            if (active.size() == 1)
                return active.get(0);
            if (active.isEmpty() && existing.size() == 1)
                return existing.get(0);

            // several securities match equally well: the user must choose
            return placeholder(active.isEmpty() ? existing : active, false, document, isin, tickerSymbol, wkn, name,
                            creationFunction);
        }

        // second: check the name. But: even if the name matches, we also must
        // check that the identifying attributes do not differ. Why? Investment
        // instruments could have the same name but different ISINs.

        var security = lookupSecurityByName(isin, tickerSymbol, wkn, name);
        if (security != null)
            return security;

        // third: only the ticker symbol matches, but the document carries an
        // ISIN or WKN which these securities do not have. Different
        // instruments can share a ticker symbol on different stock exchanges
        // (e.g. ALV for Allianz SE and Autoliv Inc.), therefore the user must
        // decide.

        var possible = tickerOnlyMatches.stream().filter(s -> !created.contains(s)).toList();
        if (!possible.isEmpty())
        {
            var active = possible.stream().filter(s -> !s.isRetired()).toList();
            return placeholder(active.isEmpty() ? possible : active, true, document, isin, tickerSymbol, wkn, name,
                            creationFunction);
        }

        return create(isin, tickerSymbol, wkn, name, creationFunction, true);
    }

    /**
     * Compares the identifiers of the document with the security.
     * <ul>
     * <li>A different ISIN always excludes the security.</li>
     * <li>A different WKN excludes the security unless the ISIN matches
     * (importers put also CUSIP, SEDOL, or Valor into the WKN field).</li>
     * <li>A matching ticker symbol alone is enough only if the document has
     * neither ISIN nor WKN (e.g. CommSec, SelfWealth).</li>
     * </ul>
     */
    private Match match(Identifiers document, Security security)
    {
        var isin = normalize(security.getIsin());
        var isinMatches = document.isin() != null && document.isin().equals(isin);
        if (document.isin() != null && isin != null && !isinMatches)
            return Match.NONE;

        var wkn = effectiveWkn(security.getWkn(), security.getIsin());
        var wknMatches = document.wkn() != null && document.wkn().equals(wkn);
        if (!isinMatches && document.wkn() != null && wkn != null && !wknMatches)
            return Match.NONE;

        if (isinMatches || wknMatches)
            return Match.FULL;

        var ticker = normalize(security.getTickerSymbolWithoutStockMarket());
        if (document.ticker() == null || !document.ticker().equals(ticker))
            return Match.NONE;

        return document.isin() == null && document.wkn() == null ? Match.FULL : Match.TICKER_ONLY;
    }

    private Security placeholder(List<Security> candidates, boolean isNewSecurityAllowed, Identifiers document,
                    String isin, String tickerSymbol, String wkn, String name, Supplier<Security> creationFunction)
    {
        // all documents with the same candidates share one placeholder. Then
        // the user chooses the security once for all their transactions.
        var key = isNewSecurityAllowed
                        ? new AmbiguityKey(Set.copyOf(candidates), true, document.isin(), document.wkn())
                        : new AmbiguityKey(Set.copyOf(candidates), false, null, null);

        var placeholder = placeholders.get(key);
        if (placeholder != null)
            return placeholder;

        // If the user may import the placeholder as a new security, other
        // documents with the same ISIN or WKN must find it. Otherwise it is not
        // indexed: it must never be imported and documents with the same
        // identifiers find the same candidates anyway.
        placeholder = create(isin, tickerSymbol, wkn, name, creationFunction, false);
        if (isNewSecurityAllowed)
            index(placeholder, false);

        placeholders.put(key, placeholder);
        ambiguities.put(placeholder, new Ambiguity(List.copyOf(candidates), isNewSecurityAllowed));

        return placeholder;
    }

    private Security create(String isin, String tickerSymbol, String wkn, String name,
                    Supplier<Security> creationFunction, boolean addToIndex)
    {
        var security = creationFunction.get();
        created.add(security);
        security.setIsin(isin);
        security.setWkn(wkn);
        security.setTickerSymbol(tickerSymbol);
        security.setName(name);

        if (addToIndex)
        {
            index(security, true);

            // a security created during this run wins over existing
            // securities with the same name
            if (name != null && !name.isEmpty())
                nameIndex.put(name, new ArrayList<>(List.of(security)));
        }

        return security;
    }

    private static String prefix(String tickerSymbol)
    {
        if (tickerSymbol == null || tickerSymbol.isEmpty())
            return null;

        int p = tickerSymbol.indexOf('.');
        return p >= 0 ? tickerSymbol.substring(0, p) : tickerSymbol;
    }

    private static String normalize(String identifier)
    {
        if (identifier == null)
            return null;

        var value = identifier.trim();
        return value.isEmpty() ? null : value.toUpperCase(Locale.ROOT);
    }

    /**
     * Returns the WKN, or derives it from a German ISIN if the WKN is missing.
     */
    private static String effectiveWkn(String wkn, String isin)
    {
        var value = normalize(wkn);
        if (value != null)
            return value;

        var normalizedIsin = normalize(isin);
        if (normalizedIsin == null)
            return null;

        var matcher = GERMAN_ISIN.matcher(normalizedIsin);
        return matcher.matches() ? matcher.group(1) : null;
    }

    private Security lookupSecurityByName(String isin, String tickerSymbol, String wkn, String name)
    {
        var security = unique(nameIndex.get(name));

        // allow imports by duplicate name
        if (security == null)
            return null;

        if (doNotMatchIfGiven(isin, security.getIsin()))
            return null;

        if (doNotMatchIfGiven(tickerSymbol, security.getTickerSymbol()))
            return null;

        // In some countries there is no ISIN or WKN, only the ticker symbol.
        // However, as soon as the historical prices are pulled from the stock
        // exchange, the ticker symbol is expanded.
        // PDF importers that use this are for example the SelfWealth and the
        // CommSec
        // Example UMAX --> UMAX.AX
        if (doNotMatchIfGiven(prefix(tickerSymbol), prefix(security.getTickerSymbol())))
            return null;

        if (doNotMatchIfGiven(wkn, security.getWkn()))
            return null;

        return security;
    }

    /**
     * Returns the only security, or the only active security if the others are
     * retired. Otherwise null.
     */
    private static Security unique(Collection<Security> securities)
    {
        if (securities == null || securities.isEmpty())
            return null;

        var active = securities.stream().filter(s -> !s.isRetired()).toList();
        if (active.size() == 1)
            return active.get(0);

        return active.isEmpty() && securities.size() == 1 ? securities.iterator().next() : null;
    }

    private boolean doNotMatchIfGiven(String attribute1, String attribute2)
    {
        return attribute1 != null && attribute2 != null && !attribute1.equalsIgnoreCase(attribute2);
    }

    public boolean wasCreated(Security security)
    {
        return created.contains(security);
    }

    /**
     * Returns the candidates if the given security is a placeholder for several
     * equally matching securities of the client.
     */
    public Optional<Ambiguity> getAmbiguity(Security security)
    {
        return Optional.ofNullable(ambiguities.get(security));
    }

    /**
     * Inserts {@link SecurityItem} which have been implicitly created by other
     * transactions and attaches the candidates to the items of placeholder
     * securities.
     */
    public void addMissingSecurityItems(Map<Extractor, List<Item>> extractor2items)
    {
        Set<Security> available = new HashSet<>();
        available.addAll(client.getSecurities());

        extractor2items.values().stream().flatMap(List<Item>::stream).filter(i -> i instanceof SecurityItem)
                        .map(Item::getSecurity).forEach(available::add);

        for (Entry<Extractor, List<Item>> entry : extractor2items.entrySet())
        {
            // Each group is reviewed on its own page. A placeholder needs a
            // security item on every page that uses it, otherwise the
            // transactions there would import the placeholder as a new
            // security without asking the user.
            Set<Security> availableInGroup = new HashSet<>();
            entry.getValue().stream().filter(SecurityItem.class::isInstance).map(Item::getSecurity)
                            .forEach(availableInGroup::add);

            // copy list as we are potentially modifying it
            for (Item item : new ArrayList<>(entry.getValue()))
            {
                if (item instanceof SecurityItem || item.getSecurity() == null)
                    continue;

                var security = item.getSecurity();
                var isMissing = ambiguities.containsKey(security) ? availableInGroup.add(security)
                                : available.add(security);

                if (isMissing)
                    entry.getValue().add(new SecurityItem(security));
            }
        }

        extractor2items.values().stream().flatMap(List<Item>::stream)
                        .filter(SecurityItem.class::isInstance).map(SecurityItem.class::cast)
                        .forEach(item -> getAmbiguity(item.getSecurity()).ifPresent(item::setAmbiguity));
    }
}
