<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2020 - 2023 Meeds Association contact@meeds.io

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
  <div class="max-width-fit overflow-hidden" :class="[vAlignClass, hAlignClass]">
    <v-list
      v-if="links?.length && isColumn"
      :dense="!largeIcon"
      class="pa-0">
      <links-column
        v-for="link in links"
        :key="link.id"
        :link="link"
        :look="look"
        :large-icon="largeIcon" />
    </v-list>
    <component
      v-else-if="links?.length"
      :is="look.listInRow ? 'card-carousel' : 'div'"
      v-bind="look.listInRow && {
        dense: true,
        ...hoverRoom && {parentClass: hoverRoom},
      }"
      :class="!look.listInRow && ['d-flex flex-wrap', justifyClass, hoverRoom]">
      <component
        v-for="link in links"
        :key="link.id"
        :is="look.layout === 'ROW' ? 'links-row' : 'links-card'"
        :link="link"
        :look="look" />
    </component>
  </div>
</template>
<script>
import {LOOK_DEFAULTS, toLook} from '../../js/linksLook.js';

export default {
  props: {
    settings: {
      type: Object,
      default: null,
    },
    links: {
      type: Array,
      default: null,
    },
  },
  computed: {
    look() {
      const look = toLook(this.settings || {});
      const shown = {...look, iconSize: look.compact ? look.iconSize : this.olderIconSize, defaultColor: this.$itemLook.getSkinIconColor(this.$root.$el)};
      return this.$itemLook.toMobileLook(shown, this.$vuetify.breakpoint.smAndDown);
    },
    olderIconSize() {
      return this.settings?.showIcon && this.settings?.iconSize || (this.settings?.largeIcon && 48 || 34);
    },
    largeIcon() {
      return this.look.iconSize > 40;
    },
    hoverRoom() {
      return this.$itemLook.getHoverRoom(this.look);
    },
    isColumn() {
      return this.look.layout === 'COLUMN';
    },
    // The drawer offers no alignment for a column: only an older list keeps the one it had
    hAlign() {
      return this.isColumn && this.look.compact ? LOOK_DEFAULTS.hAlign : this.look.hAlign || 'CENTER';
    },
    vAlign() {
      return this.isColumn && this.look.compact ? 'START' : this.look.vAlign || 'CENTER';
    },
    vAlignClass() {
      return {START: 'mb-auto', END: 'mt-auto'}[this.vAlign] || 'my-auto';
    },
    hAlignClass() {
      return {START: 'me-auto', END: 'ms-auto'}[this.hAlign] || 'mx-auto';
    },
    justifyClass() {
      return {START: 'justify-start', END: 'justify-end'}[this.hAlign] || 'justify-center';
    },
  },
};
</script>
