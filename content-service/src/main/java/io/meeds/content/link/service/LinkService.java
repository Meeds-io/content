/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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
package io.meeds.content.link.service;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.stream.Collectors;

import org.apache.commons.codec.binary.Base64;
import org.apache.commons.collections.MapUtils;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.commons.file.services.FileStorageException;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.navigation.GenericScope;
import org.exoplatform.portal.mop.navigation.NavigationContext;
import org.exoplatform.portal.mop.navigation.NodeContext;
import org.exoplatform.portal.mop.navigation.NodeModel;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.mop.service.NavigationService;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.IdentityConstants;
import org.exoplatform.upload.UploadResource;
import org.exoplatform.upload.UploadService;

import io.meeds.content.link.model.Link;
import io.meeds.content.link.model.LinkData;
import io.meeds.content.link.model.LinkSetting;
import io.meeds.content.link.model.LinkWithIconAttachment;
import io.meeds.content.link.model.LinkWithImageContent;
import io.meeds.content.link.plugin.LinkSettingTranslationPlugin;
import io.meeds.content.link.plugin.LinkTranslationPlugin;
import io.meeds.content.link.storage.LinkStorage;
import io.meeds.content.link.utils.LinkStyleUtils;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.hidden.service.HiddenApplicationService;
import io.meeds.social.translation.model.TranslationField;
import io.meeds.social.translation.service.TranslationService;

import lombok.SneakyThrows;

@Service
public class LinkService {

  public static final String    LINKS_CREATED_EVENT            = "links.created";

  public static final String    LINKS_UPDATED_EVENT            = "links.updated";

  public static final String    NO_ASSOCIATED_PAGE_TO_LINK     = "Link setting with name '%s' doesn't have an associated page";

  public static final String    PAGE_NOT_ACCESSIBLE_FOR_USER   = "Page %s isn't accessible for user %s";

  public static final String    PAGE_NOT_EDITABLE_BY_USER      = "Page %s isn't modifiable by user %s";

  public static final String    LINK_SETTING_PAGE_IS_MANDATORY = "link setting page is mandatory";

  public static final String    LINK_SETTING_NAME_IS_MANDATORY = "link setting name is mandatory";

  public static final String    LINK_SETTING_COLOR_IS_INVALID  = "links.invalidColor";

  public static final String    LINK_SETTING_RADIUS_IS_INVALID = "links.invalidRadius";

  public static final String    LINK_COLOR_IS_INVALID          = "links.invalidLinkColor";

  public static final String    LINK_SETTING_ICON_SIZE_IS_INVALID = "links.invalidIconSize";

  public static final String    ERROR_READING_ICON             = "Error while reading link icon fir setting '%s' with id '%s'";

  public static final String    FILE_API_NAMESPACE             = "links";

  public static final String    DEFAULT_ICON_MIME_TYPE         = "image/png";

  public static final String    DEFAULT_ICON_FILE_NAME         = "icon.png";

  public static final String    LINK_SETTINGS_HEADER_FIELD     = "header";

  public static final String    LINK_NAME_FIELD                = "name";

  public static final String    LINK_DESCRIPTION_FIELD         = "description";

  /** Application type of the links applications a user may hide */
  public static final String    LINK_APPLICATION_TYPE          = "links";

  private static final Log      LOG                            = ExoLogger.getLogger(LinkService.class);

  @Autowired
  protected ListenerService     listenerService;

  @Autowired
  protected FileService         fileService;

  @Autowired
  protected UploadService       uploadService;

  @Autowired
  protected TranslationService  translationService;

  @Autowired
  protected LocaleConfigService localeConfigService;

  @Autowired
  protected CMSService          cmsService;

  @Autowired
  protected LinkStorage         linkStorage;

  @Autowired
  protected LayoutService       layoutService;

  @Autowired
  protected NavigationService   navigationService;

  @Autowired
  protected UserACL             userACL;

  @Autowired
  protected HiddenApplicationService hiddenApplicationService;

  /**
   * @param linkSettingName {@link LinkSetting} unique name
   * @param identity User Acl {@link Identity} getting access to links
   * @return {@link LinkSetting} corresponding to name or null if not exists
   * @throws IllegalAccessException when user isn't allowed to access link
   *           settings
   */
  public LinkSetting getLinkSettingByName(String linkSettingName,
                                          String language,
                                          Identity identity) throws IllegalAccessException {
    LinkSetting linkSetting = getLinkSettingByName(linkSettingName, language, true);
    if (linkSetting == null) {
      return null;
    }
    if (!hasAccessPermission(linkSettingName, identity)) {
      throw new IllegalAccessException(String.format(PAGE_NOT_ACCESSIBLE_FOR_USER,
                                                     linkSetting.getPageReference(),
                                                     identity == null ? IdentityConstants.ANONIM : identity.getUserId()));
    } else {
      return linkSetting;
    }
  }

  /**
   * @param linkSettingName {@link LinkSetting} unique name
   * @return {@link LinkSetting} corresponding to name or null if not exists.
   *         The result will not include translation field for header
   */
  public LinkSetting getLinkSettingByName(String linkSettingName) {
    return getLinkSettingByName(linkSettingName, null, false);
  }

  /**
   * @param linkSettingName {@link LinkSetting} unique name
   * @param language language to consider in header field translation
   * @param includeTranslations whether to include translations of header or not
   * @return {@link LinkSetting} corresponding to name or null if not exists
   */
  public LinkSetting getLinkSettingByName(String linkSettingName, String language, boolean includeTranslations) {
    LinkSetting linkSetting = resolveLook(linkStorage.getLinkSetting(linkSettingName));
    if (linkSetting != null && includeTranslations) {
      Map<String, String> header = getTranslations(LinkSettingTranslationPlugin.LINK_SETTINGS_OBJECT_TYPE,
                                                   linkSetting.getId(),
                                                   LINK_SETTINGS_HEADER_FIELD,
                                                   language);
      linkSetting.setHeader(header);
    }
    return linkSetting;
  }

  /**
   * @param linkSettingId {@link LinkSetting} technical id
   * @return {@link LinkSetting} corresponding to id or null if not exists
   */
  public LinkSetting getLinkSettingById(long linkSettingId) {
    return resolveLook(linkStorage.getLinkSetting(linkSettingId));
  }

  /**
   * @param linkSettingName {@link LinkSetting} name
   * @return true if setting name exists else false
   */
  public boolean hasLinkSetting(String linkSettingName) {
    return linkStorage.hasLinkSetting(linkSettingName);
  }

  /**
   * @param  pageReference a page reference
   * @return               the names of the link settings recorded under it,
   *                       whether a window still names them or not. No right
   *                       is checked: a name gives no access to its setting.
   */
  public List<String> getLinkSettingNames(String pageReference) {
    return linkStorage.getLinkSettingNames(pageReference);
  }

  /**
   * @param linkId {@link LinkSetting} technical id
   * @return {@link LinkSetting} corresponding to {@link Link} id or null if not
   *         exists
   */
  public LinkSetting getLinkSettingByLinkId(long linkId) {
    return resolveLook(linkStorage.getLinkSettingByLinkId(linkId));
  }

  /**
   * Creates a new Instance of {@link LinkSetting} to associate to a page
   * 
   * @param name unique {@link LinkSetting} name
   * @param pageReference {@link Page} key composite reference
   * @param spaceId space identifier where the page is displayed
   * @return created {@link LinkSetting}
   */
  public LinkSetting initLinkSetting(String name, String pageReference, long spaceId) {
    if (StringUtils.isBlank(name)) {
      throw new IllegalArgumentException(LINK_SETTING_NAME_IS_MANDATORY);
    }
    if (StringUtils.isBlank(pageReference)) {
      throw new IllegalArgumentException(LINK_SETTING_PAGE_IS_MANDATORY);
    }
    boolean created = !linkStorage.hasLinkSetting(name);
    LinkSetting linkSetting = linkStorage.initLinkSetting(name, pageReference, spaceId);
    if (created) {
      saveNewListHeader(linkSetting);
    }
    broadcast(LINKS_CREATED_EVENT, null, linkSetting);
    return linkSetting;
  }

  /**
   * @param linkSetting {@link LinkSetting} to create/update
   * @param links {@link List} of {@link Link} to create/update
   * @param identity User Acl {@link Identity} making the operation
   * @return saved {@link LinkSetting}
   * @throws IllegalAccessException when user isn't allowed to write link
   *           settings
   * @throws ObjectNotFoundException when {@link LinkSetting} not found
   * @throws IllegalArgumentException when a color, the corners or the icon
   *           size are not accepted
   */
  public LinkSetting saveLinkSetting(LinkSetting linkSetting, List<Link> links, Identity identity) throws IllegalAccessException,
                                                                                                   ObjectNotFoundException {
    String linkSettingName = linkSetting.getName();
    if (linkStorage.getLinkSetting(linkSettingName) == null) {
      throw new ObjectNotFoundException("Link setting not found");
    }
    if (!hasEditPermission(linkSettingName, identity)) {
      throw new IllegalAccessException(String.format(PAGE_NOT_EDITABLE_BY_USER,
                                                     linkStorage.getLinkSetting(linkSettingName).getPageReference(),
                                                     identity == null ? IdentityConstants.ANONIM : identity.getUserId()));
    }

    LinkSetting existingLinkSetting = saveLinkSetting(linkSetting, links);

    existingLinkSetting.setHeader(linkSetting.getHeader());
    broadcast(LINKS_UPDATED_EVENT, identity.getUserId(), existingLinkSetting);
    return existingLinkSetting;
  }

  /**
   * @param linkSetting {@link LinkSetting} to create/update
   * @param links {@link List} of {@link Link} to create/update
   * @return saved {@link LinkSetting}, its look values as stored
   * @throws ObjectNotFoundException when {@link LinkSetting} not found
   * @throws IllegalArgumentException when a color, the corners or the icon
   *           size are not accepted
   */
  @SuppressWarnings("deprecation")
  public LinkSetting saveLinkSetting(LinkSetting linkSetting, List<Link> links) throws ObjectNotFoundException {
    checkStyle(linkSetting, links);
    String linkSettingName = linkSetting.getName();
    LinkSetting existingLinkSetting = linkStorage.getLinkSetting(linkSettingName);
    boolean formerLook = keepsFormerLook(existingLinkSetting, linkSetting);
    existingLinkSetting.setType(linkSetting.getType());
    existingLinkSetting.setVAlign(linkSetting.getVAlign());
    existingLinkSetting.setHAlign(linkSetting.getHAlign());
    existingLinkSetting.setLargeIcon(linkSetting.isLargeIcon());
    existingLinkSetting.setIconSize(linkSetting.getIconSize());
    existingLinkSetting.setSeeMore(linkSetting.getSeeMore());
    existingLinkSetting.setShowName(linkSetting.isShowName());
    existingLinkSetting.setShowIcon(linkSetting.isShowIcon());
    existingLinkSetting.setShowDescription(linkSetting.isShowDescription());
    setStyle(existingLinkSetting, linkSetting);
    if (formerLook) {
      LinkStyleUtils.keepFormerLook(existingLinkSetting);
    }
    boolean hidingDisabled = existingLinkSetting.isAllowHide() && !linkSetting.isAllowHide();
    existingLinkSetting.setAllowHide(linkSetting.isAllowHide());
    if (hidingDisabled) {
      // Turned off, the option clears every user's choice: turned on again, the
      // application shows to everyone until they hide it again. The option is
      // saved after, so that a failure in between leaves it on, and saving it
      // off again clears the remaining choices
      hiddenApplicationService.clearHiddenChoices(LINK_APPLICATION_TYPE, linkSettingName);
    }
    existingLinkSetting = linkStorage.saveLinkSetting(existingLinkSetting);

    List<Link> existingLinks = getLinks(linkSettingName);
    if (CollectionUtils.isEmpty(existingLinks)) {
      existingLinks = Collections.emptyList();
    }
    if (CollectionUtils.isEmpty(links)) {
      links = Collections.emptyList();
    }
    setLinkColors(links);
    processNewLinks(linkSettingName, existingLinks, links);
    processUpdatedLinks(linkSettingName, existingLinks, links);
    processDeletedLinks(linkSettingName, existingLinks, links);
    saveLinkTranslationLabels(LinkSettingTranslationPlugin.LINK_SETTINGS_OBJECT_TYPE,
                              existingLinkSetting.getId(),
                              linkSetting.getHeader(),
                              LINK_SETTINGS_HEADER_FIELD);
    return existingLinkSetting;
  }

  /**
   * Saves a complete configuration for Links representation
   * 
   * @param linkSettingName Target {@link LinkSetting} name
   * @param linkData {@link LinkData} containing {@link LinkSetting} and the
   *          {@link List} of {@link Link}. When it allows hiding and names
   *          its source ({@code LinkData#getSourceName()}, which only a site
   *          draft's export sets), the users who hid that source keep the
   *          target hidden, provided the source still exists, allows hiding
   *          and the user importing it may read it: the window that imports
   *          it takes the target's name
   * @param identity User Acl {@link Identity} rendering the window that
   *          imports the data
   * @throws ObjectNotFoundException when target setting name doesn't exist
   */
  public void saveLinkData(String linkSettingName, LinkData linkData, Identity identity) throws ObjectNotFoundException {
    LinkSetting linkSetting = linkData.getLinkSetting();
    if (linkSetting != null) {
      String sourceName = linkData.getSourceName();
      LinkSetting originalLinkSetting = getLinkSettingByName(linkSettingName);
      linkSetting.setId(originalLinkSetting.getId());
      linkSetting.setName(originalLinkSetting.getName());
      linkSetting.setLastModified(originalLinkSetting.getLastModified());
      linkSetting.setPageReference(originalLinkSetting.getPageReference());
      linkSetting.setSpaceId(originalLinkSetting.getSpaceId());
      List<LinkWithImageContent> linkWithImageContents = linkData.getLinks();
      List<Link> links = linkWithImageContents.stream().map(l -> {
        LinkWithIconAttachment linkWithIconAttachment = new LinkWithIconAttachment(l);
        linkWithIconAttachment.setIconFileId(0);
        linkWithIconAttachment.setId(0);

        String imageContent = l.getImageContent();
        if (StringUtils.isNotBlank(imageContent)) {
          try {
            byte[] imageContentBytes = Base64.decodeBase64(imageContent);
            linkWithIconAttachment.setInputStream(new ByteArrayInputStream(imageContentBytes));
          } catch (Exception e) {
            LOG.warn("Error while creating UploadId for link {} icon", l.getUrl(), e);
          }
        }
        return (Link) linkWithIconAttachment;
      }).toList();
      // A look value that is not accepted is stored unset rather than refusing the page's data
      LinkStyleUtils.sanitizeLook(linkSetting);
      setLinkColors(links);
      saveLinkSetting(linkSetting, links);
      if (linkSetting.isAllowHide() && isReadableHidableSource(sourceName, linkSettingName, identity)) {
        hiddenApplicationService.copyHiddenChoices(LINK_APPLICATION_TYPE, sourceName, linkSettingName);
      }
    }
  }

  /**
   * The source a window's imported data names comes from a preference: it is
   * trusted only when it exists, still allows hiding and the user may read it
   */
  private boolean isReadableHidableSource(String sourceName, String targetName, Identity identity) {
    if (identity == null
        || StringUtils.isBlank(sourceName)
        || StringUtils.equals(sourceName, targetName)
        || !hasLinkSetting(sourceName)) {
      return false;
    }
    LinkSetting source = getLinkSettingByName(sourceName);
    return source != null && source.isAllowHide() && hasAccessPermission(sourceName, identity);
  }

  /**
   * Creates a {@link LinkSetting} for a page from a copy of another one's
   * options and links: the links are created anew, ids reset, each with the
   * icon its input stream carries. When the copy allows hiding, the users who
   * hid the copied {@link LinkSetting}, the one {@code linkSetting} is named
   * after, keep the copy hidden, provided it exists, allows hiding and the
   * editor may read it: the window takes the copy's name
   * 
   * @param linkSettingName unique name of the {@link LinkSetting} to create
   * @param pageReference {@link Page} key composite reference
   * @param spaceId space identifier where the page is displayed
   * @param linkSetting the options of the created {@link LinkSetting}
   * @param links the links to create, as {@link #getLinkCopies(String)} or
   *          {@link #toLinkCopies(List)} return them
   * @param identity User Acl {@link Identity} making the operation
   * @return created {@link LinkSetting}
   * @throws IllegalAccessException when user isn't allowed to write the
   *           created link setting
   * @throws ObjectNotFoundException when the created {@link LinkSetting} is
   *           not found
   */
  public LinkSetting copyLinkSetting(String linkSettingName,
                                     String pageReference,
                                     long spaceId,
                                     LinkSetting linkSetting,
                                     List<Link> links,
                                     Identity identity) throws IllegalAccessException, ObjectNotFoundException {
    links.forEach(link -> link.setId(0));
    String sourceName = linkSetting.getName();
    LinkSetting source = getStoredLinkSetting(sourceName);
    if (keepsFormerLook(source, linkSetting)) {
      // The copy of a list saved before the looks draws as its source does, its other look values as sent
      LinkStyleUtils.keepFormerLook(linkSetting);
    }
    initLinkSetting(linkSettingName, pageReference, spaceId);
    linkSetting.setName(linkSettingName);
    // Template data: a value that is not accepted is unset, and an unset one stays so
    LinkStyleUtils.sanitizeLook(linkSetting);
    setLinkColors(links);
    LinkSetting copy = saveLinkSetting(linkSetting, links, identity);
    if (linkSetting.isAllowHide() && isReadableHidableSource(sourceName, linkSettingName, identity)) {
      // The window takes the copy's name: the users who hid it keep it hidden
      hiddenApplicationService.copyHiddenChoices(LINK_APPLICATION_TYPE, sourceName, linkSettingName);
    }
    return copy;
  }

  /**
   * @param linkSettingName {@link LinkSetting} unique name
   * @return the links of the {@link LinkSetting}, each carrying its icon's
   *         content, to be created in a copy by
   *         {@link #copyLinkSetting(String, String, long, LinkSetting, List, Identity)}
   * @throws ObjectNotFoundException when {@link LinkSetting} not found
   */
  public List<Link> getLinkCopies(String linkSettingName) throws ObjectNotFoundException {
    return toLinkCopies(getLinkDataByName(linkSettingName).getLinks());
  }

  /**
   * @param links the links to copy, a {@link LinkWithImageContent} carrying
   *          its icon's content
   * @return the links, each with its id and carrying its icon's content as an
   *         input stream, no icon file, to be created in a copy by
   *         {@link #copyLinkSetting(String, String, long, LinkSetting, List, Identity)}
   */
  public List<Link> toLinkCopies(List<? extends Link> links) {
    List<Link> copies = new ArrayList<>();
    for (Link link : links) {
      LinkWithIconAttachment copy = new LinkWithIconAttachment(link);
      copy.setIconFileId(0);
      if (link instanceof LinkWithImageContent withImage && StringUtils.isNotBlank(withImage.getImageContent())) {
        copy.setInputStream(new ByteArrayInputStream(Base64.decodeBase64(withImage.getImageContent())));
      }
      copies.add(copy);
    }
    return copies;
  }

  /**
   * @param linkSettingName {@link LinkSetting} unique name
   * @return {@link LinkData} containing {@link LinkSetting} and the
   *         {@link List} of {@link Link}
   * @throws ObjectNotFoundException when {@link LinkSetting} not found
   */
  public LinkData getLinkDataByName(String linkSettingName) throws ObjectNotFoundException {
    LinkSetting linkSetting = getLinkSettingByName(linkSettingName, null, true);
    if (linkSetting == null) {
      throw new ObjectNotFoundException(String.format("Link setting with name %s wasn't found", linkSettingName));
    }
    if (linkSetting.isFormerLook()) {
      // Exported as stored, so that a list made from it draws as it does
      setStyle(linkSetting, getStoredLinkSetting(linkSettingName));
    }
    List<Link> links = getLinks(linkSettingName, null, true);
    return new LinkData(linkSetting, links.stream().map(this::toLinkWithImageContent).toList());
  }

  /**
   * @param linkSettingName {@link LinkSetting} name
   * @return corresponding {@link List} of {@link Link} associated to
   *         {@link LinkSetting} name. The name and description will be null in
   *         result.
   */
  public List<Link> getLinks(String linkSettingName) {
    return getLinks(linkSettingName, null, false);
  }

  /**
   * @param linkSettingName {@link LinkSetting} name
   * @param language language to consider in name and description fields
   *          translation
   * @param includeTranslations whether to include translations of name and
   *          description or not
   * @return corresponding {@link List} of {@link Link} associated to
   *         {@link LinkSetting} name
   */
  public List<Link> getLinks(String linkSettingName, String language, boolean includeTranslations) {
    List<Link> links = linkStorage.getLinks(linkSettingName);
    if (CollectionUtils.isEmpty(links)) {
      return Collections.emptyList();
    } else if (CollectionUtils.isNotEmpty(links) && includeTranslations) {
      for (Link link : links) {
        Map<String, String> name = getTranslations(LinkTranslationPlugin.LINKS_OBJECT_TYPE,
                                                   link.getId(),
                                                   LINK_NAME_FIELD,
                                                   language);
        link.setName(name);

        Map<String, String> description = getTranslations(LinkTranslationPlugin.LINKS_OBJECT_TYPE,
                                                          link.getId(),
                                                          LINK_DESCRIPTION_FIELD,
                                                          language);
        link.setDescription(description);
      }
    }
    return links;
  }

  /**
   * @param linkSettingName {@link LinkSetting} name
   * @param linkId {@link List} technical identifier
   * @return {@link InputStream} of Icon file if exists else null
   * @throws IOException when an error happens while reading {@link InputStream}
   *           of an existing file
   */
  public InputStream getLinkIconStream(String linkSettingName, long linkId) throws IOException {
    FileItem file = getLinkIconFile(linkSettingName, linkId);
    return file == null ? null : file.getAsStream();
  }

  /**
   * @param linkSettingName {@link LinkSetting} name
   * @param linkId {@link Link} technical identifier
   * @return {@link FileItem} of the Icon file if it exists else null. The
   *         returned file holds the original mime type of the uploaded icon
   *         (e.g. image/svg+xml), so it can be served with the right content
   *         type instead of a hardcoded one.
   * @throws IOException when an error happens while reading the icon file
   */
  public FileItem getLinkIconFile(String linkSettingName, long linkId) throws IOException {
    List<Link> links = getLinks(linkSettingName);
    Link link = CollectionUtils.isEmpty(links) ? null : links.stream().filter(l -> l.getId() == linkId).findFirst().orElse(null);
    if (link == null || link.getIconFileId() == 0) {
      return null;
    }
    try {
      return fileService.getFile(link.getIconFileId());
    } catch (FileStorageException e) {
      throw new IOException(String.format(ERROR_READING_ICON, linkSettingName, linkId), e);
    }
  }

  /**
   * @param linkSettingName {@link LinkSetting} name
   * @param identity User Acl {@link Identity} making the operation
   * @return true if has read access else false
   */
  public boolean hasAccessPermission(String linkSettingName, Identity identity) {
    LinkSetting linkSetting = getStoredLinkSetting(linkSettingName);
    if (linkSetting == null || StringUtils.isBlank(linkSetting.getPageReference())) {
      return false;
    }
    return cmsService.hasAccessPermission(identity, linkSetting.getPageReference(), linkSetting.getSpaceId());
  }

  /**
   * Deletes a Links setting with all it holds, for one who may edit it: each
   * link's icon file and labels, the links, the setting's own labels, the
   * choices of the users who hid it, then the setting.
   *
   * @param  linkSettingName         {@link LinkSetting} name
   * @param  identity                User Acl {@link Identity} deleting it
   * @throws ObjectNotFoundException when no setting has that name
   * @throws IllegalAccessException  when the user may not edit the setting
   */
  public void deleteLinkSetting(String linkSettingName, Identity identity) throws ObjectNotFoundException, IllegalAccessException {
    LinkSetting linkSetting = linkStorage.getLinkSetting(linkSettingName);
    if (linkSetting == null) {
      throw new ObjectNotFoundException(String.format("Link setting %s doesn't exist", linkSettingName));
    } else if (!hasEditPermission(linkSettingName, identity)) {
      throw new IllegalAccessException(String.format("Link setting %s isn't editable by the user", linkSettingName));
    }
    processDeletedLinks(linkSettingName, linkStorage.getLinks(linkSettingName), Collections.emptyList());
    translationService.deleteTranslationLabels(LinkSettingTranslationPlugin.LINK_SETTINGS_OBJECT_TYPE, linkSetting.getId());
    hiddenApplicationService.clearHiddenChoices(LINK_APPLICATION_TYPE, linkSettingName);
    linkStorage.deleteLinkSetting(linkSettingName);
  }

  /**
   * Asked with the setting's own type and name: where a page-rights plugin
   * answers the page it is recorded under, the page alone does not tell this
   * setting from another one recorded under it.
   * 
   * @param linkSettingName {@link LinkSetting} name
   * @param identity User Acl {@link Identity} making the operation
   * @return true if has write access else false
   */
  public boolean hasEditPermission(String linkSettingName, Identity identity) {
    LinkSetting linkSetting = getStoredLinkSetting(linkSettingName);
    if (linkSetting == null || StringUtils.isBlank(linkSetting.getPageReference())) {
      return false;
    }
    return cmsService.hasEditPermission(identity,
                                        linkSetting.getPageReference(),
                                        linkSetting.getSpaceId(),
                                        LinkSettingTranslationPlugin.LINK_SETTINGS_OBJECT_TYPE,
                                        linkSettingName);
  }

  /**
   * Tells whether a link leads to a page that exists on this instance. Only a
   * link to a page of a portal site of this platform, as
   * /portal/siteName/node/path, can be unavailable: when no node of the site
   * matches its path, when the node it designates has no page (typically a node
   * whose page belongs to an add-on that isn't installed), or when only
   * the beginning of its path matches and the deepest matching node is the page
   * that displays the links itself, so that the link would lead back to it.
   * Any other link (external, relative, to a group site...) is considered
   * available, and so is a link to a site the reader can't access, so that
   * the answer reveals nothing of that site's nodes and pages. A node whose
   * page the reader can't access counts as a node that doesn't exist, so that
   * the answer reveals nothing of it either.
   *
   * @param linkSetting {@link LinkSetting} displaying the link
   * @param url link target url
   * @param identity User Acl {@link Identity} reading the link, null for a
   *          guest
   * @return false if the link leads to a page that doesn't exist, else true
   */
  public boolean isLinkTargetAvailable(LinkSetting linkSetting, String url, Identity identity) {
    String path = StringUtils.substringBefore(StringUtils.substringBefore(StringUtils.trim(url), "#"), "?");
    String prefix = "/" + PortalContainer.getCurrentPortalContainerName() + "/";
    if (StringUtils.isBlank(path) || !path.startsWith(prefix)) {
      return true;
    }
    String[] pathParts = StringUtils.split(path.substring(prefix.length()), '/');
    if (pathParts.length < 2) {
      return true;
    }
    SiteKey siteKey = SiteKey.portal(pathParts[0]);
    PortalConfig portalConfig = layoutService.getPortalConfig(siteKey);
    if (portalConfig == null || !userACL.hasAccessPermission(portalConfig, identity)) {
      return true;
    }
    NavigationContext navigation = navigationService.loadNavigation(siteKey);
    if (navigation == null) {
      return true;
    }
    String[] nodePath = Arrays.copyOfRange(pathParts, 1, pathParts.length);
    NodeContext<NodeContext<?>> node = navigationService.loadNode(NodeModel.SELF_MODEL,
                                                                  navigation,
                                                                  GenericScope.branchShape(nodePath),
                                                                  null);
    int matchedParts = 0;
    while (node != null && matchedParts < nodePath.length) {
      NodeContext<NodeContext<?>> child = node.get(nodePath[matchedParts]);
      if (child == null || !canAccessNodePage(child, identity)) {
        break;
      }
      node = child;
      matchedParts++;
    }
    if (node == null || matchedParts == 0) {
      return false;
    }
    // A node has no page when it was created or imported with a reference to a
    // page that doesn't exist (NavigationStorageImpl#buildNodeEntity), or when
    // none of its page's profiles is active (NavigationStorageImpl#buildNodeData)
    PageKey pageKey = node.getState() == null ? null : node.getState().getPageRef();
    if (pageKey == null) {
      return false;
    } else {
      return matchedParts == nodePath.length || !StringUtils.equals(pageKey.format(), linkSetting.getPageReference());
    }
  }

  private boolean canAccessNodePage(NodeContext<?> node, Identity identity) {
    PageKey pageKey = node.getState() == null ? null : node.getState().getPageRef();
    if (pageKey == null) {
      return true;
    }
    Page page = layoutService.getPage(pageKey.format());
    return page == null || userACL.hasAccessPermission(page, identity);
  }

  /**
   * @param linkSetting {@link LinkSetting}
   * @param username user reading the application
   * @return true when the application allows hiding and the user hid it
   */
  public boolean isHidden(LinkSetting linkSetting, String username) {
    return linkSetting != null
           && linkSetting.isAllowHide()
           && hiddenApplicationService.isHidden(LINK_APPLICATION_TYPE, linkSetting.getName(), username);
  }

  private void saveNewListHeader(LinkSetting linkSetting) {
    String language = localeConfigService.getDefaultLocaleConfig().getLocale().toLanguageTag();
    try {
      saveLinkTranslationLabels(LinkSettingTranslationPlugin.LINK_SETTINGS_OBJECT_TYPE,
                                linkSetting.getId(),
                                Collections.singletonMap(language, LinkStyleUtils.NEW_LIST_HEADER),
                                LINK_SETTINGS_HEADER_FIELD);
    } catch (ObjectNotFoundException e) {
      throw new IllegalStateException("Error setting the header of the newly created link setting " + linkSetting.getId(), e);
    }
  }

  private LinkSetting resolveLook(LinkSetting linkSetting) {
    if (linkSetting != null) {
      boolean savedBefore = isSavedBefore(linkSetting);
      LinkStyleUtils.resolveLook(linkSetting, linkSetting.getStyle() != null || savedBefore);
      linkSetting.setFormerLook(savedBefore);
    }
    return linkSetting;
  }

  /**
   * @param linkSettingName {@link LinkSetting} unique name
   * @return the list as stored, its look not resolved: a list saved before the
   *         looks stores none; null when there is no such list
   */
  public LinkSetting getStoredLinkSetting(String linkSettingName) {
    return StringUtils.isBlank(linkSettingName) ? null : linkStorage.getLinkSetting(linkSettingName);
  }

  /** A list saved before the looks stores no style; one with no link yet opens as a new list */
  private boolean isSavedBefore(LinkSetting stored) {
    return stored != null && stored.getStyle() == null && CollectionUtils.isNotEmpty(linkStorage.getLinks(stored.getName()));
  }

  private boolean keepsFormerLook(LinkSetting stored, LinkSetting written) {
    return LinkStyleUtils.keepsFormerLook(stored, isSavedBefore(stored), written);
  }

  /**
   * Gives each look value a list to save does not state, but its color, the
   * one the list reads with: an empty color is the branding's
   *
   * @param linkSetting the list to save
   */
  public void keepUnstatedLook(LinkSetting linkSetting) {
    LinkSetting stored = getLinkSettingByName(linkSetting.getName());
    if (stored == null) {
      return;
    }
    if (linkSetting.getStyle() == null && stored.isFormerLook()) {
      // Stating no style, the save keeps the former look, its no-fill included
      linkSetting.setColor(StringUtils.defaultIfBlank(linkSetting.getColor(), stored.getColor()));
    }
    linkSetting.setRadius(StringUtils.defaultIfBlank(linkSetting.getRadius(), stored.getRadius()));
    linkSetting.setStyle(ObjectUtils.defaultIfNull(linkSetting.getStyle(), stored.getStyle()));
    linkSetting.setBorder(ObjectUtils.defaultIfNull(linkSetting.getBorder(), stored.getBorder()));
    linkSetting.setHoverEffect(ObjectUtils.defaultIfNull(linkSetting.getHoverEffect(), stored.getHoverEffect()));
    linkSetting.setLinkColors(ObjectUtils.defaultIfNull(linkSetting.getLinkColors(), stored.getLinkColors()));
    linkSetting.setNamePosition(ObjectUtils.defaultIfNull(linkSetting.getNamePosition(), stored.getNamePosition()));
    linkSetting.setListInRow(ObjectUtils.defaultIfNull(linkSetting.getListInRow(), stored.getListInRow()));
  }

  private void setStyle(LinkSetting target, LinkSetting source) {
    target.setNamePosition(source.getNamePosition());
    target.setRadius(source.getRadius());
    target.setColor(source.getColor());
    target.setStyle(source.getStyle());
    target.setBorder(source.getBorder());
    target.setHoverEffect(source.getHoverEffect());
    target.setLinkColors(source.getLinkColors());
    target.setListInRow(source.getListInRow());
  }

  /**
   * Sets the look of the links: a value that is not accepted, which a
   * template's data may carry, takes its default
   */
  private void setLinkColors(List<Link> links) {
    links.forEach(link -> link.setColor(LinkStyleUtils.getColor(link.getColor())));
  }

  private void checkStyle(LinkSetting linkSetting, List<Link> links) {
    if (StringUtils.isNotBlank(linkSetting.getColor()) && LinkStyleUtils.getColor(linkSetting.getColor()) == null) {
      throw new IllegalArgumentException(LINK_SETTING_COLOR_IS_INVALID);
    } else if (StringUtils.isNotBlank(linkSetting.getRadius()) && LinkStyleUtils.getRadius(linkSetting.getRadius()) == null) {
      throw new IllegalArgumentException(LINK_SETTING_RADIUS_IS_INVALID);
    } else if (!LinkStyleUtils.isIconSize(linkSetting.getIconSize())) {
      throw new IllegalArgumentException(LINK_SETTING_ICON_SIZE_IS_INVALID);
    } else if (links != null
               && links.stream()
                       .map(Link::getColor)
                       .anyMatch(color -> StringUtils.isNotBlank(color) && LinkStyleUtils.getColor(color) == null)) {
      throw new IllegalArgumentException(LINK_COLOR_IS_INVALID);
    }
  }

  private void processNewLinks(String linkSettingName, List<Link> existingLinks, List<Link> links) {
    links.stream().filter(l -> l.getId() == 0).forEach(link -> {
      processLinkIcon(link, existingLinks);
      Link createdLink = linkStorage.createLink(linkSettingName, link);
      try {
        saveLinkTranslationLabels(LinkTranslationPlugin.LINKS_OBJECT_TYPE, createdLink.getId(), link.getName(), LINK_NAME_FIELD);
        saveLinkTranslationLabels(LinkTranslationPlugin.LINKS_OBJECT_TYPE,
                                  createdLink.getId(),
                                  link.getDescription(),
                                  LINK_DESCRIPTION_FIELD);
      } catch (ObjectNotFoundException e) {
        throw new IllegalStateException("Error setting translation of newly created link " + createdLink.getId(), e);
      }
    });
  }

  private void processUpdatedLinks(String linkSettingName, List<Link> existingLinks, List<Link> links) {
    links.stream().filter(l -> existingLinks.stream().anyMatch(l2 -> l.getId() == l2.getId())).forEach(link -> {
      processLinkIcon(link, existingLinks);
      Link updatedLink = linkStorage.updateLink(linkSettingName, link);
      try {
        saveLinkTranslationLabels(LinkTranslationPlugin.LINKS_OBJECT_TYPE, updatedLink.getId(), link.getName(), LINK_NAME_FIELD);
        saveLinkTranslationLabels(LinkTranslationPlugin.LINKS_OBJECT_TYPE,
                                  updatedLink.getId(),
                                  link.getDescription(),
                                  LINK_DESCRIPTION_FIELD);
      } catch (ObjectNotFoundException e) {
        throw new IllegalStateException("Error setting translation of updated link " + updatedLink.getId(), e);
      }
    });
  }

  private void processDeletedLinks(String linkSettingName, List<Link> existingLinks, List<Link> links) {
    existingLinks.stream().filter(l -> links.stream().noneMatch(l2 -> l.getId() == l2.getId())).forEach(link -> {
      deleteLinkIconFile(link.getIconFileId());
      try {
        translationService.deleteTranslationLabels(LinkTranslationPlugin.LINKS_OBJECT_TYPE, link.getId());
      } catch (ObjectNotFoundException e) {
        throw new IllegalStateException("Error setting translation of deleted link " + link.getId(), e);
      } finally {
        linkStorage.deleteLink(linkSettingName, link.getId());
      }
    });
  }

  private void processLinkIcon(Link link, List<Link> existingLinks) {
    long oldFileId =
                   existingLinks.stream().filter(l -> l.getId() == link.getId()).map(Link::getIconFileId).findFirst().orElse(0l);
    if (link instanceof LinkWithIconAttachment linkWithIconAttachment
        && (StringUtils.isNotBlank(linkWithIconAttachment.getUploadId())
            || linkWithIconAttachment.getInputStream() != null)) {
      try (InputStream inputStream = getInputStream(linkWithIconAttachment)) {
        FileItem fileItem = new FileItem(null,
                                         getIconFileName(linkWithIconAttachment),
                                         getIconMimeType(linkWithIconAttachment),
                                         FILE_API_NAMESPACE,
                                         inputStream.available(),
                                         new Date(),
                                         IdentityConstants.SYSTEM,
                                         false,
                                         inputStream);
        fileItem = fileService.writeFile(fileItem);
        link.setIconFileId(fileItem.getFileInfo().getId());
        if (oldFileId > 0) {
          deleteLinkIconFile(oldFileId);
        }
      } catch (Exception e) {
        LOG.warn("Error while writing link {} icon file", link.getUrl(), e);
      }
    } else if (oldFileId > 0 && link.getIconFileId() == 0) {
      deleteLinkIconFile(oldFileId);
    } else {
      link.setIconFileId(oldFileId);
    }
  }

  private InputStream getInputStream(LinkWithIconAttachment linkWithIconAttachment) throws FileNotFoundException {
    return linkWithIconAttachment.getInputStream() == null ?
                                                           new FileInputStream(uploadService.getUploadResource(linkWithIconAttachment.getUploadId())
                                                                                            .getStoreLocation()) :
                                                           linkWithIconAttachment.getInputStream();
  }

  private String getIconMimeType(LinkWithIconAttachment linkWithIconAttachment) {
    UploadResource uploadResource = getUploadResource(linkWithIconAttachment);
    return uploadResource != null && StringUtils.isNotBlank(uploadResource.getMimeType()) ? uploadResource.getMimeType()
                                                                                          : DEFAULT_ICON_MIME_TYPE;
  }

  private String getIconFileName(LinkWithIconAttachment linkWithIconAttachment) {
    UploadResource uploadResource = getUploadResource(linkWithIconAttachment);
    return uploadResource != null && StringUtils.isNotBlank(uploadResource.getFileName()) ? uploadResource.getFileName()
                                                                                          : DEFAULT_ICON_FILE_NAME;
  }

  private UploadResource getUploadResource(LinkWithIconAttachment linkWithIconAttachment) {
    return StringUtils.isBlank(linkWithIconAttachment.getUploadId()) ? null
                                                                     : uploadService.getUploadResource(linkWithIconAttachment.getUploadId());
  }

  private void deleteLinkIconFile(long oldFileId) {
    fileService.deleteFile(oldFileId);
  }

  private void saveLinkTranslationLabels(String type,
                                         long id,
                                         Map<String, String> values,
                                         String fieldName) throws ObjectNotFoundException {
    if (MapUtils.isEmpty(values)) {
      translationService.saveTranslationLabels(type,
                                               id,
                                               fieldName,
                                               Collections.singletonMap(localeConfigService.getDefaultLocaleConfig().getLocale(),
                                                                        ""));
    } else {
      translationService.saveTranslationLabels(type,
                                               id,
                                               fieldName,
                                               values.entrySet()
                                                     .stream()
                                                     .collect(Collectors.toMap(e -> Locale.forLanguageTag(e.getKey()),
                                                                               Entry::getValue)));
    }
  }

  private Map<String, String> getTranslations(String objectType, long objectId, String fieldName, String language) { // NOSONAR
    if (StringUtils.isBlank(language)) {
      TranslationField translationField;
      try {
        translationField = translationService.getTranslationField(objectType, objectId, fieldName);
      } catch (ObjectNotFoundException e) {
        translationField = null;
      }
      return toTranslations(translationField, "");
    } else {
      String label = translationService.getTranslationLabel(objectType, objectId, fieldName, Locale.forLanguageTag(language));
      if (StringUtils.isBlank(label)) {
        String defaultLanguage = localeConfigService.getDefaultLocaleConfig().getLocale().toLanguageTag();
        if (StringUtils.equals(defaultLanguage, language)) {
          if (!Locale.ENGLISH.toLanguageTag().equals(language)) {
            label = translationService.getTranslationLabel(objectType, objectId, fieldName, Locale.ENGLISH);
          }
          return Collections.singletonMap(Locale.ENGLISH.toLanguageTag(), !StringUtils.isBlank(label) ? label : "");
        } else {
          return Collections.singletonMap(language,
                                          getTranslations(objectType, objectId, fieldName, defaultLanguage).get(defaultLanguage));
        }
      } else {
        return Collections.singletonMap(language, label);
      }
    }
  }

  private Map<String, String> toTranslations(TranslationField translationField, String defaultValue) {
    boolean hasTranslation = translationField == null || MapUtils.isEmpty(translationField.getLabels());
    return hasTranslation ? Collections.singletonMap(localeConfigService.getDefaultLocaleConfig().getLocale().toLanguageTag(),
                                                     defaultValue) :
                          translationField.getLabels()
                                          .entrySet()
                                          .stream()
                                          .collect(Collectors.toMap(e -> e.getKey().toLanguageTag(), Entry::getValue));
  }

  private void broadcast(String eventName, Object source, Object data) {
    try {
      listenerService.broadcast(eventName, source, data);
    } catch (Exception e) {
      LOG.warn("Error while broadcasting event '{}' for object {}", eventName, data, e);
    }
  }

  @SneakyThrows
  private LinkWithImageContent toLinkWithImageContent(Link link) {
    LinkWithImageContent linkWithImageContent = new LinkWithImageContent(link);
    long fileId = linkWithImageContent.getIconFileId();
    if (fileId > 0) {
      FileItem fileItem = fileService.getFile(fileId);
      linkWithImageContent.setImageContent(Base64.encodeBase64String(fileItem.getAsByte()));
    }
    return linkWithImageContent;
  }

}
