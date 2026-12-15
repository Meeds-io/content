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
        :hint="$t('links.label.outlined.hint')"
        :value="settings.outlined"
        @input="update('outlined', $event)" />
      <template v-else>
        <links-option :label="$t('links.label.stylePreset')">
          <select
            id="linksStylePreset"
            :value="settings.stylePreset"
            :aria-label="$t('links.label.stylePreset')"
            class="width-auto ignore-vuetify-classes my-0"
            @change="selectPreset($event.target.value)">
            <option
              v-for="preset in presets"
              :key="preset"
              :value="preset">
              {{ $t(`links.label.stylePreset.${preset}`) }}
            </option>
          </select>
        </links-option>
        <links-radius-input
          :key="`radius-${version}`"
          :value="settings.radius"
          :default-value="defaultRadius"
          class="mb-4"
          @input="update('radius', $event)" />
        <links-option
          :label="$t('links.label.transparent')"
          :hint="$t('links.label.transparent.hint')"
          :value="settings.transparent"
          @input="update('transparent', $event)" />
        <links-option
          v-if="!settings.transparent"
          :label="$t('links.label.border')"
          :hint="$t('links.label.border.hint')"
          :value="settings.border"
          @input="update('border', $event)" />
      </template>
    </template>
    <div class="text-color font-weight-bold mb-2">
      {{ $t('links.label.group.icon') }}
    </div>
    <links-option
      :label="$t('links.label.showIcon')"
      :value="settings.showIcon"
      @input="update('showIcon', $event)" />
    <links-option v-if="settings.showIcon" :label="$t('links.label.iconsSize')">
      <!-- number-input reads its value only when created: renewed when a preset changes it -->
      <number-input
        :key="`iconSize-${version}`"
        :value="settings.iconSize"
        :min="12"
        :max="60"
        :step="1"
        class="my-n2"
        @input="update('iconSize', $event)" />
    </links-option>
    <div class="text-color font-weight-bold mb-2">
      {{ $t('links.label.group.color') }}
    </div>
    <links-option
      :label="$t('links.label.linkColors')"
      :hint="filledBubbles ? $t('links.label.linkColors.bubblesHint') : $t('links.label.linkColors.hint')"
      :value="settings.linkColors"
      @input="update('linkColors', $event)" />
    <links-option
      v-if="cards && !settings.transparent"
      :label="colorLabel">
      <color-picker
        :value="settings.color"
        :placeholder="filledBubbles ? primaryColor : null"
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
      v-if="cards"
      :label="$t('links.label.namePosition')"
      :hint="circle ? $t('links.label.namePosition.circleHint') : null">
      <select
        id="linksNamePosition"
        :value="nameBelow ? 'BELOW' : 'INSIDE'"
        :disabled="!settings.showName"
        :aria-label="$t('links.label.namePosition')"
        class="width-auto ignore-vuetify-classes my-0"
        @change="update('namePosition', $event.target.value)">
        <option :disabled="circle" value="INSIDE">{{ $t('links.label.namePosition.INSIDE') }}</option>
        <option value="BELOW">{{ $t('links.label.namePosition.BELOW') }}</option>
      </select>
    </links-option>
    <links-option
      v-else
      :label="$t('links.label.showDescription')"
      :value="settings.showDescription"
      @input="update('showDescription', $event)" />
    <template v-if="!column">
      <div class="text-color mb-2">
        {{ $t('links.label.align') }}
      </div>
      <div class="d-flex mb-4">
        <v-radio-group
          v-for="axis in axes"
          :key="axis.key"
          :value="settings[axis.key]"
          :aria-label="$t('links.label.align')"
          class="col-6 mt-0 pa-0"
          hide-details
          @change="update(axis.key, $event)">
          <v-radio
            v-for="(label, alignment) in axis.labels"
            :key="alignment"
            :value="alignment"
            class="ma-0 pa-0">
            <template #label>
              <span class="text-body">{{ $t(label) }}</span>
            </template>
          </v-radio>
        </v-radio-group>
      </div>
    </template>
  </div>
</template>
<script>
import {PRESETS, applyPreset, getPresetRadius, getSkinPrimaryColor, isBubbles, isCards, isCircle, isNameBelow} from '../../js/linksDisplay.js';

const H_ALIGN = {
  key: 'hAlign',
  labels: {
    START: 'links.label.left',
    CENTER: 'links.label.center',
    END: 'links.label.right',
  },
};
const V_ALIGN = {
  key: 'vAlign',
  labels: {
    START: 'links.label.top',
    CENTER: 'links.label.middle',
    END: 'links.label.bottom',
  },
};

export default {
  props: {
    settings: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    presets: PRESETS,
    primaryColor: null,
    // Changes whenever a preset replaces the settings
    version: 0,
  }),
  computed: {
    cards() {
      return isCards(this.settings);
    },
    column() {
      return this.settings.type === 'COLUMN';
    },
    filledBubbles() {
      return isBubbles(this.settings) && !this.settings.transparent;
    },
    colorLabel() {
      return this.filledBubbles && this.settings.linkColors ? this.$t('links.label.fallbackColor') : this.$t('links.label.cardColor');
    },
    defaultRadius() {
      return getPresetRadius(this.settings.stylePreset);
    },
    circle() {
      return isCircle(this.settings);
    },
    nameBelow() {
      return isNameBelow(this.settings);
    },
    axes() {
      return this.cards ? [H_ALIGN, V_ALIGN] : [H_ALIGN];
    },
  },
  created() {
    this.primaryColor = getSkinPrimaryColor();
  },
  methods: {
    update(key, value) {
      this.$emit('update', {[key]: value});
    },
    selectPreset(stylePreset) {
      this.version++;
      this.$emit('update', applyPreset(this.settings, stylePreset));
    },
  },
};
</script>
