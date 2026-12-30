/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io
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
package io.meeds.content.newsletter.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.ObjectAlreadyExistsException;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.User;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.content.newsletter.constant.NewsletterAudienceKind;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.constant.NewsletterStatus;
import io.meeds.content.newsletter.model.Newsletter;
import io.meeds.content.newsletter.model.NewsletterAudience;
import io.meeds.content.newsletter.model.NewsletterCampaign;
import io.meeds.content.newsletter.model.NewsletterCampaignWrite;
import io.meeds.content.newsletter.model.NewsletterCampaignPage;
import io.meeds.content.newsletter.model.NewsletterCampaignSummary;
import io.meeds.content.newsletter.model.NewsletterDetails;
import io.meeds.content.newsletter.model.NewsletterPage;
import io.meeds.content.newsletter.model.NewsletterReader;
import io.meeds.content.newsletter.model.NewsletterSave;
import io.meeds.content.newsletter.model.NewsletterSchedule;
import io.meeds.content.newsletter.model.NewsletterSummary;
import io.meeds.content.newsletter.model.NewsletterWaitingCampaign;
import io.meeds.content.newsletter.model.NewsletterWrite;
import io.meeds.content.newsletter.storage.NewsletterCampaignStorage;
import io.meeds.content.newsletter.storage.NewsletterStorage;
import io.meeds.content.newsletter.util.NewsletterEmailAddressUtils;
import io.meeds.social.space.template.service.SpaceTemplateService;

/**
 * Newsletters and the checks every other part of the module asks: who
 * manages a newsletter, who reads a campaign.
 */
@Service
public class NewsletterService {

  /** The length of the NAME column. */
  public static final int      MAX_NAME_LENGTH          = 200;

  /** The length of the EMAIL_SUBJECT column. */
  public static final int      MAX_EMAIL_SUBJECT_LENGTH = 250;

  /** The length of the REFERENCE column of an audience row. */
  public static final int      MAX_REFERENCE_LENGTH     = 200;

  /** The most rows one read of the managers' list returns. */
  public static final int      MAX_LIST_LIMIT           = 100;

  /**
   * How many times a creation runs when its insert is refused: another
   * newsletter took its address between the read and the insert.
   */
  static final int             MAX_CREATION_ATTEMPTS    = 3;

  /** The digits a space id holds at most: a longer reference names no space. */
  private static final int     MAX_ID_DIGITS            = 18;

  /** How many members of the administrators' group are read at a time */
  private static final int     ADMINISTRATORS_PAGE      = 100;

  /** Someone who is not signed in: the Public campaigns alone admit them */
  private static final NewsletterReader VISITOR         =
                                                new NewsletterReader(false, List.of(), 0, List.of(NewsletterAudienceKind.PUBLIC), List.of(), List.of(), false);

  private static final Log     LOG                      = ExoLogger.getLogger(NewsletterService.class);

  private static final String  NOT_FOUND                = "Newsletter %s not found";

  @Autowired
  private NewsletterCampaignStorage newsletterCampaignStorage;

  @Autowired
  private NewsletterStorage    newsletterStorage;

  @Autowired
  private NewsletterWriter     newsletterWriter;

  @Autowired
  private UserACL              userAcl;

  @Autowired
  private SpaceService         spaceService;

  @Autowired
  private SpaceTemplateService spaceTemplateService;

  @Autowired
  private IdentityManager      identityManager;

  @Autowired
  private OrganizationService  organizationService;

  /** Campaigns are prepared, and their pictures copied, only where the layout add-on runs */
  @Autowired
  private ObjectProvider<NewsletterPictureService> newsletterPictureService;

  /**
   * @param  username the user
   * @return          whether the user may create a newsletter: a platform
   *                  administrator, or one who administers at least one space
   */
  public boolean canCreate(String username) {
    return !userAcl.isAnonymousUser(username) && (isPlatformAdministrator(username) || administersASpace(username));
  }

  /**
   * The newsletters of a status the user manages, the one changed last first:
   * all of them for a platform administrator, none for one who administers no
   * space. For anyone else, each space that manages such a newsletter is
   * checked once, then those whose every
   * managing space passed are kept, never one with no managing space, with
   * the Public ones whose Public manager the user is while administering a
   * space. Each row's audience and counts are read once for the page, never
   * for each row.
   *
   * @param  status   the status
   * @param  query    what their name holds, blank for any
   * @param  offset   how many newsletters to skip
   * @param  limit    how many to return, {@value #MAX_LIST_LIMIT} at most
   * @param  username the user
   * @return          the page, empty for an anonymous user or one who manages
   *                  none
   */
  public NewsletterPage getManagedNewsletters(NewsletterStatus status, String query, int offset, int limit, String username) {
    if (status == null || userAcl.isAnonymousUser(username)) {
      return new NewsletterPage(List.of(), false);
    }
    int skipped = Math.max(offset, 0);
    int size = Math.clamp(limit, 1, MAX_LIST_LIMIT);
    List<Newsletter> newsletters;
    if (isPlatformAdministrator(username)) {
      newsletters = newsletterStorage.getNewsletters(status, query, skipped, size + 1);
    } else if (!administersASpace(username)) {
      // A user who administers no space manages no space of a newsletter and is no Public manager
      return new NewsletterPage(List.of(), false);
    } else {
      List<Long> spaceIds = newsletterStorage.getManagingSpaceIds(status)
                                             .stream()
                                             .filter(spaceId -> canManageSpace(spaceId, username))
                                             .toList();
      newsletters = newsletterStorage.getManagedNewsletters(status, query, spaceIds, getIdentityId(username), skipped, size + 1);
    }
    boolean hasMore = newsletters.size() > size;
    List<Newsletter> page = hasMore ? newsletters.subList(0, size) : newsletters;
    List<Long> ids = page.stream().map(Newsletter::id).toList();
    Map<Long, List<NewsletterAudience>> audiences = newsletterStorage.getAudiences(ids);
    Map<Long, Long> emailsCounts = newsletterStorage.countEmails(ids);
    Map<Long, Long> campaignsCounts = newsletterStorage.countSentCampaigns(ids);
    Map<Long, NewsletterWaitingCampaign> waiting = newsletterStorage.getWaitingCampaigns(ids);
    Map<Long, NewsletterCampaign> lastCampaigns = newsletterStorage.getLastSentCampaigns(ids);
    return new NewsletterPage(page.stream()
                                  .map(newsletter -> new NewsletterSummary(newsletter,
                                                                           audiences.getOrDefault(newsletter.id(), List.of()),
                                                                           emailsCounts.getOrDefault(newsletter.id(), 0L),
                                                                           campaignsCounts.getOrDefault(newsletter.id(), 0L),
                                                                           waiting.get(newsletter.id()),
                                                                           lastCampaigns.get(newsletter.id())))
                                  .toList(),
                              hasMore);
  }

  /**
   * The sent campaigns a user reads, newest first: those whose
   * frozen audience admits them while no content the campaign lists refuses
   * them, the Public ones, and those of the newsletters they manage. What
   * decides is read once for the page, never for each row.
   *
   * @param  query    what the newsletter's name holds, blank for any
   * @param  offset   how many campaigns to skip
   * @param  limit    how many to return, {@value #MAX_LIST_LIMIT} at most
   * @param  username the user
   * @return          the page, empty for an anonymous user
   */
  public NewsletterCampaignPage getSentCampaigns(String query, int offset, int limit, String username) {
    Identity aclIdentity = userAcl.isAnonymousUser(username) ? null : userAcl.getUserIdentity(username);
    if (aclIdentity == null) {
      return new NewsletterCampaignPage(List.of(), false);
    }
    int size = Math.clamp(limit, 1, MAX_LIST_LIMIT);
    NewsletterReader reader = toReader(aclIdentity, username);
    List<NewsletterCampaign> campaigns = newsletterStorage.getReadableCampaigns(reader, query, Math.max(offset, 0), size + 1);
    boolean hasMore = campaigns.size() > size;
    List<NewsletterCampaign> page = hasMore ? campaigns.subList(0, size) : campaigns;
    Set<Long> newsletterIds = page.stream().map(NewsletterCampaign::newsletterId).collect(Collectors.toSet());
    Map<Long, Newsletter> newsletters = newsletterStorage.getNewslettersById(newsletterIds);
    Map<Long, List<NewsletterAudience>> audiences = newsletterStorage.getCampaignAudiences(page.stream().map(NewsletterCampaign::id).toList());
    Map<Long, Long> emailsCounts = newsletterStorage.countEmails(newsletterIds);
    Map<Long, Long> counts = newsletterStorage.countReadableCampaigns(reader, newsletterIds);
    Set<Long> managed = getManagedIds(reader, newsletters);
    return new NewsletterCampaignPage(page.stream()
                                          .map(campaign -> new NewsletterCampaignSummary(campaign,
                                                                                         newsletters.get(campaign.newsletterId()),
                                                                                         audiences.getOrDefault(campaign.id(), List.of()),
                                                                                         emailsCounts.getOrDefault(campaign.newsletterId(), 0L),
                                                                                         counts.getOrDefault(campaign.newsletterId(), 0L),
                                                                                         managed.contains(campaign.newsletterId())
                                                                                             && !newsletters.get(campaign.newsletterId()).deleted(),
                                                                                         managed.contains(campaign.newsletterId())))
                                          .toList(),
                                      hasMore);
  }

  /**
   * The campaigns of one newsletter a reader opens the web page of: the rule
   * of {@link #getSentCampaigns}, those still being sent included, since their
   * first emails link to the page. A visitor who is not signed in reads the
   * Public ones.
   *
   * @param  address  the newsletter's address, a deleted one's included
   * @param  username the user, null or the anonymous user name for a visitor
   * @return          the campaigns, newest first
   */
  public List<NewsletterCampaign> getReadableCampaigns(String address, String username) {
    if (userAcl.isAnonymousUser(username)) {
      return newsletterStorage.getReadableCampaigns(VISITOR, address);
    }
    Identity aclIdentity = userAcl.getUserIdentity(username);
    return aclIdentity == null ? List.of() : newsletterStorage.getReadableCampaigns(toReader(aclIdentity, username), address);
  }

  /**
   * @param  newsletterId            the newsletter
   * @param  username                the user
   * @return                         the newsletter with its audience and
   *                                 email addresses
   * @throws ObjectNotFoundException when the newsletter does not exist, is
   *                                   deleted or is not managed by the user
   */
  public NewsletterDetails getNewsletter(long newsletterId, String username) throws ObjectNotFoundException {
    return toDetails(getManagedNewsletter(newsletterId, username));
  }

  /**
   * Creates a draft newsletter. A platform administrator saves any audience.
   * Anyone else saves only Spaces whose every space they can manage, or
   * Public, whose manager they become.
   *
   * @param  save                         the stepper's save
   * @param  username                     the user
   * @return                              the created newsletter
   * @throws IllegalAccessException       when the user may create no
   *                                        newsletter, or not for this
   *                                        audience
   * @throws ObjectAlreadyExistsException when no address made from the name
   *                                        could be taken
   * @throws IllegalArgumentException     with a code of
   *                                        {@link NewsletterMessages} when the
   *                                        name, the email subject, the
   *                                        audience or an email address is
   *                                        not accepted
   */
  public NewsletterDetails createNewsletter(NewsletterSave save, String username) throws IllegalAccessException,
                                                                                    ObjectAlreadyExistsException {
    if (!canCreate(username)) {
      throw new IllegalAccessException("User " + username + " may not create a newsletter");
    }
    NewsletterWrite write = toWrite(save, username);
    for (int attempt = 1; attempt <= MAX_CREATION_ATTEMPTS; attempt++) {
      try {
        Newsletter created = newsletterWriter.create(write);
        if (created == null) {
          break;
        }
        return toDetails(created);
      } catch (RuntimeException e) {
        if (!isRefusedByAConstraint(e)) {
          throw e;
        }
        LOG.debug("Creation of newsletter '{}' refused at attempt {}", write.name(), attempt, e);
      }
    }
    throw new ObjectAlreadyExistsException(write.name(), "No address could be taken for newsletter " + write.name());
  }

  /**
   * Saves a newsletter the user manages, under the audience rules of
   * {@link #createNewsletter(NewsletterSave, String)}. The managing spaces
   * are written again from the audience. The Public manager changes only when
   * the user saves it Public without being a platform administrator.
   *
   * @param  newsletterId             the newsletter
   * @param  save                     the stepper's save
   * @param  username                 the user
   * @return                          the saved newsletter, telling whether its
   *                                    campaigns are skipped until a manager
   *                                    saves its design
   * @throws ObjectNotFoundException  when the newsletter does not exist, is
   *                                    deleted or is not managed by the user
   * @throws IllegalAccessException   when the user may not save this audience
   * @throws IllegalArgumentException with a code of {@link NewsletterMessages}
   *                                    when the name, the email subject, the
   *                                    audience or an email address is not
   *                                    accepted
   */
  public NewsletterDetails updateNewsletter(long newsletterId, NewsletterSave save, String username) throws ObjectNotFoundException,
                                                                                                     IllegalAccessException {
    getManagedNewsletter(newsletterId, username);
    Newsletter updated = newsletterWriter.update(newsletterId, toWrite(save, username));
    if (updated == null) {
      throw new ObjectNotFoundException(String.format(NOT_FOUND, newsletterId));
    }
    // A scheduled newsletter's campaigns have no requester to answer for a design no manager saved: its creator does
    boolean managed = updated.status() == NewsletterStatus.SCHEDULED ? isManagedByWhoAnswersForItsContent(updated) : isManagedByItsLastEditor(updated);
    return new NewsletterDetails(updated,
                                 newsletterStorage.getAudience(newsletterId),
                                 newsletterStorage.getEmails(newsletterId),
                                 !managed);
  }

  /**
   * Saves a newsletter the user manages and schedules it, in one write: a
   * save that is refused schedules nothing, and a schedule that can't be
   * written saves nothing. A scheduled campaign is read as the last manager
   * who saved the design and, before a first Save, as the newsletter's
   * creator: the newsletter is scheduled only when that person manages it as
   * this save leaves it, whose audience may change who does.
   *
   * @param  newsletterId             the newsletter
   * @param  save                     the stepper's save
   * @param  schedule                 the schedule, checked by its caller
   * @param  firstRun                 the first occurrence of that schedule
   *                                    saved now
   * @param  username                 the user
   * @return                          the saved newsletter, as
   *                                  {@link #updateNewsletter} tells it
   * @throws ObjectNotFoundException  when the newsletter does not exist, is
   *                                    deleted or is not managed by the user
   * @throws IllegalAccessException   when the user may not save this audience
   * @throws NewsletterSendRefusedException when who answers for its content
   *                                    would not manage it: nothing is saved
   * @throws IllegalArgumentException with a code of {@link NewsletterMessages}
   *                                    when a value of the save is not accepted
   */
  public NewsletterDetails scheduleNewsletter(long newsletterId,
                                              NewsletterSave save,
                                              NewsletterSchedule schedule,
                                              Instant firstRun,
                                              String username) throws ObjectNotFoundException,
                                                               IllegalAccessException,
                                                               NewsletterSendRefusedException {
    getManagedNewsletter(newsletterId, username);
    Newsletter updated;
    try {
      updated = newsletterWriter.updateAndSchedule(newsletterId, toWrite(save, username), schedule, firstRun, this::isManagedByWhoAnswersForItsContent);
    } catch (NewsletterNotSchedulableException e) {
      LOG.debug("Newsletter {} is not scheduled", newsletterId, e);
      throw new NewsletterSendRefusedException(NewsletterMessages.SCHEDULE_NOT_MANAGED);
    }
    if (updated == null) {
      throw new ObjectNotFoundException(String.format(NOT_FOUND, newsletterId));
    }
    return new NewsletterDetails(updated,
                                 newsletterStorage.getAudience(newsletterId),
                                 newsletterStorage.getEmails(newsletterId),
                                 !isManagedByItsLastEditor(updated));
  }

  /**
   * Deletes a newsletter the user manages. Its row stays, so its address is
   * never taken again. Its campaigns being prepared or waiting for an
   * approval are cancelled with it, and their pictures deleted. The
   * campaigns it has sent stay readable unless their deletion is asked; one
   * still being sent stops and stays, as a sent campaign.
   *
   * @param  newsletterId            the newsletter
   * @param  deleteCampaigns         whether the campaigns it has sent are
   *                                   deleted with it
   * @param  username                the user
   * @throws ObjectNotFoundException when the newsletter does not exist, is
   *                                   deleted already or is not managed by
   *                                   the user
   */
  public void deleteNewsletter(long newsletterId, boolean deleteCampaigns, String username) throws ObjectNotFoundException {
    getManagedNewsletter(newsletterId, username);
    NewsletterCampaignWrite deleted = delete(newsletterId, deleteCampaigns);
    if (!deleted.written()) {
      throw new ObjectNotFoundException(String.format(NOT_FOUND, newsletterId));
    }
    // Once the deletion is committed: nothing serves the pictures of the campaigns it cancelled or deleted
    newsletterPictureService.ifAvailable(pictures -> pictures.deleteCopies(deleted.fileIds()));
    if (deleteCampaigns) {
      try {
        newsletterCampaignStorage.evictPageNumbers();
      } catch (RuntimeException e) {
        LOG.warn("The numbers kept for the pages of the deleted campaigns of newsletter {} can't be forgotten: nothing reads them, and they stay until the cache drops them", newsletterId, e);
      }
    }
  }

  /**
   * A deletion with its campaigns that throws is rolled back and made again
   * once, for an unsubscription from one of them that crosses it: a row it
   * did not see, which the database refuses to orphan. When a commit went
   * through and its answer was lost, the second write finds the newsletter
   * deleted: the deletion answers not found, and the pictures' files stay.
   */
  private NewsletterCampaignWrite delete(long newsletterId, boolean deleteCampaigns) {
    try {
      return newsletterWriter.delete(newsletterId, deleteCampaigns);
    } catch (RuntimeException e) {
      if (!deleteCampaigns) {
        throw e;
      }
      LOG.debug("The deletion of newsletter {} with its campaigns was refused, as when a recipient unsubscribes meanwhile: it is made again", newsletterId, e);
      return newsletterWriter.delete(newsletterId, true);
    }
  }

  /**
   * @param  newsletterId the newsletter
   * @param  username     the user
   * @return              whether the user manages the newsletter, false for
   *                      an unknown newsletter or an anonymous user
   */
  public boolean canManage(long newsletterId, String username) {
    return canManage(newsletterStorage.getNewsletter(newsletterId), username);
  }

  /**
   * @param  newsletterId the newsletter
   * @param  limit        how many to return
   * @return              the users who manage the newsletter now, the limit at
   *                      most: of the managers of its managing spaces, its
   *                      Public manager and the platform's administrators,
   *                      those the management rule admits
   */
  public List<String> getManagers(long newsletterId, int limit) {
    Newsletter newsletter = newsletterStorage.getNewsletter(newsletterId);
    if (newsletter == null) {
      return List.of();
    }
    Set<String> candidates = new LinkedHashSet<>();
    for (Long spaceId : newsletterStorage.getManagingSpaceIds(newsletterId)) {
      Space space = spaceService.getSpaceById(spaceId);
      if (space != null && space.getManagers() != null) {
        candidates.addAll(List.of(space.getManagers()));
      }
    }
    org.exoplatform.social.core.identity.model.Identity publicManager = newsletter.publicManagerId() > 0 ? identityManager.getIdentity(newsletter.publicManagerId()) : null;
    if (publicManager != null && StringUtils.isNotBlank(publicManager.getRemoteId())) {
      candidates.add(publicManager.getRemoteId());
    }
    candidates.addAll(getPlatformAdministrators(limit));
    return candidates.stream().filter(username -> canManage(newsletter, username)).limit(limit).toList();
  }

  /**
   * A platform administrator manages every newsletter. Otherwise the user
   * manages it when they can manage every one of its managing spaces (never on
   * an empty set), or, while its audience is Public, when they are its Public
   * manager and still administer at least one space.
   *
   * @param  newsletter the newsletter as {@link NewsletterStorage} read it,
   *                      never one built from a request: its audience type
   *                      and Public manager decide
   * @param  username   the user
   * @return            whether the user manages the newsletter
   */
  boolean canManage(Newsletter newsletter, String username) {
    if (newsletter == null || userAcl.isAnonymousUser(username)) {
      return false;
    } else if (isPlatformAdministrator(username)) {
      return true;
    } else if (canManageEveryManagingSpace(newsletter.id(), username)) {
      return true;
    } else {
      return isPublicManager(newsletter, username);
    }
  }

  /**
   * A refused insert reaches the service as Hibernate's own exception, the
   * kernel's transaction translating nothing, or as Spring's where a
   * repository translates it: either one in the chain means a constraint
   * refused the row.
   */
  private static boolean isRefusedByAConstraint(Throwable failure) {
    for (Throwable cause = failure; cause != null; cause = cause.getCause() == cause ? null : cause.getCause()) {
      if (cause instanceof DataIntegrityViolationException || cause instanceof ConstraintViolationException) {
        return true;
      }
    }
    return false;
  }

  private Newsletter getManagedNewsletter(long newsletterId, String username) throws ObjectNotFoundException {
    Newsletter newsletter = newsletterStorage.getNewsletter(newsletterId);
    if (newsletter == null || newsletter.deleted() || !canManage(newsletter, username)) {
      throw new ObjectNotFoundException(String.format(NOT_FOUND, newsletterId));
    }
    return newsletter;
  }

  /** A design never saved in the page builder has no last editor: the manager who sends it answers for it */
  private boolean isManagedByItsLastEditor(Newsletter newsletter) {
    org.exoplatform.social.core.identity.model.Identity lastEditor = newsletter.lastEditorId() > 0 ? identityManager.getIdentity(newsletter.lastEditorId()) : null;
    return lastEditor == null || StringUtils.isBlank(lastEditor.getRemoteId()) || canManage(newsletter, lastEditor.getRemoteId());
  }

  /**
   * As its preparation reads a scheduled campaign: as the last manager who
   * saved the design and, when no manager did or that one can no longer be
   * read, as the newsletter's creator
   */
  private boolean isManagedByWhoAnswersForItsContent(Newsletter newsletter) {
    String editor = getUsername(newsletter.lastEditorId());
    if (editor == null) {
      editor = getUsername(newsletter.creatorId());
    }
    return editor != null && canManage(newsletter, editor);
  }

  private String getUsername(long identityId) {
    org.exoplatform.social.core.identity.model.Identity identity = identityId > 0 ? identityManager.getIdentity(identityId) : null;
    return identity == null ? null : StringUtils.trimToNull(identity.getRemoteId());
  }

  private NewsletterDetails toDetails(Newsletter newsletter) {
    return new NewsletterDetails(newsletter,
                                 newsletterStorage.getAudience(newsletter.id()),
                                 newsletterStorage.getEmails(newsletter.id()));
  }

  /**
   * Checks a save in the order its refusals answer: an audience the user may
   * not save, then a value that is not accepted.
   */
  private NewsletterWrite toWrite(NewsletterSave save, String username) throws IllegalAccessException {
    NewsletterAudienceType audienceType = save == null ? null : save.audienceType();
    if (audienceType == null) {
      throw new IllegalArgumentException(NewsletterMessages.INVALID_AUDIENCE);
    }
    boolean administrator = isPlatformAdministrator(username);
    if (!administrator && audienceType != NewsletterAudienceType.SPACES && audienceType != NewsletterAudienceType.PUBLIC) {
      throw new IllegalAccessException("User " + username + " may not save the audience " + audienceType);
    }
    long saverId = getIdentityId(username);
    if (saverId == 0) {
      throw new IllegalAccessException("User " + username + " has no identity");
    }
    List<NewsletterAudience> audience = toAudience(audienceType, save.audience(), username, administrator);
    String name = StringUtils.trimToNull(save.name());
    if (name == null || name.length() > MAX_NAME_LENGTH) {
      throw new IllegalArgumentException(NewsletterMessages.INVALID_NAME);
    }
    String emailSubject = StringUtils.trimToNull(save.emailSubject());
    if (emailSubject == null || emailSubject.length() > MAX_EMAIL_SUBJECT_LENGTH) {
      throw new IllegalArgumentException(NewsletterMessages.INVALID_EMAIL_SUBJECT);
    }
    return new NewsletterWrite(name,
                               emailSubject,
                               audienceType,
                               audience,
                               toManagingSpaceIds(audience),
                               toEmailAddresses(save.emailAddresses()),
                               saverId,
                               audienceType == NewsletterAudienceType.PUBLIC && !administrator);
  }

  /**
   * The rows an audience type stores: one row of its own kind for All users,
   * Internal users, Guests and Public; for Spaces and Groups, a row per space
   * or group picked, each once, one at least. Spaces holds spaces only.
   * Anyone but a platform administrator saves only spaces they can manage.
   */
  private List<NewsletterAudience> toAudience(NewsletterAudienceType audienceType,
                                              List<NewsletterAudience> entries,
                                              String username,
                                              boolean administrator) throws IllegalAccessException {
    switch (audienceType) {
    case ALL_USERS:
      return List.of(new NewsletterAudience(NewsletterAudienceKind.ALL_USERS, null));
    case INTERNAL:
      return List.of(new NewsletterAudience(NewsletterAudienceKind.INTERNAL, null));
    case GUESTS:
      return List.of(new NewsletterAudience(NewsletterAudienceKind.GUESTS, null));
    case PUBLIC:
      return List.of(new NewsletterAudience(NewsletterAudienceKind.PUBLIC, null));
    default:
      Set<NewsletterAudience> audience = new LinkedHashSet<>();
      for (NewsletterAudience entry : entries == null ? List.<NewsletterAudience> of() : entries) {
        audience.add(toAudienceEntry(audienceType, entry, username, administrator));
      }
      if (audience.isEmpty()) {
        throw new IllegalArgumentException(NewsletterMessages.INVALID_AUDIENCE);
      }
      return new ArrayList<>(audience);
    }
  }

  private NewsletterAudience toAudienceEntry(NewsletterAudienceType audienceType,
                                             NewsletterAudience entry,
                                             String username,
                                             boolean administrator) throws IllegalAccessException {
    if (entry == null || entry.kind() == null) {
      throw new IllegalArgumentException(NewsletterMessages.INVALID_AUDIENCE);
    } else if (entry.kind() == NewsletterAudienceKind.SPACE) {
      Space space = getSpace(entry.reference());
      if (!administrator && !spaceService.canManageSpace(space, username)) {
        throw new IllegalAccessException("User " + username + " may not save a newsletter for space " + entry.reference());
      } else if (space == null) {
        throw new IllegalArgumentException(NewsletterMessages.INVALID_AUDIENCE);
      }
      return new NewsletterAudience(NewsletterAudienceKind.SPACE, String.valueOf(space.getSpaceId()));
    } else if (entry.kind() == NewsletterAudienceKind.GROUP
               && audienceType == NewsletterAudienceType.GROUPS
               && StringUtils.length(entry.reference()) <= MAX_REFERENCE_LENGTH
               && isExistingGroup(entry.reference())) {
      return new NewsletterAudience(NewsletterAudienceKind.GROUP, entry.reference());
    }
    throw new IllegalArgumentException(NewsletterMessages.INVALID_AUDIENCE);
  }

  private Space getSpace(String spaceId) {
    return StringUtils.isNumeric(spaceId) && spaceId.length() <= MAX_ID_DIGITS ? spaceService.getSpaceById(Long.parseLong(spaceId)) : null;
  }

  private boolean isExistingGroup(String groupId) {
    if (!StringUtils.startsWith(groupId, "/")) {
      return false;
    }
    try {
      return organizationService.getGroupHandler().findGroupById(groupId) != null;
    } catch (Exception e) {
      LOG.debug("Group '{}' could not be read", groupId, e);
      return false;
    }
  }

  /**
   * @return the audience's spaces when every entry is a space, else none: a
   *         newsletter sent to anything else is left to platform
   *         administrators
   */
  private List<Long> toManagingSpaceIds(List<NewsletterAudience> audience) {
    if (audience.stream().allMatch(entry -> entry.kind() == NewsletterAudienceKind.SPACE)) {
      return audience.stream().map(entry -> Long.parseLong(entry.reference())).toList();
    }
    return List.of();
  }

  /**
   * @return the email addresses, trimmed, one for each lower-case form, the
   *         first one typed kept
   */
  private List<String> toEmailAddresses(List<String> emailAddresses) {
    Map<String, String> addressesByLowerCase = new LinkedHashMap<>();
    for (String emailAddress : emailAddresses == null ? List.<String> of() : emailAddresses) {
      String address = StringUtils.trimToEmpty(emailAddress);
      if (!NewsletterEmailAddressUtils.isValid(address)) {
        throw new IllegalArgumentException(NewsletterMessages.INVALID_EMAIL_ADDRESS);
      }
      addressesByLowerCase.putIfAbsent(address.toLowerCase(Locale.ROOT), address);
    }
    return new ArrayList<>(addressesByLowerCase.values());
  }

  private NewsletterReader toReader(Identity aclIdentity, String username) {
    if (userAcl.isAdministrator(aclIdentity)) {
      return new NewsletterReader(true, List.of(), 0, List.of(NewsletterAudienceKind.PUBLIC), List.of(), List.of(), true);
    }
    boolean administersASpace = administersASpace(username);
    List<Long> managedSpaceIds = administersASpace ? newsletterStorage.getManagingSpaceIdsOfCampaigns()
                                                                      .stream()
                                                                      .filter(spaceId -> canManageSpace(spaceId, username))
                                                                      .toList()
                                                   : List.of();
    List<NewsletterAudienceKind> kinds = new ArrayList<>();
    kinds.add(userAcl.isUserInGroup(aclIdentity, SpaceUtils.PLATFORM_EXTERNALS_GROUP) ? NewsletterAudienceKind.GUESTS
                                                                                     : NewsletterAudienceKind.INTERNAL);
    if (isEnabledUser(username)) {
      kinds.add(NewsletterAudienceKind.ALL_USERS);
    }
    return new NewsletterReader(false,
                                managedSpaceIds,
                                administersASpace ? getIdentityId(username) : 0,
                                kinds,
                                aclIdentity.getGroups(),
                                spaceService.getMemberSpacesIds(username, 0, -1).stream().map(Long::parseLong).toList(),
                                spaceService.isSuperManager(username));
  }

  /** Those of the newsletters the reader manages, deleted or not: a deleted one is no longer edited, and its kept campaigns are still deleted */
  private Set<Long> getManagedIds(NewsletterReader reader, Map<Long, Newsletter> newsletters) {
    if (reader.administrator()) {
      return Set.copyOf(newsletters.keySet());
    } else if (reader.managedSpaceIds().isEmpty() && reader.publicManagerId() == 0) {
      return Set.of();
    }
    return Set.copyOf(newsletterStorage.getManagedNewsletterIds(newsletters.keySet(), reader.managedSpaceIds(), reader.publicManagerId()));
  }

  private boolean isPlatformAdministrator(String username) {
    return userAcl.isAdministrator(userAcl.getUserIdentity(username));
  }

  /** The super user and the members of the administrators' group that administer the platform, the limit at most */
  private List<String> getPlatformAdministrators(int limit) {
    List<String> administrators = new ArrayList<>();
    if (StringUtils.isNotBlank(userAcl.getSuperUser())) {
      administrators.add(userAcl.getSuperUser());
    }
    try {
      ListAccess<User> members = organizationService.getUserHandler().findUsersByGroupId(userAcl.getAdminGroups());
      int size = members.getSize();
      // The group holds members that administer nothing: the rule is applied to each page, before the bound
      for (int offset = 0; offset < size && administrators.size() < limit; offset += ADMINISTRATORS_PAGE) {
        for (User member : members.load(offset, Math.min(ADMINISTRATORS_PAGE, size - offset))) {
          if (administrators.size() < limit && isPlatformAdministrator(member.getUserName())) {
            administrators.add(member.getUserName());
          }
        }
      }
    } catch (Exception e) {
      LOG.warn("The platform's administrators can't be listed", e);
    }
    return administrators;
  }

  private boolean canManageSpace(long spaceId, String username) {
    return spaceService.canManageSpace(spaceService.getSpaceById(spaceId), username);
  }

  private long getIdentityId(String username) {
    org.exoplatform.social.core.identity.model.Identity userIdentity = identityManager.getOrCreateUserIdentity(username);
    return userIdentity == null ? 0 : Long.parseLong(userIdentity.getId());
  }

  private boolean canManageEveryManagingSpace(long newsletterId, String username) {
    List<Long> managingSpaceIds = newsletterStorage.getManagingSpaceIds(newsletterId);
    return !managingSpaceIds.isEmpty() && managingSpaceIds.stream().allMatch(spaceId -> canManageSpace(spaceId, username));
  }

  private boolean isPublicManager(Newsletter newsletter, String username) {
    if (newsletter.audienceType() != NewsletterAudienceType.PUBLIC || newsletter.publicManagerId() == 0) {
      return false;
    }
    org.exoplatform.social.core.identity.model.Identity userIdentity = identityManager.getOrCreateUserIdentity(username);
    return userIdentity != null
           && StringUtils.equals(userIdentity.getId(), String.valueOf(newsletter.publicManagerId()))
           && administersASpace(username);
  }

  private boolean administersASpace(String username) {
    if (spaceService.getManagerSpacesCount(username) > 0 || spaceService.isSuperManager(username)) {
      return true;
    }
    List<Long> managedTemplateIds = spaceTemplateService.getManagingSpaceTemplates(username)
                                                        .stream()
                                                        .filter(templateId -> templateId != null && templateId > 0)
                                                        .toList();
    if (managedTemplateIds.isEmpty()) {
      return false;
    }
    Map<Long, Long> spacesByTemplate = spaceService.countSpacesByTemplate();
    return managedTemplateIds.stream()
                             .map(spacesByTemplate::get)
                             .anyMatch(count -> count != null && count > 0);
  }

  /**
   * @param  audience    the audience a campaign was asked for
   * @param  aclIdentity the user's memberships, read now
   * @param  username    the user
   * @return             whether one entry of it admits the user
   */
  boolean isInAudience(List<NewsletterAudience> audience, Identity aclIdentity, String username) {
    return audience.stream().anyMatch(entry -> isAdmitted(entry, aclIdentity, username));
  }

  private boolean isAdmitted(NewsletterAudience entry, Identity aclIdentity, String username) {
    return switch (entry.kind()) {
    case ALL_USERS -> isEnabledUser(username);
    case INTERNAL -> !userAcl.isUserInGroup(aclIdentity, SpaceUtils.PLATFORM_EXTERNALS_GROUP);
    case GUESTS -> userAcl.isUserInGroup(aclIdentity, SpaceUtils.PLATFORM_EXTERNALS_GROUP);
    case GROUP -> StringUtils.isNotBlank(entry.reference()) && aclIdentity.isMemberOf(entry.reference());
    case SPACE -> isSpaceMember(entry.reference(), username);
    case PUBLIC -> true;
    };
  }

  private boolean isEnabledUser(String username) {
    org.exoplatform.social.core.identity.model.Identity userIdentity = identityManager.getOrCreateUserIdentity(username);
    return userIdentity != null && userIdentity.isEnable() && !userIdentity.isDeleted();
  }

  private boolean isSpaceMember(String spaceId, String username) {
    if (!StringUtils.isNumeric(spaceId)) {
      return false;
    }
    Space space = spaceService.getSpaceById(Long.parseLong(spaceId));
    return space != null && spaceService.isMember(space, username);
  }

}
