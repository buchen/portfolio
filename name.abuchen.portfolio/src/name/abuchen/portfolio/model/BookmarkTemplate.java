package name.abuchen.portfolio.model;

import java.util.List;
import java.util.Objects;

/**
 * A bookmark shipped with the application. Bookmarks in the user's file refer
 * to a template by its id, so the template can be updated centrally.
 */
public final class BookmarkTemplate
{
    private final String id;
    private final String label;
    private final String pattern;
    private final List<String> formerPatterns;

    /**
     * @param id
     *            stable identifier stored in the user's file; never change it
     * @param formerPatterns
     *            patterns that earlier versions shipped for this template; a
     *            bookmark with one of these patterns is linked to the template
     *            when an old file is loaded
     */
    /* package */ BookmarkTemplate(String id, String label, String pattern, String... formerPatterns)
    {
        this.id = Objects.requireNonNull(id);
        this.label = Objects.requireNonNull(label);
        this.pattern = Objects.requireNonNull(pattern);
        this.formerPatterns = List.of(formerPatterns);
    }

    public String getId()
    {
        return id;
    }

    public String getLabel()
    {
        return label;
    }

    public String getPattern()
    {
        return pattern;
    }

    public List<String> getFormerPatterns()
    {
        return formerPatterns;
    }

    /**
     * Returns true if the given pattern is the current or a former pattern of
     * this template.
     */
    public boolean matches(String otherPattern)
    {
        return pattern.equals(otherPattern) || formerPatterns.contains(otherPattern);
    }

    public Bookmark toBookmark()
    {
        return new Bookmark(this);
    }
}
