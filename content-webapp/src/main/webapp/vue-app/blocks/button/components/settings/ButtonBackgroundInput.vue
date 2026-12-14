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
  <div class="block-button-background">
    <v-radio-group
      :value="value.type"
      class="my-0"
      hide-details
      @change="set('type', $event)">
      <v-radio
        v-for="type in $buttonStyle.BACKGROUND_TYPES"
        :key="type"
        :label="$t(`contentBlock.button.background.${type}`)"
        :value="type"
        :class="`block-button-background-${type}`" />
    </v-radio-group>
    <styling-color-picker
      v-if="value.type === 'color'"
      :value="value.color"
      :placeholder="defaultColor"
      :label="$t('contentBlock.button.background.colorField')"
      class="mt-2 block-button-background-color-field"
      resettable
      @input="set('color', $event || null)" />
    <template v-else>
      <template v-if="value.type === 'linear'">
        <div class="text-color mt-3">{{ $t('contentBlock.button.background.direction') }}</div>
        <v-radio-group
          :value="direction"
          class="my-0"
          hide-details
          row
          @change="setDirection">
          <v-radio
            v-for="preset in $buttonStyle.DIRECTIONS"
            :key="preset.name"
            :label="$t(`contentBlock.button.background.${preset.name}`)"
            :value="preset.name"
            :class="`block-button-background-${preset.name}`" />
        </v-radio-group>
        <div class="d-flex align-center mt-2" @focusout="refreshAngle($event, 'angle')">
          <div class="flex-grow-1 text-start text-color">{{ $t('contentBlock.button.background.angle') }}</div>
          <number-input
            :key="`angle-${angleKey}`"
            :value="value.angle"
            :min="0"
            :max="360"
            :step="5"
            class="ms-auto block-button-background-angle"
            editable
            @input="setAngle('angle', $event)" />
        </div>
      </template>
      <template v-else-if="value.type === 'radial'">
        <div class="text-color mt-3">{{ $t('contentBlock.button.background.center') }}</div>
        <v-radio-group
          :value="value.center"
          class="my-0"
          hide-details
          row
          @change="set('center', $event)">
          <v-radio
            v-for="center in $buttonStyle.CENTERS"
            :key="center"
            :label="$t(`contentBlock.button.background.center.${center}`)"
            :value="center"
            :class="`block-button-background-center-${center}`" />
        </v-radio-group>
      </template>
      <div
        v-else
        class="d-flex align-center mt-2"
        @focusout="refreshAngle($event, 'startAngle')">
        <div class="flex-grow-1 text-start text-color">{{ $t('contentBlock.button.background.startAngle') }}</div>
        <number-input
          :key="`start-angle-${angleKey}`"
          :value="value.startAngle"
          :min="0"
          :max="360"
          :step="5"
          class="ms-auto block-button-background-start-angle"
          editable
          @input="setAngle('startAngle', $event)" />
      </div>
      <styling-color-picker
        :value="value.from"
        :label="fromLabel"
        class="mt-2 block-button-background-from"
        @input="set('from', $event)" />
      <styling-color-picker
        :value="value.to"
        :label="toLabel"
        class="mt-2 block-button-background-to"
        @input="set('to', $event)" />
    </template>
  </div>
</template>
<script>
export default {
  props: {
    value: {
      type: Object,
      default: null,
    },
    // The background color of the Button's style, shown while none is picked; null for a style with none
    defaultColor: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    angleKey: 0,
  }),
  computed: {
    direction() {
      return this.$buttonStyle.DIRECTIONS.find(preset => preset.angle === this.value.angle)?.name || null;
    },
    fromLabel() {
      return this.$t(this.value.type === 'radial' ? 'contentBlock.button.background.centerColor' : 'contentBlock.button.background.startColor');
    },
    toLabel() {
      return this.$t(this.value.type === 'radial' ? 'contentBlock.button.background.edgeColor' : 'contentBlock.button.background.endColor');
    },
  },
  methods: {
    set(field, fieldValue) {
      this.$emit('input', {...this.value, [field]: fieldValue});
    },
    setDirection(name) {
      const preset = this.$buttonStyle.DIRECTIONS.find(direction => direction.name === name);
      if (preset) {
        this.set('angle', preset.angle);
        // The number input reads its value when it is created only
        this.angleKey++;
      }
    },
    setAngle(field, angle) {
      const typed = Number(angle);
      this.set(field, Number.isFinite(typed) ? Math.min(360, Math.max(0, Math.round(typed))) : 0);
    },
    refreshAngle(event, field) {
      // The field keeps what was typed: once the focus has left it and its own buttons, it shows the angle that is kept
      const row = event?.currentTarget;
      const input = row?.querySelector?.('input');
      if (input && !row.contains(event.relatedTarget) && String(input.value) !== String(this.value[field])) {
        this.angleKey++;
      }
    },
  },
};
</script>
