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
  <div class="block-accordion">
    <div
      v-for="section in sections"
      :key="section.id"
      :class="section.title && 'block-accordion-group'"
      class="block-accordion-section">
      <div
        v-if="section.title"
        :aria-level="2"
        role="heading"
        class="block-accordion-group-title text-header-title mt-4 mb-2">
        {{ section.title }}
      </div>
      <div
        v-for="item in section.items"
        :key="item.id"
        :data-anchor="item.anchor || null"
        class="block-accordion-item">
        <div
          :aria-level="section.title ? 3 : 2"
          role="heading"
          class="ma-0">
          <button
            :id="headingId(item)"
            :aria-expanded="isOpen(item) ? 'true' : 'false'"
            :aria-controls="panelId(item)"
            :style="isOpen(item) && openStyle || null"
            :class="isOpen(item) && 'block-accordion-heading-open'"
            class="block-accordion-heading d-flex align-center width-full text-start text-title py-3 px-2"
            type="button"
            @click="toggle(item)"
            @keydown="moveFocus">
            <span class="flex-grow-1">{{ item.heading }}</span>
            <v-icon
              :color="isOpen(item) && openColor || null"
              class="block-accordion-chevron ms-2"
              size="16">
              {{ isOpen(item) && 'fa-chevron-up' || 'fa-chevron-down' }}
            </v-icon>
          </button>
        </div>
        <div
          v-show="isOpen(item)"
          :id="panelId(item)"
          :aria-labelledby="headingId(item)"
          role="region"
          class="block-accordion-answer px-2 pb-3">
          <div v-sanitized-document="item.answer || ''" class="rich-editor-content"></div>
        </div>
      </div>
    </div>
  </div>
</template>
<script>
export default {
  props: {
    settings: {
      type: Object,
      default: null,
    },
    name: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    openIds: [],
    // Unique per application on the page: ids of two accordions never collide
    prefix: `BlockAccordion${Math.random().toString(36).substring(2, 10)}`,
  }),
  computed: {
    items() {
      return this.$accordionStyle.getVisibleItems(this.settings);
    },
    firstItemOpen() {
      return this.settings?.firstItemOpen ?? this.$accordionStyle.DEFAULTS.firstItemOpen;
    },
    oneOpenAtATime() {
      return this.settings?.oneOpenAtATime ?? this.$accordionStyle.DEFAULTS.oneOpenAtATime;
    },
    sections() {
      // Items with no group first, then each group with its items, in the order the editor set
      const groups = this.settings?.groups || [];
      const groupIds = groups.map(group => group.id);
      const sections = [];
      const ungrouped = this.items.filter(item => !groupIds.includes(item.group));
      if (ungrouped.length) {
        sections.push({id: 'ungrouped', title: null, items: ungrouped});
      }
      groups.forEach(group => {
        const items = this.items.filter(item => item.group === group.id);
        if (items.length) {
          // A group with no name shows no title, and its items are headings of the level of an ungrouped one
          sections.push({id: group.id, title: group.name?.trim?.() || null, items});
        }
      });
      return sections;
    },
    orderedItems() {
      return this.sections.flatMap(section => section.items);
    },
    openColor() {
      return this.$accordionStyle.getOpenItemColor(this.settings);
    },
    openStyle() {
      return {color: this.openColor};
    },
  },
  watch: {
    settings() {
      this.init();
    },
  },
  created() {
    this.init();
  },
  mounted() {
    window.addEventListener('hashchange', this.openAnchoredItem);
    this.openAnchoredItem();
  },
  beforeDestroy() {
    window.removeEventListener('hashchange', this.openAnchoredItem);
  },
  methods: {
    init() {
      const first = this.orderedItems[0];
      this.openIds = this.firstItemOpen && first ? [first.id] : [];
    },
    isOpen(item) {
      return this.openIds.includes(item.id);
    },
    open(item) {
      if (!this.isOpen(item)) {
        this.openIds = this.oneOpenAtATime ? [item.id] : [...this.openIds, item.id];
      }
    },
    toggle(item) {
      if (this.isOpen(item)) {
        this.openIds = this.openIds.filter(id => id !== item.id);
      } else {
        this.open(item);
      }
    },
    headingId(item) {
      return `${this.prefix}Heading-${item.id}`;
    },
    panelId(item) {
      return `${this.prefix}Panel-${item.id}`;
    },
    moveFocus(event) {
      // The keys of the WAI-ARIA accordion pattern: Enter and Space are the button's own
      // Read in the page's order, which a reorder saved by an editor changes
      const headings = Array.from(this.$el.querySelectorAll('.block-accordion-heading'));
      const index = headings.indexOf(event.currentTarget);
      let target = null;
      if (event.key === 'ArrowDown') {
        target = headings[(index + 1) % headings.length];
      } else if (event.key === 'ArrowUp') {
        target = headings[(index - 1 + headings.length) % headings.length];
      } else if (event.key === 'Home') {
        target = headings[0];
      } else if (event.key === 'End') {
        target = headings[headings.length - 1];
      }
      if (target) {
        event.preventDefault();
        target.focus();
      }
    },
    openAnchoredItem() {
      let anchor = null;
      try {
        anchor = window.decodeURIComponent(window.location.hash.substring(1));
      } catch (e) {
        return;
      }
      // An element of the page with this id is what the link targets: it wins over an item with that anchor,
      // as a section that carries its anchor as its id does
      if (!anchor || document.getElementById(anchor)) {
        return;
      }
      const item = this.orderedItems.find(orderedItem => orderedItem.anchor === anchor);
      if (item) {
        this.open(item);
        this.$nextTick(() => {
          const heading = this.$el.querySelector(`#${this.headingId(item)}`);
          heading?.scrollIntoView?.({block: 'start'});
          heading?.focus?.({preventScroll: true});
        });
      }
    },
  },
};
</script>
