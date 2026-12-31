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
  <div
    :class="vertical ? 'block-tabs-left d-flex pt-3' : 'block-tabs-top'"
    class="block-tabs">
    <!-- The pointer and the focus only stop the rotation: the pause button is its keyboard equivalent -->
    <!-- eslint-disable-next-line vuejs-accessibility/no-static-element-interactions -->
    <div
      :class="vertical ? 'flex-column align-stretch me-4' : 'align-center mb-4'"
      class="block-tabs-bar d-flex flex-shrink-0"
      @mouseenter="hovered = true"
      @mouseleave="hovered = false"
      @focusin="enterFocus"
      @focusout="leaveFocus">
      <div
        :aria-orientation="vertical ? 'vertical' : 'horizontal'"
        :class="vertical ? 'flex-column' : 'flex-nowrap overflow-x-auto scrollbar-width-none flex-grow-1'"
        :style="listStyle"
        class="block-tabs-list d-flex"
        role="tablist">
        <button
          v-for="tab in tabs"
          :id="tabId(tab)"
          :key="tab.id"
          :aria-selected="isSelected(tab) ? 'true' : 'false'"
          :aria-controls="panelId(tab)"
          :tabindex="isSelected(tab) ? 0 : -1"
          :style="tabStyle(tab)"
          :class="[isSelected(tab) ? 'block-tabs-tab-selected font-weight-bold' : 'text-subtitle-color', vertical && 'border-radius']"
          :data-anchor="tab.anchor || null"
          class="block-tabs-tab position-relative d-flex align-center flex-shrink-0 text-start text-font-size py-3 px-4"
          role="tab"
          type="button"
          @click="select(tab, true)"
          @keydown="moveFocus">
          <span
            v-if="rotating"
            :style="{backgroundColor: activeColor(tab)}"
            class="block-tabs-marker flex-shrink-0 me-2"
            style="width: 8px; height: 8px; border-radius: 2px;"
            aria-hidden="true"></span>
          <span class="block-tabs-tab-name d-inline-flex flex-column">
            <span>{{ tab.name }}</span>
            <!-- Keeps the width the name has in bold, so that selecting a tab moves nothing -->
            <span
              class="font-weight-bold overflow-hidden"
              style="height: 0; visibility: hidden;"
              aria-hidden="true">{{ tab.name }}</span>
          </span>
          <span
            v-if="progressShown || vertical"
            :style="trackStyle"
            class="block-tabs-progress position-absolute"
            aria-hidden="true">
            <span
              :style="progressStyle(tab)"
              class="block-tabs-progress-value d-block"></span>
          </span>
        </button>
      </div>
      <v-btn
        v-if="rotating"
        :title="$t(paused ? 'contentBlock.tabs.play' : 'contentBlock.tabs.pause')"
        :aria-label="$t(paused ? 'contentBlock.tabs.play' : 'contentBlock.tabs.pause')"
        :class="vertical ? 'align-self-start mt-2' : 'ms-2'"
        class="block-tabs-pause flex-shrink-0"
        icon
        @click="togglePause">
        <v-icon size="14">{{ paused ? 'fa-play' : 'fa-pause' }}</v-icon>
      </v-btn>
      <div
        v-if="!vertical && $scopedSlots.actions"
        class="block-tabs-actions flex-shrink-0 ms-2">
        <slot name="actions"></slot>
      </div>
    </div>
    <!-- Tabs on the left have no row on top: the actions stay in the application's corner, over the content -->
    <div
      v-if="vertical && $scopedSlots.actions"
      class="block-tabs-actions position-absolute t-0 r-0 z-index-one">
      <slot name="actions" :corner="true"></slot>
    </div>
    <div class="block-tabs-panels flex-grow-1">
      <div
        v-for="tab in tabs"
        v-show="isSelected(tab)"
        :id="panelId(tab)"
        :key="tab.id"
        :aria-labelledby="tabId(tab)"
        class="block-tabs-panel"
        role="tabpanel"
        tabindex="0">
        <block-tabs-panel
          :tab="tab"
          :name="name"
          :settings="settings"
          :mobile="mobile"
          :selected="isSelected(tab)"
          @update:video-in-use="videoInUse = $event" />
      </div>
    </div>
  </div>
</template>
<script>
import rotation from '../js/TabsRotation.js';

export default {
  mixins: [rotation],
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
    selectedId: null,
  }),
  computed: {
    tabs() {
      return this.$tabsStyle.getVisibleTabs(this.settings);
    },
    mobile() {
      return this.$vuetify.breakpoint.smAndDown;
    },
    vertical() {
      // On a narrow screen the tabs are a row that slides, whatever their position
      return !this.mobile && this.settings?.tabPosition === 'left';
    },
    rotating() {
      // A visitor who asks for reduced motion sees no rotation, and no pause button for it
      return !!this.settings?.autoplay && !this.reducedMotion && this.tabs.length > 1;
    },
    progressShown() {
      return this.rotating && (this.settings?.showProgress ?? this.$tabsStyle.DEFAULTS.showProgress);
    },
    duration() {
      return Number(this.settings?.timePerTab || this.$tabsStyle.DEFAULTS.timePerTab) * 1000;
    },
    prefix() {
      // Unique per component on the page: ids of two tabs applications never collide
      return `BlockTabs${this._uid}`;
    },
    trackStyle() {
      return this.$tabsStyle.getTrackStyle(this.vertical);
    },
    listStyle() {
      // Top tabs with no progress line sit on one line under the whole row
      return this.vertical || this.progressShown ? null : {boxShadow: `inset 0 -1px 0 ${this.$tabsStyle.TRACK_COLOR}`};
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
    window.addEventListener('hashchange', this.selectAnchoredTab);
    this.selectAnchoredTab();
  },
  beforeDestroy() {
    window.removeEventListener('hashchange', this.selectAnchoredTab);
  },
  methods: {
    init() {
      if (!this.tabs.some(tab => tab.id === this.selectedId)) {
        this.selectedId = this.tabs[0]?.id || null;
      }
      this.elapsed = 0;
    },
    isSelected(tab) {
      return tab.id === this.selectedId;
    },
    next() {
      const index = this.tabs.findIndex(tab => tab.id === this.selectedId);
      this.select(this.tabs[(index + 1) % this.tabs.length], false);
    },
    select(tab, byVisitor) {
      this.selectedId = tab.id;
      this.elapsed = 0;
      if (byVisitor) {
        // The rotation restarts from the tab a visitor chose, once the pointer and the keyboard focus have left the tabs
        this.paused = false;
      }
      this.$nextTick(this.revealSelected);
    },
    revealSelected() {
      // The row hides its scrollbar: the selected tab is brought into view, along the row only
      const list = this.$el?.querySelector?.('.block-tabs-list');
      const button = this.$el?.querySelector?.('.block-tabs-tab-selected');
      if (this.vertical || !list || !button) {
        return;
      }
      const row = list.getBoundingClientRect();
      const tab = button.getBoundingClientRect();
      if (tab.left < row.left) {
        list.scrollLeft -= row.left - tab.left;
      } else if (tab.right > row.right) {
        list.scrollLeft += tab.right - row.right;
      }
    },
    activeColor(tab) {
      return this.$tabsStyle.getActiveColor(tab);
    },
    tabStyle(tab) {
      return this.isSelected(tab) ? this.$tabsStyle.getSelectedTabStyle(tab, this.vertical, this.progressShown) : null;
    },
    progressStyle(tab) {
      return this.$tabsStyle.getProgressStyle(tab, this.vertical, this.selectedProgress(tab));
    },
    selectedProgress(tab) {
      // In a column every tab has its line: the selected tab's is full when no progress plays along it
      if (!this.isSelected(tab)) {
        return 0;
      }
      return this.progressShown ? this.progress : 1;
    },
    tabId(tab) {
      return `${this.prefix}Tab-${tab.id}`;
    },
    panelId(tab) {
      return `${this.prefix}Panel-${tab.id}`;
    },
    moveFocus(event) {
      // The keys of the WAI-ARIA tabs pattern, with the tab selected as it gets the focus
      const buttons = Array.from(this.$el.querySelectorAll('.block-tabs-tab'));
      const index = buttons.indexOf(event.currentTarget);
      const next = this.vertical ? 'ArrowDown' : (this.$vuetify.rtl ? 'ArrowLeft' : 'ArrowRight');
      const previous = this.vertical ? 'ArrowUp' : (this.$vuetify.rtl ? 'ArrowRight' : 'ArrowLeft');
      let target = -1;
      if (event.key === next) {
        target = (index + 1) % buttons.length;
      } else if (event.key === previous) {
        target = (index - 1 + buttons.length) % buttons.length;
      } else if (event.key === 'Home') {
        target = 0;
      } else if (event.key === 'End') {
        target = buttons.length - 1;
      }
      if (target >= 0) {
        event.preventDefault();
        this.select(this.tabs[target], true);
        buttons[target].focus();
        buttons[target].scrollIntoView?.({block: 'nearest', inline: 'nearest'});
      }
    },
    selectAnchoredTab() {
      let anchor = null;
      try {
        anchor = window.decodeURIComponent(window.location.hash.substring(1));
      } catch (e) {
        return;
      }
      // An element of the page with this id is what the link targets: it wins over a tab with that anchor, as a
      // section that carries its anchor as its id does
      if (!anchor || document.getElementById(anchor)) {
        return;
      }
      const tab = this.tabs.find(visibleTab => visibleTab.anchor === anchor);
      if (tab) {
        this.select(tab, true);
        this.$nextTick(() => {
          const button = this.$el.querySelector(`#${this.tabId(tab)}`);
          button?.scrollIntoView?.({block: 'start'});
          button?.focus?.({preventScroll: true});
        });
      }
    },
  },
};
</script>
