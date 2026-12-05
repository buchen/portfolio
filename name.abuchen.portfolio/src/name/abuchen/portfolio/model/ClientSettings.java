package name.abuchen.portfolio.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.model.AttributeType.AmountPlainConverter;
import name.abuchen.portfolio.model.AttributeType.ImageConverter;
import name.abuchen.portfolio.model.AttributeType.PercentConverter;
import name.abuchen.portfolio.model.AttributeType.StringConverter;
import name.abuchen.portfolio.model.ConfigurationSet.WellKnownConfigurationSets;

public class ClientSettings
{
    private List<Bookmark> bookmarks;
    private List<AttributeType> attributeTypes;
    private Map<String, ConfigurationSet> configurationSets;

    /* package */ ClientSettings()
    {
        doPostLoadInitialization();
    }

    public void doPostLoadInitialization()
    {
        if (bookmarks == null)
        {
            this.bookmarks = new ArrayList<>();
            this.bookmarks.addAll(getDefaultBookmarks());
        }

        if (attributeTypes == null)
        {
            this.attributeTypes = new ArrayList<>();
            addDefaultAttributeTypes();
        }

        if (configurationSets == null)
            configurationSets = new HashMap<>();
    }

    @SuppressWarnings("nls")
    private static final class BookmarkTemplates
    {
        private static final List<BookmarkTemplate> ALL = List.of( //
                        new BookmarkTemplate("yahoo", "finance.yahoo.com",
                                        "https://finance.yahoo.com/quote/{tickerSymbol}",
                                        "http://de.finance.yahoo.com/q?s={tickerSymbol}",
                                        "http://finance.yahoo.com/quote/{tickerSymbol}"),
                        new BookmarkTemplate("onvista", "onvista.de",
                                        "https://www.onvista.de/suche.html?SEARCH_VALUE={isin}",
                                        "http://www.onvista.de/suche.html?SEARCH_VALUE={isin}&SELECTED_TOOL=ALL_TOOLS",
                                        "http://www.onvista.de/suche.html?SEARCH_VALUE={isin}"),
                        new BookmarkTemplate("finanzen-net", "finanzen.net",
                                        "https://www.finanzen.net/suchergebnis.asp?frmAktiensucheTextfeld={isin}",
                                        "http://www.finanzen.net/suchergebnis.asp?frmAktiensucheTextfeld={isin}"),
                        new BookmarkTemplate("ariva", "ariva.de", "https://www.ariva.de/{isin}",
                                        "http://www.ariva.de/{isin}"),
                        new BookmarkTemplate("justetf", "justetf.com  (ETF)",
                                        "https://www.justetf.com/etf-profile.html?isin={isin}",
                                        "https://www.justetf.com/de/etf-profile.html?isin={isin}"),
                        new BookmarkTemplate("fondsweb", "fondsweb.com", "https://www.fondsweb.com/{isin}",
                                        "http://www.fondsweb.de/{isin}", "http://www.fondsweb.com/{isin}"),
                        new BookmarkTemplate("morningstar", "morningstar.de",
                                        "https://www.morningstar.de/de/funds/SecuritySearchResults.aspx?type=ALL&search={isin}",
                                        "http://www.morningstar.de/de/funds/SecuritySearchResults.aspx?type=ALL&search={isin}"),
                        new BookmarkTemplate("extraetf", "extraETF.com (ETF)", "https://extraetf.com/etf-profile/{isin}"),
                        new BookmarkTemplate("alleaktien", "alleaktien.de (" + Messages.LabelSearchShare + ")",
                                        "https://www.alleaktien.de/data/{isin}",
                                        "https://www.alleaktien.de/quantitativ/{isin}/"),
                        new BookmarkTemplate("comdirect-shares", "comdirect.de (" + Messages.LabelSearchShare + ")",
                                        "https://www.comdirect.de/inf/aktien/{isin}"),
                        new BookmarkTemplate("comdirect-etf", "comdirect.de (ETF)",
                                        "https://www.comdirect.de/inf/etfs/{isin}"),
                        new BookmarkTemplate("divvydiary", "divvydiary.com", "https://divvydiary.com/symbols/{isin}"),
                        new BookmarkTemplate("trackingdifferences", "trackingdifferences.com (ETF)",
                                        "https://www.trackingdifferences.com/ETF/ISIN/{isin}"),
                        new BookmarkTemplate("tradingview", "tradingview.com",
                                        "https://www.tradingview.com/chart/?symbol=XETR:{tickerSymbolPrefix}"),
                        new BookmarkTemplate("cnbc", "cnbc.com (" + Messages.LabelSearchShare + ")",
                                        "https://www.cnbc.com/quotes/{tickerSymbolPrefix}"),
                        new BookmarkTemplate("nasdaq", "nasdaq.com (" + Messages.LabelSearchShare + ")",
                                        "https://www.nasdaq.com/market-activity/stocks/{tickerSymbolPrefix}"),
                        new BookmarkTemplate("aktienfinder", "aktienfinder.net (" + Messages.LabelSearchShare + ")",
                                        "https://aktienfinder.net/aktien-profil/{isin}"),
                        new BookmarkTemplate("aktien-guide", "aktien.guide (" + Messages.LabelSearchShare + ")",
                                        "http://aktien.guide/isin/aktien/{isin}"));

        private static final Map<String, BookmarkTemplate> BY_ID = ALL.stream()
                        .collect(Collectors.toMap(BookmarkTemplate::getId, t -> t));

        private BookmarkTemplates()
        {
        }
    }

    public static List<BookmarkTemplate> getBookmarkTemplates()
    {
        return BookmarkTemplates.ALL;
    }

    public static Optional<BookmarkTemplate> getBookmarkTemplate(String id)
    {
        return Optional.ofNullable(BookmarkTemplates.BY_ID.get(id));
    }

    /**
     * Returns new bookmarks linked to all bookmark templates.
     */
    public static List<Bookmark> getDefaultBookmarks()
    {
        return new ArrayList<>(getBookmarkTemplates().stream().map(BookmarkTemplate::toBookmark).toList());
    }

    private void addDefaultAttributeTypes()
    {
        Function<Class<? extends Attributable>, AttributeType> factory = target -> {
            AttributeType logoType = new AttributeType("logo"); //$NON-NLS-1$

            // Since we look up the logo by name, the name must not be
            // translated. We cannot use the id because the user cannot edit it.
            logoType.setName("Logo"); //$NON-NLS-1$
            logoType.setColumnLabel(Messages.AttributesLogoColumn);
            logoType.setTarget(target);
            logoType.setType(String.class);
            logoType.setConverter(ImageConverter.class);
            return logoType;
        };

        attributeTypes.add(factory.apply(Security.class));
        attributeTypes.add(factory.apply(Account.class));
        attributeTypes.add(factory.apply(Portfolio.class));
        attributeTypes.add(factory.apply(InvestmentPlan.class));

        AttributeType ter = new AttributeType("ter"); //$NON-NLS-1$
        ter.setName(Messages.AttributesTERName);
        ter.setColumnLabel(Messages.AttributesTERColumn);
        ter.setTarget(Security.class);
        ter.setSource("ter"); //$NON-NLS-1$
        ter.setType(Double.class);
        ter.setConverter(PercentConverter.class);
        attributeTypes.add(ter);

        AttributeType aum = new AttributeType("aum"); //$NON-NLS-1$
        aum.setName(Messages.AttributesAUMName);
        aum.setColumnLabel(Messages.AttributesAUMColumn);
        aum.setTarget(Security.class);
        aum.setType(Long.class);
        aum.setConverter(AmountPlainConverter.class);
        attributeTypes.add(aum);

        AttributeType vendor = new AttributeType("vendor"); //$NON-NLS-1$
        vendor.setName(Messages.AttributesVendorName);
        vendor.setColumnLabel(Messages.AttributesVendorColumn);
        vendor.setTarget(Security.class);
        vendor.setSource("vendor"); //$NON-NLS-1$
        vendor.setType(String.class);
        vendor.setConverter(StringConverter.class);
        attributeTypes.add(vendor);

        AttributeType fee = new AttributeType("acquisitionFee"); //$NON-NLS-1$
        fee.setName(Messages.AttributesAcquisitionFeeName);
        fee.setColumnLabel(Messages.AttributesAcquisitionFeeColumn);
        fee.setTarget(Security.class);
        fee.setType(Double.class);
        fee.setConverter(PercentConverter.class);
        attributeTypes.add(fee);

        AttributeType managementFee = new AttributeType("managementFee"); //$NON-NLS-1$
        managementFee.setName(Messages.AttributesManagementFeeName);
        managementFee.setColumnLabel(Messages.AttributesManagementFeeColumn);
        managementFee.setTarget(Security.class);
        managementFee.setType(Double.class);
        managementFee.setConverter(PercentConverter.class);
        attributeTypes.add(managementFee);
    }

    public List<Bookmark> getBookmarks()
    {
        return bookmarks;
    }

    public boolean removeBookmark(Bookmark bookmark)
    {
        return bookmarks.remove(bookmark);
    }

    public void insertBookmark(Bookmark before, Bookmark bookmark)
    {
        if (before == null)
            bookmarks.add(bookmark);
        else
            bookmarks.add(bookmarks.indexOf(before), bookmark);
    }

    public void insertBookmark(int index, Bookmark bookmark)
    {
        bookmarks.add(index, bookmark);
    }

    public void insertBookmarkAfter(Bookmark after, Bookmark bookmark)
    {
        if (after == null)
            bookmarks.add(bookmark);
        else
            bookmarks.add(bookmarks.indexOf(after) + 1, bookmark);
    }

    public void clearBookmarks()
    {
        bookmarks.clear();
    }

    public Stream<AttributeType> getAttributeTypes()
    {
        return attributeTypes.stream();
    }

    public void removeAttributeType(AttributeType type)
    {
        attributeTypes.remove(type);
    }

    public void addAttributeType(AttributeType type)
    {
        attributeTypes.add(type);
    }

    public void addAttributeType(int index, AttributeType type)
    {
        attributeTypes.add(index, type);
    }

    public int getAttributeTypeIndexOf(AttributeType type)
    {
        return attributeTypes.indexOf(type);
    }

    public void clearAttributeTypes()
    {
        attributeTypes.clear();
    }

    public boolean hasConfigurationSet(String key)
    {
        return configurationSets.containsKey(key);
    }

    public ConfigurationSet getConfigurationSet(String key)
    {
        return configurationSets.computeIfAbsent(key, k -> new ConfigurationSet());
    }

    public ConfigurationSet getConfigurationSet(WellKnownConfigurationSets wellKnown)
    {
        return getConfigurationSet(wellKnown.getKey());
    }

    public Set<Map.Entry<String, ConfigurationSet>> getConfigurationSets()
    {
        return configurationSets.entrySet();
    }

    public void clearConfigurationSets()
    {
        configurationSets.clear();
    }

    public void putAllConfigurationSets(Map<String, ConfigurationSet> newSets)
    {
        configurationSets.putAll(newSets);
    }

    @SuppressWarnings("unchecked")
    public Optional<AttributeType> getOptionalLogoAttributeType(Class<? extends Object> type)
    {
        return getAttributeTypes().filter(t -> t.getConverter() instanceof AttributeType.ImageConverter
                        && t.getName().equalsIgnoreCase("logo") //$NON-NLS-1$
                        && t.supports((Class<? extends Attributable>) type)).findFirst();
    }
}
