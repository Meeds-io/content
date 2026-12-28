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

import io.meeds.layout.constant.EmailNoNewContent;
import io.meeds.layout.model.EmailPicture;

/**
 * A newsletter's page as an email, its pictures not copied yet
 *
 * @param email        the subject and the two parts
 * @param pictures     the pictures the HTML shows, each by its reference,
 *                       unique in the HTML and replaced by its copy's address
 * @param items        the contents its blocks list, each once
 * @param links        the links to contents of the platform it holds
 * @param noNewContent why it has nothing new: a block of it lists the contents
 *                       of a period and none of its blocks lists a content;
 *                       null when a block lists one, and when no block lists a
 *                       period
 */
public record NewsletterComposition(NewsletterEmailContent email,
                                    List<EmailPicture> pictures,
                                    List<NewsletterCampaignItem> items,
                                    List<NewsletterComposedLink> links,
                                    EmailNoNewContent noNewContent) {
}
