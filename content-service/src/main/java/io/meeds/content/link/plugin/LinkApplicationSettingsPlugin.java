/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
package io.meeds.content.link.plugin;

import static io.meeds.content.utils.ApplicationSettingsUtils.arraySchema;
import static io.meeds.content.utils.ApplicationSettingsUtils.booleanSchema;
import static io.meeds.content.utils.ApplicationSettingsUtils.enumSchema;
import static io.meeds.content.utils.ApplicationSettingsUtils.getLanguages;
import static io.meeds.content.utils.ApplicationSettingsUtils.integerSchema;
import static io.meeds.content.utils.ApplicationSettingsUtils.notAccepted;
import static io.meeds.content.utils.ApplicationSettingsUtils.objectSchema;
import static io.meeds.content.utils.ApplicationSettingsUtils.requireKnownOptions;
import static io.meeds.content.utils.ApplicationSettingsUtils.siteWithoutPage;
import static io.meeds.content.utils.ApplicationSettingsUtils.stringSchema;
import static io.meeds.content.utils.ApplicationSettingsUtils.toBoolean;
import static io.meeds.content.utils.ApplicationSettingsUtils.toEnum;
import static io.meeds.content.utils.ApplicationSettingsUtils.toId;
import static io.meeds.content.utils.ApplicationSettingsUtils.toInt;
import static io.meeds.content.utils.ApplicationSettingsUtils.toTranslations;
import static io.meeds.content.utils.ApplicationSettingsUtils.toUrl;
import static io.meeds.content.utils.ApplicationSettingsUtils.translationsSchema;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.security.Identity;

import io.meeds.content.link.constant.LinkAlignType;
import io.meeds.content.link.constant.LinkDisplayType;
import io.meeds.content.link.constant.LinkHoverEffect;
import io.meeds.content.link.constant.LinkNamePosition;
import io.meeds.content.link.constant.LinkStyle;
import io.meeds.content.link.model.Link;
import io.meeds.content.link.model.LinkData;
import io.meeds.content.link.model.LinkSetting;
import io.meeds.content.link.service.LinkService;
import io.meeds.content.link.utils.LinkStyleUtils;
import io.meeds.layout.model.ApplicationSettingsContext;
import io.meeds.layout.plugin.ApplicationSettingsPlugin;
import io.meeds.layout.service.ApplicationSettingsService;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.util.JsonUtils;

import jakarta.annotation.PostConstruct;

/**
 * Configures a Links window as its settings drawer does. The links are a
 * {@link LinkSetting} named by the window's {@code name} preference, which a
 * draft window shares with the live one: the first write on a window that
 * does not own its setting creates a copy for it, keyed on the live page,
 * the site's home page for a window of a site container. A window copied
 * with no setting name carries the source's links in its {@code data.init}
 * preference instead, which the portlet imports at the first render: the
 * first write imports them into the setting it creates, as the render does.
 */
@Component
@Profile("layout")
public class LinkApplicationSettingsPlugin implements ApplicationSettingsPlugin {

  public static final String  PORTLET_NAME           = "Links";

  public static final String  NAME_PREFERENCE        = "name";

  public static final String  DATA_INIT_PREFERENCE   = "data.init";

  public static final String  TYPE                   = "type";

  public static final String  HEADER                 = "header";

  public static final String  SHOW_ICON              = "show_icon";

  public static final String  ICON_SIZE              = "icon_size";

  public static final String  SHOW_NAME              = "show_name";

  public static final String  SHOW_DESCRIPTION       = "show_description";

  public static final String  SEE_MORE               = "see_more";

  public static final String  H_ALIGN                = "h_align";

  public static final String  V_ALIGN                = "v_align";

  public static final String  RADIUS                 = "radius";

  public static final String  STYLE                  = "style";

  public static final String  BORDER                 = "border";

  public static final String  HOVER_EFFECT           = "hover_effect";

  public static final String  LINK_COLORS            = "link_colors";

  public static final String  COLOR                  = "color";

  public static final String  NAME_POSITION          = "name_position";

  public static final String  DISPLAY_IN_ROW         = "display_in_row";

  public static final String  LINKS                  = "links";

  public static final String  LINK_ID                = "id";

  public static final String  LINK_NAME              = "name";

  public static final String  LINK_DESCRIPTION       = "description";

  public static final String  LINK_URL               = "url";

  public static final String  LINK_SAME_TAB          = "same_tab";

  public static final String  LINK_COLOR             = "color";

  public static final String  LINK_NOT_FOUND         = "does not exist: link";

  public static final int     MAX_TEXT_LENGTH        = 50;

  public static final int     MAX_NAME_LENGTH        = 75;

  public static final int     MIN_ICON_SIZE          = 12;

  public static final int     MAX_ICON_SIZE          = 80;

  /** The size the views show for a setting stored before the size existed */
  public static final int     DEFAULT_ICON_SIZE      = 34;

  /** The size the views show for such a setting marked with a large icon */
  public static final int     LARGE_ICON_SIZE        = 48;

  private static final String SETTING_NAME_PREFIX    = "Untitled";

  private static final List<String> OPTIONS          = Arrays.asList(TYPE,
                                                                     HEADER,
                                                                     SHOW_ICON,
                                                                     ICON_SIZE,
                                                                     SHOW_NAME,
                                                                     SHOW_DESCRIPTION,
                                                                     SEE_MORE,
                                                                     H_ALIGN,
                                                                     V_ALIGN,
                                                                     RADIUS,
                                                                     STYLE,
                                                                     BORDER,
                                                                     HOVER_EFFECT,
                                                                     LINK_COLORS,
                                                                     COLOR,
                                                                     NAME_POSITION,
                                                                     DISPLAY_IN_ROW,
                                                                     LINKS);

  private static final List<String> LINK_OPTIONS     = Arrays.asList(LINK_ID,
                                                                     LINK_NAME,
                                                                     LINK_DESCRIPTION,
                                                                     LINK_URL,
                                                                     LINK_SAME_TAB,
                                                                     LINK_COLOR);

  @Autowired
  private LinkService                linkService;

  @Autowired
  private CMSService                 cmsService;

  @Autowired
  private UserACL                    userAcl;

  @Autowired
  private LocaleConfigService        localeConfigService;

  @Autowired(required = false)
  private ApplicationSettingsService applicationSettingsService;

  @PostConstruct
  public void init() {
    if (applicationSettingsService != null) {
      applicationSettingsService.addPlugin(this);
    }
  }

  @Override
  public String getPortletName() {
    return PORTLET_NAME;
  }

  @Override
  public boolean isConfigurableInSiteContainer() {
    return true;
  }

  @Override
  public Map<String, Object> getSettingsSchema() {
    Map<String, Object> link = new LinkedHashMap<>();
    link.put(LINK_ID, integerSchema(1, Integer.MAX_VALUE, "Id of a link the read returned, to keep it and its icon; omitted for a new link"));
    link.put(LINK_NAME, translationsSchema(MAX_NAME_LENGTH, "Name per language tag, required in the default language"));
    link.put(LINK_DESCRIPTION, translationsSchema(MAX_TEXT_LENGTH, "Description per language tag, shown when show_description is on"));
    link.put(LINK_URL, stringSchema("Target: an http(s) URL or a path of the platform; a stored target sent back unchanged is kept"));
    link.put(LINK_SAME_TAB, booleanSchema("Opens the link in the same tab"));
    link.put(LINK_COLOR,
             stringSchema("Color of the link, #RRGGBB or #RRGGBBAA, shown when link_colors is on; an empty text removes it. An"
                 + " uploaded image is never recolored, and an icon never transparent: the transparency is the one of a fill"));
    Map<String, Object> properties = new LinkedHashMap<>();
    properties.put(TYPE,
                   enumSchema(enumNames(LinkDisplayType.class),
                              "Display type. Changing it sets, for the options not given along, as the drawer's pick does: show_icon and"
                                  + " show_name true, show_description false, name_position BELOW, icon_size "
                                  + LinkStyleUtils.getIconSize(LinkDisplayType.CARD) + " in CARD, "
                                  + LinkStyleUtils.getIconSize(LinkDisplayType.ROW) + " in ROW and "
                                  + LinkStyleUtils.getIconSize(LinkDisplayType.COLUMN) + " in COLUMN, hover_effect SHINE in CARD and NONE elsewhere, style FILLED"
                                  + " in CARD and NONE elsewhere. The first change of a list made before these options that holds no link"
                                  + " also sets radius " + LinkStyleUtils.NEW_LIST_RADIUS + ", border, link_colors and display_in_row"
                                  + " true, h_align START and v_align CENTER; one that holds links keeps the rest of its look"));
    properties.put(HEADER, translationsSchema(MAX_TEXT_LENGTH, "Header per language tag, replacing every language; {} removes the header"));
    properties.put(SHOW_ICON, booleanSchema("Shows the link icons"));
    properties.put(ICON_SIZE,
                   integerSchema("Icon size in pixels, from " + MIN_ICON_SIZE + " to " + MAX_ICON_SIZE
                       + ", which a card follows; a stored size sent back unchanged is kept"));
    properties.put(SHOW_NAME, booleanSchema("Shows the link names"));
    properties.put(SHOW_DESCRIPTION, booleanSchema("Shows the link descriptions"));
    properties.put(SEE_MORE, stringSchema("See more target: an http(s) URL or a path of the platform; an empty text removes it"));
    properties.put(H_ALIGN, enumSchema(enumNames(LinkAlignType.class), "Horizontal alignment"));
    properties.put(V_ALIGN, enumSchema(enumNames(LinkAlignType.class), "Vertical alignment"));
    properties.put(RADIUS,
                   stringSchema("CARD type only: the corners in pixels, 0 to " + LinkStyleUtils.MAX_RADIUS
                       + ", one for all or four joined by '-', top left first then clockwise"));
    properties.put(STYLE,
                   enumSchema(enumNames(LinkStyle.class),
                              "How each card, each link of a ROW or each icon of a COLUMN is drawn: NONE the colored icon alone, FILLED"
                                  + " filled with the color, the icon turning white or black, or keeping the page's icon color, the theme's or"
                                  + " the one the layout editor sets, where it stays readable on a light fill, TINT a soft tint of the color,"
                                  + " OUTLINE a border of the color"));
    properties.put(BORDER, booleanSchema("CARD type with the FILLED style only: a light ring around each link"));
    properties.put(HOVER_EFFECT,
                   enumSchema(enumNames(LinkHoverEffect.class),
                              "CARD and ROW types only: the animation of a link under the mouse or the keyboard focus. LIFT rises"
                                  + " slightly, with a shadow under a card, POP grows slightly, SHINE passes a light over the link"));
    properties.put(LINK_COLORS,
                   booleanSchema("true: each link takes its own color, color being the one of a link without any; false: every link takes"
                       + " color"));
    properties.put(COLOR,
                   stringSchema("Color of the links, as link_colors says, #RRGGBB or #RRGGBBAA; an empty text restores the page's icon"
                       + " color, the one the layout editor sets or else the theme's"));
    properties.put(NAME_POSITION,
                   enumSchema(enumNames(LinkNamePosition.class),
                              "CARD type only: the name and the description inside the card or below it; always below a circle"));
    properties.put(DISPLAY_IN_ROW,
                   booleanSchema("CARD and ROW types only: true keeps the links on one line, which scrolls; false wraps them"));
    properties.put(LINKS, arraySchema(objectSchema(link), "The links, in order, replacing the stored list; [] removes them all"));
    return objectSchema(properties);
  }

  @Override
  public Map<String, Object> read(ApplicationSettingsContext context) throws IllegalAccessException, ObjectNotFoundException {
    String name = context.getPreferences().get(NAME_PREFERENCE);
    if (StringUtils.isBlank(name)) {
      LinkData initial = getInitialData(context);
      return initial == null ? null : toSettings(initialSetting(initial), initialLinks(initial)); // NOSONAR
    }
    LinkSetting setting = linkService.getLinkSettingByName(name, null, getIdentity(context));
    if (setting == null) {
      return null; // NOSONAR
    }
    return toSettings(setting, linkService.getLinks(name, null, true));
  }

  private Map<String, Object> toSettings(LinkSetting setting, List<Link> links) {
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put(TYPE, setting.getType() == null ? null : setting.getType().name());
    settings.put(HEADER, withoutBlankTexts(setting.getHeader()));
    settings.put(SHOW_ICON, setting.isShowIcon());
    settings.put(ICON_SIZE, getShownIconSize(setting));
    settings.put(SHOW_NAME, setting.isShowName());
    settings.put(SHOW_DESCRIPTION, setting.isShowDescription());
    settings.put(SEE_MORE, StringUtils.defaultString(setting.getSeeMore()));
    settings.put(H_ALIGN, setting.getHAlign() == null ? null : setting.getHAlign().name());
    settings.put(V_ALIGN, setting.getVAlign() == null ? null : setting.getVAlign().name());
    settings.put(RADIUS, setting.getRadius());
    settings.put(STYLE, setting.getStyle() == null ? null : setting.getStyle().name());
    settings.put(BORDER, setting.getBorder());
    settings.put(HOVER_EFFECT, setting.getHoverEffect() == null ? null : setting.getHoverEffect().name());
    settings.put(LINK_COLORS, setting.getLinkColors());
    settings.put(COLOR, StringUtils.defaultString(setting.getColor()));
    settings.put(NAME_POSITION, setting.getNamePosition() == null ? null : setting.getNamePosition().name());
    settings.put(DISPLAY_IN_ROW, setting.getListInRow());
    settings.put(LINKS, links.stream().map(this::toLinkSettings).toList());
    return settings;
  }

  @Override
  public void validate(ApplicationSettingsContext context, Map<String, Object> settings) throws IllegalAccessException,
                                                                                         ObjectNotFoundException {
    Identity identity = requireEditor(context);
    LinkSetting source = getReadableSource(context, identity);
    LinkData initial = source == null ? getInitialData(context) : null;
    mergeSetting(source == null ? initialSetting(initial) : source, settings);
    mergeLinks(source == null ? initialLinks(initial) : getSourceLinks(source), settings);
  }

  @Override
  public void apply(ApplicationSettingsContext context, Map<String, Object> settings) throws IllegalAccessException,
                                                                                      ObjectNotFoundException {
    Identity identity = requireEditor(context);
    LinkSetting source = getReadableSource(context, identity);
    LinkData initial = source == null ? getInitialData(context) : null;
    LinkSetting base = source == null ? initialSetting(initial) : source;
    LinkSetting setting = mergeSetting(base, settings);
    if (source != null && applicationSettingsService.isOwner(context)
        && StringUtils.equals(source.getPageReference(), context.getPageReference())) {
      linkService.saveLinkSetting(setting, mergeLinks(getSourceLinks(source), settings), identity);
    } else {
      List<Link> links = source == null ? linkService.toLinkCopies(initialLinks(initial))
                                        : linkService.getLinkCopies(source.getName());
      Map<String, Object> unchanged = toSettings(base == null ? newSetting() : base, links);
      links = mergeLinks(links, settings);
      if (unchanged.equals(toSettings(setting, links))) {
        // Nothing to copy for a window that does not own its setting
        return;
      }
      if (initial != null && keepsInitialFormerLook(initial, setting)) {
        // The data names no stored list to compare with: its own look is the one the list was saved with
        LinkStyleUtils.keepFormerLook(setting);
      }
      String name = generateSettingName(context);
      linkService.copyLinkSetting(name, context.getPageReference(), context.getSpaceId(), setting, links, identity);
      Map<String, String> keys = new LinkedHashMap<>();
      keys.put(NAME_PREFERENCE, name);
      if (initial != null) {
        keys.put(DATA_INIT_PREFERENCE, null);
      }
      applicationSettingsService.markOwner(context, keys);
    }
  }

  /**
   * @return the links the window's {@code data.init} preference holds, with
   *         their setting, null when the window carries no such preference
   */
  private LinkData getInitialData(ApplicationSettingsContext context) {
    String data = context.getPreferences().get(DATA_INIT_PREFERENCE);
    return StringUtils.isBlank(data) ? null : JsonUtils.fromJsonString(data, LinkData.class);
  }

  /**
   * The window's data names its source list only through
   * {@code LinkData#getSourceName()}, which a site draft's export sets: the
   * name its setting carries, in data a template stored, names none
   */
  private LinkSetting initialSetting(LinkData initial) {
    if (initial == null || initial.getLinkSetting() == null) {
      return null;
    }
    LinkSetting linkSetting = initial.getLinkSetting().clone();
    linkSetting.setName(initial.getSourceName());
    // As the Service read does, so that a value the read returned is accepted when sent back
    LinkStyleUtils.resolveLook(linkSetting, CollectionUtils.isNotEmpty(initial.getLinks()));
    return linkSetting;
  }

  private boolean keepsInitialFormerLook(LinkData initial, LinkSetting setting) {
    LinkSetting stored = initial.getLinkSetting();
    return stored != null
           && LinkStyleUtils.keepsFormerLook(stored,
                                             stored.getStyle() == null && CollectionUtils.isNotEmpty(initial.getLinks()),
                                             setting);
  }

  private List<Link> initialLinks(LinkData initial) {
    if (initial == null || initial.getLinks() == null) {
      return Collections.emptyList();
    }
    initial.getLinks().forEach(link -> link.setColor(LinkStyleUtils.getColor(link.getColor())));
    return new ArrayList<>(initial.getLinks());
  }

  private Identity requireEditor(ApplicationSettingsContext context) throws IllegalAccessException {
    if (context.isSiteContainer() && StringUtils.isBlank(context.getPageReference())) {
      throw siteWithoutPage();
    }
    Identity identity = getIdentity(context);
    if (identity == null || StringUtils.isBlank(context.getPageReference())
        || !cmsService.hasEditPermission(identity, context.getPageReference(), context.getSpaceId())) {
      throw new IllegalAccessException(ApplicationSettingsService.APPLICATION_NOT_ALLOWED);
    }
    return identity;
  }

  /**
   * @return the setting the window's {@code name} preference designates,
   *         with its header translations, null when it designates none
   * @throws IllegalAccessException when the user may not read it: the
   *                                  preference is client-writable
   */
  private LinkSetting getReadableSource(ApplicationSettingsContext context, Identity identity) throws IllegalAccessException {
    String name = context.getPreferences().get(NAME_PREFERENCE);
    if (StringUtils.isBlank(name) || !linkService.hasLinkSetting(name)) {
      return null;
    }
    if (!linkService.hasAccessPermission(name, identity)) {
      throw new IllegalAccessException(ApplicationSettingsService.APPLICATION_NOT_ALLOWED);
    }
    return linkService.getLinkSettingByName(name, null, true);
  }

  private List<Link> getSourceLinks(LinkSetting source) {
    return source == null ? Collections.emptyList() : linkService.getLinks(source.getName(), null, true);
  }

  private LinkSetting mergeSetting(LinkSetting source, Map<String, Object> settings) {
    requireKnownOptions(settings, OPTIONS);
    LinkSetting setting = source == null ? newSetting() : source.clone();
    int storedIconSize = getShownIconSize(setting);
    Set<String> languages = getLanguages(localeConfigService);
    if (settings.containsKey(TYPE)) {
      LinkDisplayType type = toEnum(settings.get(TYPE), TYPE, LinkDisplayType.class);
      if (type != setting.getType()) {
        LinkStyleUtils.pickLayout(setting, type);
      }
    }
    if (settings.containsKey(HEADER)) {
      setting.setHeader(toTranslations(settings.get(HEADER), HEADER, MAX_TEXT_LENGTH, languages));
    }
    if (settings.containsKey(SHOW_ICON)) {
      setting.setShowIcon(toBoolean(settings.get(SHOW_ICON), SHOW_ICON));
    }
    if (settings.containsKey(ICON_SIZE) && !settings.get(ICON_SIZE).equals(getShownIconSize(setting))) {
      // The size read before the change of type is accepted back, even out of the range
      boolean stored = settings.get(ICON_SIZE).equals(storedIconSize);
      setting.setIconSize(stored ? storedIconSize : toInt(settings.get(ICON_SIZE), ICON_SIZE, MIN_ICON_SIZE, MAX_ICON_SIZE));
    }
    if (settings.containsKey(SHOW_NAME)) {
      setting.setShowName(toBoolean(settings.get(SHOW_NAME), SHOW_NAME));
    }
    if (settings.containsKey(SHOW_DESCRIPTION)) {
      setting.setShowDescription(toBoolean(settings.get(SHOW_DESCRIPTION), SHOW_DESCRIPTION));
    }
    if (settings.containsKey(SEE_MORE)) {
      Object seeMore = settings.get(SEE_MORE);
      if ("".equals(seeMore)) {
        setting.setSeeMore(null);
      } else if (!seeMore.equals(setting.getSeeMore())) {
        setting.setSeeMore(toUrl(seeMore, SEE_MORE));
      }
    }
    if (settings.containsKey(H_ALIGN)) {
      setting.setHAlign(toEnum(settings.get(H_ALIGN), H_ALIGN, LinkAlignType.class));
    }
    if (settings.containsKey(V_ALIGN)) {
      setting.setVAlign(toEnum(settings.get(V_ALIGN), V_ALIGN, LinkAlignType.class));
    }
    mergeStyle(setting, settings);
    return setting;
  }

  private void mergeStyle(LinkSetting setting, Map<String, Object> settings) {
    if (settings.containsKey(RADIUS)) {
      String radius = LinkStyleUtils.getRadius(String.valueOf(settings.get(RADIUS)));
      if (radius == null) {
        throw notAccepted(RADIUS);
      }
      setting.setRadius(radius);
    }
    if (settings.containsKey(STYLE)) {
      setting.setStyle(toEnum(settings.get(STYLE), STYLE, LinkStyle.class));
    }
    if (settings.containsKey(BORDER)) {
      setting.setBorder(toBoolean(settings.get(BORDER), BORDER));
    }
    if (settings.containsKey(HOVER_EFFECT)) {
      setting.setHoverEffect(toEnum(settings.get(HOVER_EFFECT), HOVER_EFFECT, LinkHoverEffect.class));
    }
    if (settings.containsKey(LINK_COLORS)) {
      setting.setLinkColors(toBoolean(settings.get(LINK_COLORS), LINK_COLORS));
    }
    if (settings.containsKey(COLOR)) {
      setting.setColor(toColor(settings.get(COLOR), COLOR));
    }
    if (settings.containsKey(NAME_POSITION)) {
      setting.setNamePosition(toEnum(settings.get(NAME_POSITION), NAME_POSITION, LinkNamePosition.class));
    }
    if (settings.containsKey(DISPLAY_IN_ROW)) {
      setting.setListInRow(toBoolean(settings.get(DISPLAY_IN_ROW), DISPLAY_IN_ROW));
    }
  }

  /**
   * @return the color, null for an empty text, which removes it
   */
  private static String toColor(Object value, String option) {
    if ("".equals(value)) {
      return null;
    }
    String color = value instanceof String text ? LinkStyleUtils.getColor(text) : null;
    if (color == null) {
      throw notAccepted(option);
    }
    return color;
  }

  /**
   * @param  baseLinks               the links to start from, carrying the
   *                                   ids the read returned
   * @return                         the base links when the settings do not
   *                                 give the list, else the given list in
   *                                 order, a link given with an id being the
   *                                 base link of that id with the given
   *                                 values
   * @throws ObjectNotFoundException when a given id is not a base link
   */
  private List<Link> mergeLinks(List<Link> baseLinks, Map<String, Object> settings) throws ObjectNotFoundException {
    if (!settings.containsKey(LINKS)) {
      return baseLinks;
    }
    if (!(settings.get(LINKS) instanceof List<?> items)) {
      throw notAccepted(LINKS);
    }
    Set<String> languages = getLanguages(localeConfigService);
    String defaultLanguage = localeConfigService.getDefaultLocaleConfig().getLocale().toLanguageTag();
    List<Long> givenIds = new ArrayList<>();
    List<Link> links = new ArrayList<>();
    for (Object item : items) {
      if (!(item instanceof Map<?, ?> map)) {
        throw notAccepted(LINKS);
      }
      @SuppressWarnings("unchecked")
      Map<String, Object> values = (Map<String, Object>) map;
      requireKnownOptions(values, LINK_OPTIONS);
      Link link;
      if (values.containsKey(LINK_ID)) {
        long id = toId(values.get(LINK_ID), LINK_ID);
        if (givenIds.contains(id)) {
          throw notAccepted(LINK_ID);
        }
        link = baseLinks.stream().filter(l -> l.getId() == id).findFirst().orElse(null);
        if (link == null) {
          throw new ObjectNotFoundException(LINK_NOT_FOUND);
        }
        givenIds.add(id);
      } else {
        link = new Link(0, new HashMap<>(), new HashMap<>(), null, null, false, 0, 0);
      }
      if (values.containsKey(LINK_NAME)) {
        link.setName(toTranslations(values.get(LINK_NAME), LINK_NAME, MAX_NAME_LENGTH, languages));
      }
      if (values.containsKey(LINK_DESCRIPTION)) {
        link.setDescription(toTranslations(values.get(LINK_DESCRIPTION), LINK_DESCRIPTION, MAX_TEXT_LENGTH, languages));
      }
      if (values.containsKey(LINK_URL) && !values.get(LINK_URL).equals(link.getUrl())) {
        link.setUrl(toUrl(values.get(LINK_URL), LINK_URL));
      }
      if (values.containsKey(LINK_SAME_TAB)) {
        link.setSameTab(toBoolean(values.get(LINK_SAME_TAB), LINK_SAME_TAB));
      }
      if (values.containsKey(LINK_COLOR)) {
        link.setColor(toColor(values.get(LINK_COLOR), LINK_COLOR));
      }
      if (link.getName() == null || StringUtils.isBlank(link.getName().get(defaultLanguage))) {
        throw notAccepted(LINK_NAME);
      }
      if (StringUtils.isBlank(link.getUrl())) {
        throw notAccepted(LINK_URL);
      }
      link.setOrder(links.size());
      links.add(link);
    }
    return links;
  }

  /**
   * @return the size the Links views show the icons at, as LinksList.vue
   *         decides it when the icons are shown: the stored size, else the
   *         legacy large icon flag's size; a stored size the drawer would not
   *         set is returned as is, the limit of the cards included, and
   *         kept when sent back unchanged
   */
  @SuppressWarnings("deprecation")
  private static int getShownIconSize(LinkSetting setting) {
    if (setting.getIconSize() != 0) {
      return setting.getIconSize();
    }
    return setting.isLargeIcon() ? LARGE_ICON_SIZE : DEFAULT_ICON_SIZE;
  }

  private Map<String, Object> toLinkSettings(Link link) {
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put(LINK_ID, link.getId());
    settings.put(LINK_NAME, withoutBlankTexts(link.getName()));
    settings.put(LINK_DESCRIPTION, withoutBlankTexts(link.getDescription()));
    settings.put(LINK_URL, link.getUrl());
    settings.put(LINK_SAME_TAB, link.isSameTab());
    settings.put(LINK_COLOR, StringUtils.defaultString(link.getColor()));
    return settings;
  }

  private LinkSetting newSetting() {
    LinkSetting setting = LinkStyleUtils.newLinkSetting();
    setting.setHeader(Collections.singletonMap(localeConfigService.getDefaultLocaleConfig().getLocale().toLanguageTag(),
                                               LinkStyleUtils.NEW_LIST_HEADER));
    return setting;
  }

  private String generateSettingName(ApplicationSettingsContext context) {
    String name;
    do {
      name = SETTING_NAME_PREFIX + "-" + context.getApplicationId() + "-" + UUID.randomUUID();
    } while (linkService.hasLinkSetting(name));
    return name;
  }

  private Identity getIdentity(ApplicationSettingsContext context) {
    return userAcl.getUserIdentity(context.getUsername());
  }

  private static Map<String, String> withoutBlankTexts(Map<String, String> texts) {
    Map<String, String> result = new LinkedHashMap<>();
    if (texts != null) {
      texts.forEach((language, text) -> {
        if (StringUtils.isNotBlank(text)) {
          result.put(language, text);
        }
      });
    }
    return result;
  }

  private static <E extends Enum<E>> List<String> enumNames(Class<E> type) {
    return Arrays.stream(type.getEnumConstants()).map(Enum::name).toList();
  }

}
