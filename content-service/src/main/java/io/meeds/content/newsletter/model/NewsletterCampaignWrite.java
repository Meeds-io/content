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
package io.meeds.content.newsletter.model;

import java.util.List;

/**
 * What a conditional write of a campaign did
 *
 * @param written whether the campaign was in the state the write asks for:
 *                  nothing is written otherwise
 * @param fileIds the copies of pictures whose records the write deleted:
 *                  nothing serves them any more, and the caller deletes them
 *                  once the write is committed
 */
public record NewsletterCampaignWrite(boolean written, List<Long> fileIds) {

  /** The campaign was not in the state the write asks for */
  public static final NewsletterCampaignWrite REFUSED = new NewsletterCampaignWrite(false, List.of());

  /**
   * @param  fileIds the copies of pictures whose records it deleted
   * @return         a write that was made
   */
  public static NewsletterCampaignWrite of(List<Long> fileIds) {
    return new NewsletterCampaignWrite(true, List.copyOf(fileIds));
  }

}
