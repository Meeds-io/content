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
package io.meeds.content.block.model;

import java.util.List;

/**
 * What the categories of a Cookie Consent can cover, but for the scripts, which
 * the addon that holds them lists
 *
 * @param siteType         the type of the site the block belongs to
 * @param siteName         its name
 * @param embeddedContents the embedded contents the addons declare
 */
public record SiteConsentItems(String siteType, String siteName, List<ConsentEmbeddedContent> embeddedContents) {
}
