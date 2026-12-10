package name.abuchen.portfolio.ui.util;

import java.util.Optional;

import org.eclipse.swt.graphics.Image;

import name.abuchen.portfolio.model.Account;
import name.abuchen.portfolio.model.Attributable;
import name.abuchen.portfolio.model.AttributeType;
import name.abuchen.portfolio.model.Classification;
import name.abuchen.portfolio.model.ClientSettings;
import name.abuchen.portfolio.model.ImageManager;
import name.abuchen.portfolio.model.InvestmentPlan;
import name.abuchen.portfolio.model.InvestmentVehicle;
import name.abuchen.portfolio.model.Portfolio;
import name.abuchen.portfolio.model.Security;
import name.abuchen.portfolio.ui.Images;
import name.abuchen.portfolio.ui.theme.CustomThemeEngineManager;

public final class LogoManager
{
    /**
     * A logo can be configured for the light and for the dark theme. If only
     * one variant is configured, it is shown in both themes.
     */
    public enum Variant
    {
        LIGHT, DARK
    }

    private static LogoManager instance = new LogoManager();

    public static LogoManager instance()
    {
        return instance;
    }

    private LogoManager()
    {
    }

    public Image getDefaultColumnImage(Object object, ClientSettings settings)
    {
        return getDefaultColumnImage(object, settings, false);
    }

    public Image getDefaultColumnImage(Object object, ClientSettings settings, boolean disabled)
    {
        Image logo = getLogoImage(object, settings, disabled);
        return logo != null ? logo : getFallbackColumnImage(object, disabled);
    }

    public Image getAttributeImage(Attributable object, AttributeType attribute)
    {
        return usesRetiredAlpha(object, attribute, false)
                        ? ImageManager.instance().getImageWithAlpha(object, attribute, ImageManager.RETIRED_ALPHA)
                        : ImageManager.instance().getImage(object, attribute);
    }

    public boolean hasCustomLogo(Attributable object, ClientSettings settings, Variant variant)
    {
        if (object == null)
            return false;

        return getLogoAttributeType(object, settings, variant).filter(attr -> hasValue(object, attr)).isPresent();
    }

    public void clearCustomLogo(Attributable object, ClientSettings settings, Variant variant)
    {
        if (object == null)
            return;

        getLogoAttributeType(object, settings, variant).ifPresent(attr -> object.getAttributes().remove(attr));
    }

    /**
     * Sets the logo (a base64 encoded image as created by
     * {@link name.abuchen.portfolio.util.ImageUtil#loadAndPrepare}). The
     * attribute type is created if it does not exist yet.
     */
    public void setCustomLogo(Attributable object, ClientSettings settings, Variant variant, String image)
    {
        if (object == null || image == null)
            return;

        var attribute = variant == Variant.DARK ? settings.getOrCreateDarkLogoAttributeType(object.getClass())
                        : settings.getOrCreateLogoAttributeType(object.getClass());
        object.getAttributes().put(attribute, image);
    }

    private static Optional<AttributeType> getLogoAttributeType(Attributable object, ClientSettings settings,
                    Variant variant)
    {
        return variant == Variant.DARK ? settings.getOptionalDarkLogoAttributeType(object.getClass())
                        : settings.getOptionalLogoAttributeType(object.getClass());
    }

    private static boolean hasValue(Attributable object, AttributeType attribute)
    {
        return object.getAttributes().exists(attribute) && object.getAttributes().get(attribute) != null;
    }

    /**
     * Returns the logo attribute to display: the variant matching the active
     * theme if configured, otherwise the other variant.
     */
    private static Optional<AttributeType> getDisplayedLogoAttributeType(Attributable object, ClientSettings settings)
    {
        var preferred = CustomThemeEngineManager.isDarkTheme() ? Variant.DARK : Variant.LIGHT;
        var fallback = preferred == Variant.DARK ? Variant.LIGHT : Variant.DARK;

        return getLogoAttributeType(object, settings, preferred).filter(attr -> hasValue(object, attr))
                        .or(() -> getLogoAttributeType(object, settings, fallback)
                                        .filter(attr -> hasValue(object, attr)));
    }

    private Image getLogoImage(Object object, ClientSettings settings, boolean disabled)
    {
        if (object instanceof Attributable target)
        {
            Optional<AttributeType> logoAttr = getDisplayedLogoAttributeType(target, settings);
            if (!logoAttr.isPresent())
                return null;

            AttributeType attribute = logoAttr.get();
            if (usesRetiredAlpha(target, attribute, disabled))
                return ImageManager.instance().getImageWithAlpha(target, attribute, ImageManager.RETIRED_ALPHA);

            return ImageManager.instance().getImage(target, attribute, disabled);
        }
        return null;
    }

    private Image getFallbackColumnImage(Object object, boolean disabled)
    {
        if (object instanceof Account account)
            return columnImage(Images.ACCOUNT, account, disabled);
        else if (object instanceof Security security)
            return columnImage(security.isRetired() ? Images.SECURITY_RETIRED : Images.SECURITY, security, disabled);
        else if (object instanceof Portfolio portfolio)
            return columnImage(Images.PORTFOLIO, portfolio, disabled);
        else if (object instanceof InvestmentPlan)
            return Images.INVESTMENTPLAN.image(disabled);
        else if (object instanceof Classification)
            return Images.CATEGORY.image(disabled);
        else
            return null;
    }

    private static Image columnImage(Images icon, Object owner, boolean disabled)
    {
        return usesRetiredAlpha(owner, disabled) ? icon.imageWithAlpha(ImageManager.RETIRED_ALPHA)
                        : icon.image(disabled);
    }

    static boolean usesRetiredAlpha(Attributable object, AttributeType attribute, boolean disabled)
    {
        return !disabled && isLogoAttribute(attribute) && isRetiredLogoOwner(object);
    }

    static boolean usesRetiredAlpha(Object object, boolean disabled)
    {
        return !disabled && isRetiredLogoOwner(object);
    }

    private static boolean isLogoAttribute(AttributeType attribute)
    {
        return attribute != null && attribute.getConverter() instanceof AttributeType.ImageConverter
                        && (ClientSettings.LOGO_ATTRIBUTE_NAME.equalsIgnoreCase(attribute.getName())
                                        || ClientSettings.LOGO_DARK_ATTRIBUTE_NAME
                                                        .equalsIgnoreCase(attribute.getName()));
    }

    private static boolean isRetiredLogoOwner(Object object)
    {
        if (object instanceof InvestmentVehicle vehicle)
            return vehicle.isRetired();
        else if (object instanceof Portfolio portfolio)
            return portfolio.isRetired();
        else
            return false;
    }
}
