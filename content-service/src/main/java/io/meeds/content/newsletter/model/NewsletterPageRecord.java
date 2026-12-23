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

import java.io.Serializable;
import java.time.Instant;

import io.meeds.content.newsletter.constant.NewsletterPageState;

/**
 * The record of a page of a newsletter's design
 *
 * @param id           the record's id
 * @param newsletterId the newsletter
 * @param pageName     the page's name in the module's site
 * @param state        pending, current or retired
 * @param since        when it entered that state
 */
public record NewsletterPageRecord(long id, long newsletterId, String pageName, NewsletterPageState state, Instant since)
    implements Serializable {
}
