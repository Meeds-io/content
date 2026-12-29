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
  <component
    :is="url ? 'a' : 'div'"
    :href="url"
    :target="target"
    :rel="rel"
    :style="rowStyle"
    :class="mobile ? 'flex-column align-start' : 'align-center'"
    class="block-feature-list-stack-row d-flex text-decoration-none text-start rounded-lg px-5 py-4"
    @mouseenter="hover = true"
    @mouseleave="hover = false"
    @focus="focus = true"
    @blur="focus = false">
    <div
      :style="mobile ? null : {flex: '0 0 200px'}"
      :class="mobile ? '' : 'me-4'"
      class="block-feature-list-title text-font-small-size font-weight-bold text-uppercase text-break">
      {{ item.title }}
    </div>
    <div
      v-if="chips.length"
      :class="mobile ? 'mt-2' : ''"
      class="block-feature-list-chips d-flex flex-wrap flex-grow-1">
      <span
        v-for="chip in chips"
        :key="chip.id"
        :style="chipStyle"
        class="block-feature-list-chip text-font-small-size rounded-pill px-3 py-1 me-2 my-1 text-break">
        {{ chip.label }}
      </span>
    </div>
  </component>
</template>
<script>
export default {
  props: {
    item: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    hover: false,
    focus: false,
  }),
  computed: {
    mobile() {
      return this.$vuetify.breakpoint.smAndDown;
    },
    url() {
      return this.item.url || null;
    },
    target() {
      return this.url && !this.item.sameTab && !this.url.startsWith('#') ? '_blank' : null;
    },
    rel() {
      return this.target ? 'noopener noreferrer' : null;
    },
    // A row with no link has no hover effect, and no row shifts on a narrow screen
    raised() {
      return !!this.url && !this.mobile && (this.hover || this.focus);
    },
    chips() {
      return (this.item.chips || []).filter(chip => chip.label);
    },
    rowStyle() {
      const shift = this.$vuetify.rtl ? '-8px' : '8px';
      return {
        color: this.$featureListStyle.getRowTextColor(this.item.background),
        background: this.$featureListStyle.getRowBackground(this.item.background),
        border: '1px solid color-mix(in srgb, currentColor 12%, transparent)',
        transform: this.raised ? `translateX(${shift})` : 'none',
        boxShadow: this.raised ? '0 6px 16px rgba(0, 0, 0, 0.2)' : 'none',
        transition: 'transform 0.2s, box-shadow 0.2s',
      };
    },
    chipStyle() {
      return {
        background: 'color-mix(in srgb, currentColor 12%, transparent)',
      };
    },
  },
};
</script>
