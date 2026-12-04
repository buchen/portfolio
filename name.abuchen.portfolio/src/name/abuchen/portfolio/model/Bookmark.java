package name.abuchen.portfolio.model;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Bookmark implements Comparable<Bookmark>
{
    private static final Pattern REPLACEMENT_PATTERN = Pattern.compile("\\{([^}]*)\\}"); //$NON-NLS-1$

    private String label;
    private String pattern;

    /**
     * Id of the {@link BookmarkTemplate} this bookmark is linked to, or null.
     * While linked, label and pattern are taken from the template so that
     * changes to the template reach existing files. The stored label and
     * pattern serve as fallback if the template no longer exists.
     */
    private String templateId;

    public Bookmark(String pattern)
    {
        this(pattern, pattern);
    }

    public Bookmark(String label, String pattern)
    {
        this.label = Objects.requireNonNull(label);
        this.pattern = Objects.requireNonNull(pattern);
    }

    /* package */ Bookmark(BookmarkTemplate template)
    {
        this(template.getLabel(), template.getPattern());
        this.templateId = template.getId();
    }

    public void setLabel(String label)
    {
        unlinkTemplate();
        this.label = label;
    }

    public String getLabel()
    {
        return getTemplate().map(BookmarkTemplate::getLabel).orElse(label);
    }

    public void setPattern(String pattern)
    {
        unlinkTemplate();
        this.pattern = pattern;
    }

    public String getPattern()
    {
        return getTemplate().map(BookmarkTemplate::getPattern).orElse(pattern);
    }

    public String getTemplateId()
    {
        return templateId;
    }

    /* package */ void setTemplateId(String templateId)
    {
        this.templateId = templateId;
    }

    public boolean isLinkedToTemplate()
    {
        return getTemplate().isPresent();
    }

    public Optional<BookmarkTemplate> getTemplate()
    {
        return templateId == null ? Optional.empty() : ClientSettings.getBookmarkTemplate(templateId);
    }

    /**
     * Links this bookmark to the given template and takes over its label and
     * pattern as fallback.
     */
    public void linkTemplate(BookmarkTemplate template)
    {
        this.templateId = template.getId();
        this.label = template.getLabel();
        this.pattern = template.getPattern();
    }

    /**
     * Turns a linked bookmark into an editable copy of the current template.
     */
    public void unlinkTemplate()
    {
        if (templateId == null)
            return;

        this.label = getLabel();
        this.pattern = getPattern();
        this.templateId = null;
    }

    public boolean isSeparator()
    {
        return "-".equals(getLabel()); //$NON-NLS-1$
    }

    @Override
    public int hashCode()
    {
        return Objects.hash(label, pattern, templateId);
    }

    @Override
    public boolean equals(Object obj)
    {
        if (this == obj)
            return true;
        if (obj == null)
            return false;
        if (getClass() != obj.getClass())
            return false;

        Bookmark other = (Bookmark) obj;

        if (!Objects.equals(label, other.label))
            return false;

        if (!Objects.equals(templateId, other.templateId))
            return false;

        return Objects.equals(pattern, other.pattern);
    }

    @Override
    public int compareTo(Bookmark other)
    {
        return getLabel().compareTo(other.getLabel());
    }

    public String constructURL(Client client, Security security)
    {
        Map<String, String> types = new HashMap<>();
        types.put("tickerSymbol", security.getTickerSymbol()); //$NON-NLS-1$
        types.put("tickerSymbolPrefix", getTickerPrefix(security.getTickerSymbol())); //$NON-NLS-1$
        types.put("isin", security.getIsin()); //$NON-NLS-1$
        types.put("wkn", security.getWkn()); //$NON-NLS-1$
        types.put("name", security.getName()); //$NON-NLS-1$

        client.getSettings().getAttributeTypes() //
                        .filter(a -> a.supports(Security.class)) //
                        .filter(a -> !types.containsKey(a.getColumnLabel())) //
                        .forEach(attrib -> {
                            Object value = security.getAttributes().get(attrib);
                            types.put(attrib.getColumnLabel(), attrib.getConverter().toString(value));
                        });

        var urlPattern = getPattern();

        StringBuilder answer = new StringBuilder();
        int position = 0;

        Matcher matcher = REPLACEMENT_PATTERN.matcher(urlPattern);

        while (matcher.find())
        {
            answer.append(urlPattern.substring(position, matcher.start()));
            position = matcher.end();

            for (String key : matcher.group(1).split(",")) //$NON-NLS-1$
            {
                String replacement = types.get(key);
                if (replacement != null && !replacement.isEmpty())
                {
                    answer.append(encode(replacement));
                    break;
                }
            }
        }

        answer.append(urlPattern.substring(position));

        return answer.toString();
    }

    private String encode(String s)
    {
        try
        {
            return s == null ? "" : URLEncoder.encode(s, StandardCharsets.UTF_8.name()); //$NON-NLS-1$
        }
        catch (UnsupportedEncodingException e)
        {
            // should not happen as UTF-8 is always supported
            throw new UnsupportedOperationException(e);
        }
    }

    /**
     * Returns the prefix of a ticker symbol, e.g. without exchange rate suffix.
     * For example, for "BAS.DE" it would return "BAS".
     */
    private String getTickerPrefix(String tickerSymbol)
    {
        if (tickerSymbol == null)
            return null;

        int dot = tickerSymbol.indexOf('.');
        return dot > 0 ? tickerSymbol.substring(0, dot) : tickerSymbol;
    }
}
