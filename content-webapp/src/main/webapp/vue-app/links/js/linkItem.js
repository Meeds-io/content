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

// What the views of a link share, whatever the layout
export default {
  props: {
    link: {
      type: Object,
      default: null,
    },
    // The list's look, with the icon size to show
    look: {
      type: Object,
      default: null,
    },
  },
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
        anchors: true,
      });
    },
    target() {
      // An anchor is a section of this page
      return (this.link?.sameTab || this.url?.startsWith?.('#')) && '_self' || '_blank';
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
      return this.$itemLook.getIconColor(this.look, this.link?.color, this.$itemLook.getSkinIconColor(this.$root.$el));
    },
    nameColor() {
      return this.$itemLook.getNameColor(this.look, this.link?.color);
    },
    shape() {
      return this.$itemLook.getShape(this.look, this.link?.color);
    },
    hoverClass() {
      return this.$itemLook.getHoverClass(this.look);
    },
    showName() {
      return !!this.look?.showName && !!this.name;
    },
    showDescription() {
      return !!this.look?.showDescription && !!this.description;
    },
    showText() {
      return this.showName || this.showDescription;
    },
  },
};
