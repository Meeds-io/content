<!--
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
-->

<!-- The look of the links, in the display type the drawer selects -->
<template>
  <div>
    <template v-if="!column">
      <div class="text-color font-weight-bold mb-2">
        {{ $t('links.label.group.item') }}
      </div>
      <links-option
        v-if="!cards"
        :label="$t('links.label.outlined')"
        :value="settings.outlined"
        @input="update('outlined', $event)" />
      <links-cards-options
        v-else
        :settings="settings"
        :version="version"
        @update="update" />
      <links-option
        :label="$t('links.label.hoverAnimation')"
        :value="settings.hoverAnimation"
        @input="update('hoverAnimation', $event)" />
      <links-option
        v-if="settings.hoverAnimation"
        :label="$t('links.label.hoverEffect')">
        <select
          id="linksHoverEffect"
          :value="settings.hoverEffect || 'LIFT'"
          :aria-label="$t('links.label.hoverEffect')"
          class="width-auto ignore-vuetify-classes my-0"
          @change="update('hoverEffect', $event.target.value)">
          <option
            v-for="effect in hoverEffects"
            :key="effect"
            :value="effect">
            {{ $t(`links.label.hoverEffect.${effect}`) }}
          </option>
        </select>
      </links-option>
    </template>
    <div class="text-color font-weight-bold mb-2">
      {{ $t('links.label.group.icon') }}
    </div>
    <links-option
      :label="$t('links.label.showIcon')"
      :value="settings.showIcon"
      @input="update('showIcon', $event)" />
    <links-option v-if="settings.showIcon" :label="$t('links.label.iconsSize')">
      <!-- number-input reads its value only when created: renewed when the settings are replaced -->
      <number-input
        :key="`iconSize-${version}`"
        :value="iconSize"
        :min="12"
        :max="maxIconSize"
        :step="1"
        :minus-title="$t('links.label.decrease', {0: $t('links.label.iconSize')})"
        :plus-title="$t('links.label.increase', {0: $t('links.label.iconSize')})"
        class="my-n2"
        @input="setIconSize" />
    </links-option>
    <div class="text-color font-weight-bold mb-2">
      {{ $t('links.label.group.color') }}
    </div>
    <links-option
      :label="$t('links.label.linkColors')"
      :value="settings.linkColors"
      @input="update('linkColors', $event)" />
    <links-option
      v-if="filledRow || (cards && !settings.transparent)"
      :label="colorLabel">
      <color-picker
        :value="pickerColor"
        :placeholder="colorPlaceholder"
        :aria-label="colorLabel"
        swatch-size="28px"
        resettable
        @input="update('color', $event || null)" />
    </links-option>
    <div class="text-color font-weight-bold mb-2">
      {{ $t('links.label.group.names') }}
    </div>
    <links-option
      :label="$t('links.label.showName')"
      :value="settings.showName"
      @input="update('showName', $event)" />
    <links-option
      :label="$t('links.label.showDescription')"
      :value="settings.showDescription"
      @input="update('showDescription', $event)" />
    <links-option
      v-if="cards"
      :label="$t('links.label.namePosition')">
      <select
        id="linksNamePosition"
        :value="nameBelow ? 'BELOW' : 'INSIDE'"
        :disabled="!settings.showName && !settings.showDescription"
        :aria-label="$t('links.label.namePosition')"
        class="width-auto ignore-vuetify-classes my-0"
        @change="update('namePosition', $event.target.value)">
        <option :disabled="circle" value="INSIDE">{{ $t('links.label.namePosition.INSIDE') }}</option>
        <option value="BELOW">{{ $t('links.label.namePosition.BELOW') }}</option>
      </select>
    </links-option>
    <links-alignment-options
      v-if="!column"
      :settings="settings"
      @update="update" />
  </div>
</template>
<script>
import {HOVER_EFFECTS, getMaxIconSize, getSkinPrimaryColor, isCards, isCircle, isFilledRow, isNameBelow, withAlpha} from '../../js/linksDisplay.js';

export default {
  props: {
    settings: {
      type: Object,
      default: null,
    },
    // Changes whenever the settings are replaced rather than edited
    version: {
      type: Number,
      default: 0,
    },
  },
  data: () => ({
    hoverEffects: HOVER_EFFECTS,
    primaryColor: null,
  }),
  computed: {
    cards() {
      return isCards(this.settings);
    },
    column() {
      return this.settings.type === 'COLUMN';
    },
    filledCards() {
      return this.cards && !this.settings.transparent;
    },
    filledRow() {
      return isFilledRow(this.settings);
    },
    colorLabel() {
      if ((this.filledCards || this.filledRow) && this.settings.linkColors) {
        return this.$t('links.label.fallbackColor');
      }
      return this.filledRow ? this.$t('links.label.color') : this.$t('links.label.cardColor');
    },
    // The color the links take while none is set: none for a list that keeps its cards as they were made
    colorPlaceholder() {
      return this.filledRow || this.settings.compact || this.settings.linkColors ? this.primaryColor : null;
    },
    pickerColor() {
      return withAlpha(this.settings.color);
    },
    iconSize() {
      return Math.min(this.settings.iconSize, this.maxIconSize);
    },
    maxIconSize() {
      return getMaxIconSize(this.settings);
    },
    circle() {
      return isCircle(this.settings);
    },
    nameBelow() {
      return isNameBelow(this.settings);
    },
  },
  created() {
    this.primaryColor = withAlpha(getSkinPrimaryColor());
  },
  methods: {
    update(key, value) {
      this.$emit('update', {[key]: value});
    },
    // number-input emits its value once created: a larger stored size is kept until edited
    setIconSize(iconSize) {
      if (iconSize !== this.iconSize) {
        this.update('iconSize', iconSize);
      }
    },
  },
};
</script>
