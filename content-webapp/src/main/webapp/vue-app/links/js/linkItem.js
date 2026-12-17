/*
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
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
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
*/

import {getHoverStyle, getShineStyle, getSkinIconColor, getSymbolColor, isAnimated} from './linksDisplay.js';

// What the views of a link share, whatever the display type
export default {
  props: {
    link: {
      type: Object,
      default: null,
    },
    // The list's settings, with the icon size to show
    settings: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    focused: false,
    hover: false,
  }),
  computed: {
    name() {
      return this.$t(this.link?.name?.[this.$root.language] || this.link?.name?.[this.$root.defaultLanguage]);
    },
    description() {
      return this.$t(this.link?.description?.[this.$root.language] || this.link?.description?.[this.$root.defaultLanguage]);
    },
    url() {
      return this.$utils.toLinkUrl(this.link?.url, {
        urls: true,
        email: true,
        phone: true,
      });
    },
    target() {
      return this.link?.sameTab && '_self' || '_blank';
    },
    iconUrl() {
      if (this.link?.iconSrc) {
        return this.$utils.convertImageDataAsSrc(this.link.iconSrc);
      } else {
        return this.link?.iconUrl;
      }
    },
    icon() {
      return this.link?.icon;
    },
    iconColor() {
      return getSymbolColor(this.settings, this.link, getSkinIconColor(this.$root.$el));
    },
    showName() {
      return !!this.settings?.showName && !!this.name;
    },
    showDescription() {
      return !!this.settings?.showDescription && !!this.description;
    },
    raised() {
      return isAnimated(this.settings) && (this.hover || this.focused);
    },
    hoverStyle() {
      return getHoverStyle(this.settings, this.raised);
    },
    shineStyle() {
      return getShineStyle(this.settings, this.raised);
    },
    // An outline follows the corners
    focusStyle() {
      return this.focused ? {outline: '2px solid var(--allPagesPrimaryColor, #3F8487)', outlineOffset: '2px'} : {outline: 'none'};
    },
  },
  methods: {
    onFocus(event) {
      // Not shown for a click
      this.focused = event.target.matches(':focus-visible');
    },
  },
};
