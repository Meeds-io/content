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

<!-- The look of a link in the Cards display -->
<template>
  <div>
    <links-option :label="$t('links.label.stylePreset')">
      <select
        id="linksStylePreset"
        :value="settings.stylePreset"
        :aria-label="$t('links.label.stylePreset')"
        class="width-auto ignore-vuetify-classes my-0"
        @change="$emit('select-preset', $event.target.value)">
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
      @input="$emit('update', 'radius', $event)" />
    <links-option
      :label="$t('links.label.transparent')"
      :hint="$t('links.label.transparent.hint')"
      :value="settings.transparent"
      @input="$emit('update', 'transparent', $event)" />
    <links-option
      v-if="!settings.transparent"
      :label="$t('links.label.border')"
      :hint="$t('links.label.border.hint')"
      :value="settings.border"
      @input="$emit('update', 'border', $event)" />
  </div>
</template>
<script>
import {PRESETS, getPresetRadius} from '../../js/linksDisplay.js';

export default {
  props: {
    settings: {
      type: Object,
      default: null,
    },
    // Changes whenever a preset replaces the settings
    version: {
      type: Number,
      default: 0,
    },
  },
  data: () => ({
    presets: PRESETS,
  }),
  computed: {
    defaultRadius() {
      return getPresetRadius(this.settings.stylePreset);
    },
  },
};
</script>
