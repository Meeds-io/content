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

import io.meeds.content.newsletter.constant.CampaignItemAccess;

/**
 * A content a campaign lists, with who may open it
 *
 * @param id its row, 0 before it is stored
 * @param objectType the content's type
 * @param objectId its id
 * @param access who may open it
 * @param spaceId the space whose members alone may, 0 for none
 * @param closedToAddresses whether the email addresses no longer receive it
 */
public record NewsletterCampaignItem(long id, String objectType, String objectId, CampaignItemAccess access, long spaceId, boolean closedToAddresses) {
}
