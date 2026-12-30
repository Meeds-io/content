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
package io.meeds.content.newsletter.rest.model;

import java.util.List;

import io.meeds.content.newsletter.constant.NewsletterAudienceType;

/**
 * A sent campaign as a row of its readers' list.
 *
 * @param id             the campaign
 * @param newsletterId   its newsletter
 * @param name           the newsletter's name
 * @param date           the day it was sent on, as yyyy-MM-dd
 * @param path           the path of its web page
 * @param audienceType   how the audience shows
 * @param audience       the groups and spaces it was sent to that the reader
 *                         may know of
 * @param emailsCount    how many of the newsletter's email addresses are
 *                         subscribed now, not when it was sent
 * @param campaignsCount how many campaigns of the newsletter the reader reads
 * @param manager        whether the reader manages the newsletter, which is not
 *                         deleted
 * @param deletable      whether the reader may delete the campaign: they
 *                         manage its newsletter, deleted or not
 */
public record NewsletterCampaignRestEntity(long id,
                                           long newsletterId,
                                           String name,
                                           String date,
                                           String path,
                                           NewsletterAudienceType audienceType,
                                           List<NewsletterAudienceRestEntity> audience,
                                           long emailsCount,
                                           long campaignsCount,
                                           boolean manager,
                                           boolean deletable) {
}
