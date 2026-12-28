/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
extensionRegistry.registerExtension('WebNotification', 'notification-group-extension', {
  rank: 55,
  name: 'newsletters',
  plugins: ['NewsletterCampaignPlugin', 'NewsletterNoticePlugin', 'NewsletterSkippedPlugin'],
  icon: 'fa-envelope-open-text',
});
extensionRegistry.registerExtension('WebNotification', 'notification-content-extension', {
  type: 'NewsletterCampaignPlugin',
  rank: 10,
  vueComponent: Vue.options.components['user-notification-newsletter-campaign'],
});
['NewsletterNoticePlugin', 'NewsletterSkippedPlugin'].forEach(type => extensionRegistry.registerExtension('WebNotification', 'notification-content-extension', {
  type,
  rank: 10,
  vueComponent: Vue.options.components['user-notification-newsletter-manager'],
}));
