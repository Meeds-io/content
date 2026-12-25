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
package io.meeds.content.activitylist.model;

import io.meeds.content.activitylist.constant.ActivityListAudienceKind;

/**
 * For whom an Activity List is computed
 *
 * @param kind             the audience's kind
 * @param username         the viewer, or the last editor; none for every user
 *                           recipient
 * @param recipientsAccess for every user recipient: whether all of them are
 *                           members of a space
 * @param manager          the manager told which items this audience leaves
 *                           out, null for none
 */
public record ActivityListAudience(ActivityListAudienceKind kind,
                                   String username,
                                   RecipientsAccess recipientsAccess,
                                   String manager) {

  /**
   * @param  username the user viewing a page
   * @return          an audience whose own access decides each item
   */
  public static ActivityListAudience viewer(String username) {
    return new ActivityListAudience(ActivityListAudienceKind.VIEWER, username, null, null);
  }

  /**
   * @param  recipientsAccess whether every user recipient is a member of a
   *                            space
   * @return                  an audience to which only the items every user
   *                          recipient can open are listed
   */
  public static ActivityListAudience everyUserRecipient(RecipientsAccess recipientsAccess) {
    return new ActivityListAudience(ActivityListAudienceKind.EVERY_USER_RECIPIENT, null, recipientsAccess, null);
  }

  /**
   * @param  username the last editor of a newsletter sent to a public or
   *                    email-only audience
   * @return          an audience whose own access, the editor's, decides each
   *                  item
   */
  public static ActivityListAudience lastEditor(String username) {
    return new ActivityListAudience(ActivityListAudienceKind.LAST_EDITOR, username, null, null);
  }

  /**
   * @param  username the manager who edits the newsletter
   * @return          the same audience, that manager being told which items it
   *                  leaves out
   */
  public ActivityListAudience toldTo(String username) {
    return new ActivityListAudience(kind, this.username, recipientsAccess, username);
  }

}
