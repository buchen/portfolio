package name.abuchen.portfolio.datatransfer;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.datatransfer.Extractor.Item;
import name.abuchen.portfolio.datatransfer.Extractor.SecurityItem;
import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.Security;

public class SecurityCache
{
    private static final Security DUPLICATE_SECURITY_MARKER = new Security(null, null);

    private static final List<String> MESSAGES = Arrays.asList(Messages.MsgErrorDuplicateISIN,
                    Messages.MsgErrorDuplicateTicker, Messages.MsgErrorDuplicateWKN, Messages.MsgErrorDuplicateName);

    private final Client client;

    private final List<Map<String, Security>> localMaps = new ArrayList<>();
    private final Set<Security> created = new HashSet<>();

    public SecurityCache(Client client) // NOSONAR
    {
        this.client = client;

        for (int ii = 0; ii < 4; ii++)
        {
            final int index = ii;
            Map<String, Security> map = new HashMap<>();
            client.getSecurities().stream() //
                            .filter(s -> !isNullOrEmpty(getIndexedAttribute(index, s))) //
                            .collect(Collectors.groupingBy(s -> getIndexedAttribute(index, s))) //
                            .forEach((key, group) -> map.put(key, resolveUnique(group)));
            this.localMaps.add(map);
        }
    }

    private static Security resolveUnique(List<Security> candidates)
    {
        var active = candidates.stream().filter(s -> !s.isRetired()).toList();
        if (active.size() == 1)
            return active.get(0);
        if (active.isEmpty() && candidates.size() == 1)
            return candidates.get(0);
        return DUPLICATE_SECURITY_MARKER;
    }

    public Security lookup(String isin, String tickerSymbol, String wkn, String name,
                    Supplier<Security> creationFunction)
    {
        List<String> attributes = Arrays.asList(isin, prefix(tickerSymbol), wkn, name);

        int idOfAttributeWithDuplicateSecurities = -1;

        // first: check the identifying attributes (ISIN, Ticker, WKN)
        for (int ii = 0; ii < 3; ii++)
        {
            String attribute = attributes.get(ii);
            if (isNullOrEmpty(attribute))
                continue;

            Security security = localMaps.get(ii).get(attribute);
            if (security != null && security != DUPLICATE_SECURITY_MARKER)
            {
                if (matchesAttributes(ii, security, isin, wkn)
                                && (idOfAttributeWithDuplicateSecurities != 0 || !isNullOrEmpty(security.getIsin())))
                    return security;
            }
            else if (idOfAttributeWithDuplicateSecurities < 0 && security == DUPLICATE_SECURITY_MARKER
                            && hasMatchingCandidate(ii, attribute, isin, wkn))
            {
                idOfAttributeWithDuplicateSecurities = ii;
            }
        }

        // if we detect duplicate securities for one attribute, the error
        // message is only returned to the user if the other attributes also did
        // not match
        if (idOfAttributeWithDuplicateSecurities >= 0)
            throw new DuplicateSecurityException(MessageFormat.format(MESSAGES.get(idOfAttributeWithDuplicateSecurities),
                            attributes.get(idOfAttributeWithDuplicateSecurities)));

        // second: check the name. But: even if the name matches, we also must
        // check that the identifying attributes do not differ. Why? Investment
        // instruments could have the same name but different ISINs.

        Security security = lookupSecurityByName(isin, tickerSymbol, wkn, name);
        if (security != null)
            return security;

        security = creationFunction.get();
        security.setIsin(isin);
        security.setWkn(wkn);
        security.setTickerSymbol(tickerSymbol);
        security.setName(name);

        for (int ii = 0; ii < localMaps.size(); ii++)
        {
            final int index = ii;
            String attribute = attributes.get(ii);
            if (!isNullOrEmpty(attribute))
                localMaps.get(ii).merge(attribute, security,
                                (existing, added) -> mergeCreatedSecurity(index, attribute, existing, added));
        }

        created.add(security);

        return security;
    }

    private Security mergeCreatedSecurity(int index, String attribute, Security existing, Security added)
    {
        if (existing == DUPLICATE_SECURITY_MARKER)
            return !added.isRetired() && !hasActiveSecurity(index, attribute) ? added : DUPLICATE_SECURITY_MARKER;

        if (existing.isRetired() ^ added.isRetired())
            return !existing.isRetired() ? existing : added;

        return DUPLICATE_SECURITY_MARKER;
    }

    private boolean matchesAttributes(int index, Security security, String isin, String wkn)
    {
        return switch (index)
        {
            case 1 -> !doNotMatchIfGiven(isin, security.getIsin()) && !doNotMatchIfGiven(wkn, security.getWkn());
            case 2 -> !doNotMatchIfGiven(isin, security.getIsin());
            default -> true;
        };
    }

    private boolean hasMatchingCandidate(int index, String attribute, String isin, String wkn)
    {
        if (index == 0)
            return true;

        return allTrackedSecurities() //
                        .filter(s -> attribute.equals(getIndexedAttribute(index, s))) //
                        .anyMatch(s -> matchesAttributes(index, s, isin, wkn));
    }

    private boolean hasActiveSecurity(int index, String attribute)
    {
        return allTrackedSecurities() //
                        .filter(s -> !s.isRetired()) //
                        .anyMatch(s -> attribute.equals(getIndexedAttribute(index, s)));
    }

    private Stream<Security> allTrackedSecurities()
    {
        return Stream.concat(client.getSecurities().stream(), created.stream());
    }

    private String getIndexedAttribute(int index, Security security)
    {
        return switch (index)
        {
            case 0 -> security.getIsin();
            case 1 -> security.getTickerSymbolWithoutStockMarket();
            case 2 -> security.getWkn();
            case 3 -> security.getName();
            default -> null;
        };
    }

    private String prefix(String tickerSymbol)
    {
        if (tickerSymbol == null || tickerSymbol.isEmpty())
            return null;

        int p = tickerSymbol.indexOf('.');
        return p >= 0 ? tickerSymbol.substring(0, p) : tickerSymbol;
    }

    private Security lookupSecurityByName(String isin, String tickerSymbol, String wkn, String name)
    {
        Security security = localMaps.get(3).get(name);

        // allow imports by duplicate name
        if (security == null || security == DUPLICATE_SECURITY_MARKER)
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

    private boolean doNotMatchIfGiven(String attribute1, String attribute2)
    {
        return !isNullOrEmpty(attribute1) && !isNullOrEmpty(attribute2)
                        && !attribute1.equalsIgnoreCase(attribute2);
    }

    private static boolean isNullOrEmpty(String attribute)
    {
        return attribute == null || attribute.isEmpty();
    }

    public boolean wasCreated(Security security)
    {
        return created.contains(security);
    }

    /**
     * Inserts {@link SecurityItem} which have been implicitly created by other
     * transactions.
     */
    public void addMissingSecurityItems(Map<Extractor, List<Item>> extractor2items)
    {
        Set<Security> available = new HashSet<>();
        available.addAll(client.getSecurities());

        extractor2items.values().stream().flatMap(List<Item>::stream).filter(i -> i instanceof SecurityItem)
                        .map(Item::getSecurity).forEach(available::add);

        for (Entry<Extractor, List<Item>> entry : extractor2items.entrySet())
        {
            // copy list as we are potentially modifying it
            for (Item item : new ArrayList<>(entry.getValue()))
            {
                if (item instanceof SecurityItem || item.getSecurity() == null)
                    continue;

                if (!available.contains(item.getSecurity()))
                {
                    entry.getValue().add(new SecurityItem(item.getSecurity()));
                    available.add(item.getSecurity());
                }
            }
        }
    }
}
