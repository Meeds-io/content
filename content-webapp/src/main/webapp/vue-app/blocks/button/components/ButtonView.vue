<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io

 This program is free software; you can redistribute it and/or
 modify it under the terms of the GNU Lesser General Public
 License as published by the Free Software Foundation; either
 version 3 of the License, or (at your option) any later version.
 This program is distributed in the hope that it will be useful,
 but WITHOUT ANY WARRANTY; without even the implied warranty of
 MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 Lesser General Public License for more details.

 You should have received a copy of the GNU Lesser General Public License
 along with this program; if not, write to the Free Software Foundation,
 Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.

-->
<template>
  <div :class="alignmentClass" class="block-button d-flex">
    <component
      :is="url ? 'a' : 'span'"
      :href="url"
      :target="target"
      :rel="rel"
      :style="buttonStyle"
      class="block-button-link d-inline-flex align-center justify-center px-4 py-2 font-weight-bold text-decoration-none">
      <v-icon
        v-if="iconPosition === 'before'"
        :size="iconSize"
        :color="textColor"
        class="block-button-icon me-2">
        {{ iconName }}
      </v-icon>
      <span class="block-button-label">{{ settings.label }}</span>
      <v-icon
        v-if="iconPosition === 'after'"
        :size="iconSize"
        :color="textColor"
        class="block-button-icon ms-2">
        {{ iconName }}
      </v-icon>
    </component>
  </div>
</template>
<script>
export default {
  props: {
    settings: {
      type: Object,
      default: null,
    },
  },
  computed: {
    url() {
      return this.settings?.url || null;
    },
    target() {
      return this.url && !this.settings?.sameTab && !this.url.startsWith('#') ? '_blank' : null;
    },
    rel() {
      return this.target ? 'noopener noreferrer' : null;
    },
    buttonStyle() {
      return this.$buttonStyle.getButtonStyle(this.settings);
    },
    textColor() {
      return this.$buttonStyle.getTextColor(this.settings);
    },
    iconPosition() {
      return this.settings?.icon?.position || 'none';
    },
    iconName() {
      return this.settings?.icon?.name || this.$buttonStyle.DEFAULT_ICON;
    },
    iconSize() {
      return this.settings?.icon?.size || this.$buttonStyle.DEFAULT_ICON_SIZE;
    },
    alignmentClass() {
      if (this.settings?.alignment === 'center') {
        return 'justify-center';
      } else if (this.settings?.alignment === 'right') {
        return 'justify-end';
      } else {
        return 'justify-start';
      }
    },
  },
};
</script>
