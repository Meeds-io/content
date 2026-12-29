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
package io.meeds.content.newsletter.constant;

/**
 * The message codes a refused save answers: the client shows each through its
 * label.
 */
public final class NewsletterMessages {

  public static final String INVALID_NAME          = "newsletter.invalidName";

  public static final String INVALID_EMAIL_SUBJECT = "newsletter.invalidEmailSubject";

  public static final String INVALID_AUDIENCE      = "newsletter.invalidAudience";

  public static final String INVALID_EMAIL_ADDRESS = "newsletter.invalidEmailAddress";

  /** The template is unknown, disabled or not offered for newsletters. */
  public static final String INVALID_TEMPLATE      = "newsletter.invalidTemplate";

  /** A window of the design holds a value its application does not accept. */
  public static final String INVALID_DESIGN        = "newsletter.invalidDesign";

  /** No address made from the name could be given to the newsletter. */
  public static final String ADDRESS_NOT_AVAILABLE = "newsletter.addressNotAvailable";

  /** A test names no address. */
  public static final String TEST_NO_ADDRESS       = "newsletter.test.noAddress";

  /** A test names more addresses than one accepts. */
  public static final String TEST_TOO_MANY_ADDRESSES = "newsletter.test.tooManyAddresses";

  /** A test names no request, or one longer than a request is. */
  public static final String TEST_INVALID_REQUEST  = "newsletter.test.invalidRequest";

  /** Who saved the design last no longer manages the newsletter: a manager saves it first. */
  public static final String TEST_SAVE_FIRST       = "newsletter.test.saveFirst";

  /** A sending names no request, or one longer than a request is. */
  public static final String SEND_INVALID_REQUEST  = "newsletter.send.invalidRequest";

  /** The newsletter has no design to send. */
  public static final String SEND_NO_DESIGN        = "newsletter.send.noDesign";

  /** Who saved the design last no longer manages the newsletter: a manager saves it first. */
  public static final String SEND_LAST_EDITOR_NO_LONGER_MANAGES = "newsletter.send.lastEditorNoLongerManages";

  /** Too many sendings of the newsletter were asked for at once. */
  public static final String SEND_TRY_AGAIN        = "newsletter.send.tryAgain";

  /** The campaign no longer waits for an approval: it was approved, cancelled or given back to its preparation meanwhile. */
  public static final String CAMPAIGN_NOT_WAITING  = "newsletter.campaign.notWaiting";

  /** The campaign is not sent: only a sent campaign is deleted. */
  public static final String CAMPAIGN_NOT_SENT     = "newsletter.campaign.notSent";

  /**
   * A content the campaign lists no longer exists, is a post hidden since, or
   * is no longer open to the campaign's audience: every user recipient or,
   * for a Public or address-only one, who answers for the campaign's
   * content; or, for user recipients, it is open to fewer people than the
   * campaign stores. The campaign is prepared again, and waits for a new
   * approval.
   */
  public static final String CONTENT_CHANGED       = "newsletter.contentChanged";

  /**
   * Who answers for the campaign's content no longer manages the newsletter:
   * the campaign is not sent, and a manager saves the design before the next
   * one.
   */
  public static final String CAMPAIGN_LAST_EDITOR_NO_LONGER_MANAGES = "newsletter.campaign.lastEditorNoLongerManages";

  /** A schedule names no frequency, day, time or mode, or one that is not accepted. */
  public static final String SCHEDULE_INVALID      = "newsletter.schedule.invalid";

  /**
   * Who answers for the content of the newsletter's campaigns, the last
   * manager who saved its design or else its creator, would not manage it as
   * the save leaves it: nothing is saved.
   */
  public static final String SCHEDULE_NOT_MANAGED  = "newsletter.schedule.notManaged";

  /** The newsletter has no design to send on a schedule. */
  public static final String SCHEDULE_NO_DESIGN    = "newsletter.schedule.noDesign";

  private NewsletterMessages() {
    // Constants class
  }

}
