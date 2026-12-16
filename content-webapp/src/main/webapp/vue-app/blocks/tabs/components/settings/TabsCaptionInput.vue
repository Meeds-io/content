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
  <div class="block-tabs-caption-input">
    <div class="text-header mt-4 mb-2">{{ $t('contentBlock.tabs.tab.caption') }}</div>
    <translation-text-field
      id="blockTabsTabCaption"
      :value="caption"
      :maxlength="$tabsStyle.MAX_CAPTION_LENGTH"
      drawer-title="contentBlock.tabs.tab.caption.translation"
      class="width-auto flex-grow-1 block-tabs-tab-caption"
      no-expand-icon
      back-icon
      @input="$emit('update:caption', $event)" />
    <div class="text-header mt-4 mb-2">{{ $t('contentBlock.tabs.tab.captionLinkLabel') }}</div>
    <translation-text-field
      id="blockTabsTabCaptionLinkLabel"
      :value="linkLabel"
      :maxlength="$tabsStyle.MAX_LINK_LABEL_LENGTH"
      drawer-title="contentBlock.tabs.tab.captionLinkLabel.translation"
      class="width-auto flex-grow-1 block-tabs-tab-caption-link-label"
      no-expand-icon
      back-icon
      @input="$emit('update:link-label', $event)" />
    <block-link-input
      :url="linkUrl"
      :same-tab="linkSameTab"
      label-key="contentBlock.tabs.tab.captionLinkUrl"
      placeholder-key="contentBlock.tabs.tab.captionLinkUrl.placeholder"
      same-tab-key="contentBlock.tabs.tab.captionLinkSameTab"
      same-tab-switch
      class-prefix="block-tabs-tab-caption"
      @update:url="$emit('update:link-url', $event)"
      @update:same-tab="$emit('update:link-same-tab', $event)" />
  </div>
</template>
<script>
export default {
  props: {
    // A text per language
    caption: {
      type: Object,
      default: null,
    },
    // A text per language
    linkLabel: {
      type: Object,
      default: null,
    },
    linkUrl: {
      type: String,
      default: null,
    },
    linkSameTab: {
      type: Boolean,
      default: false,
    },
  },
};
</script>
