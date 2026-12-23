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

import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.Page;

import io.meeds.layout.model.ApplicationSettingsContext;

/**
 * A manager's draft of a newsletter's page, as one read of it found it
 * stored: what a Save checks and what it publishes are this same read.
 *
 * @param page         the draft's tree
 * @param applications the stored windows of that tree, in tree order
 * @param windows      for each of them, at the same index, its settings
 *                       context, holding the preferences read with the tree
 */
public record NewsletterDraftPage(Page page, List<Application> applications, List<ApplicationSettingsContext> windows) {
}
