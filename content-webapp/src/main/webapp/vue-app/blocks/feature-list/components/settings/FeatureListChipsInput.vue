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
  <div class="block-feature-list-chips-input">
    <div class="text-header mt-4 mb-2">{{ $t('contentBlock.featureList.item.chips') }}</div>
    <div
      v-for="chip in value"
      :key="chip.id"
      class="block-feature-list-chip-input d-flex align-center mb-2">
      <translation-text-field
        :id="`blockFeatureListChip-${chip.id}`"
        :value="chip.label"
        :maxlength="$featureListStyle.MAX_CHIP_LENGTH"
        drawer-title="contentBlock.featureList.item.chips.translation"
        class="width-auto flex-grow-1 block-feature-list-chip-field"
        no-expand-icon
        back-icon
        @input="setLabel(chip, $event)" />
      <v-btn
        :title="$t('contentBlock.featureList.item.chips.remove')"
        :aria-label="$t('contentBlock.featureList.item.chips.remove')"
        class="block-feature-list-chip-remove ms-2"
        icon
        small
        @click="remove(chip)">
        <v-icon class="icon-default-color" size="14">fa-times</v-icon>
      </v-btn>
    </div>
    <block-add-link
      v-if="value.length < $featureListStyle.MAX_CHIPS"
      label-key="contentBlock.featureList.item.chips.add"
      class="block-feature-list-chip-add"
      @click="add" />
  </div>
</template>
<script>
import BlockAddLink from '../../../common/components/BlockAddLink.vue';

export default {
  components: {
    'block-add-link': BlockAddLink,
  },
  props: {
    // The chips of an item: {id, label: a text per language}
    value: {
      type: Array,
      default: () => [],
    },
  },
  methods: {
    setLabel(chip, label) {
      this.$emit('input', this.value.map(other => (other === chip ? {...chip, label} : other)));
    },
    add() {
      this.$emit('input', [...this.value, this.$featureListStyle.toEditedChip()]);
    },
    remove(chip) {
      this.$emit('input', this.value.filter(other => other !== chip));
    },
  },
};
</script>
