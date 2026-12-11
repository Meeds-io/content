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
    :style="gridStyle"
    class="block-key-figures">
    <block-key-figure
      v-for="figure in figures"
      :key="figure.id"
      :number="figure.number"
      :unit="figure.unit"
      :label="figure.label"
      :icon-name="figure.icon === 'icon' ? figure.iconName : null"
      :icon-image-url="iconImageUrl(figure)"
      :color="color"
      :count-up="!!settings.countUp"
      :size="mobile ? 'narrow' : 'wide'" />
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
  computed: {
    figures() {
      return this.$keyFiguresStyle.getVisibleFigures(this.settings);
    },
    mobile() {
      return this.$vuetify.breakpoint.smAndDown;
    },
    gridStyle() {
      return this.$keyFiguresStyle.getGridStyle(this.settings?.figuresPerRow, this.mobile);
    },
    color() {
      return this.$keyFiguresStyle.getNumberColor(this.settings);
    },
  },
  methods: {
    iconImageUrl(figure) {
      return figure.icon === 'icon' && figure.iconImage?.fileId
        ? this.$keyFiguresStyle.getImageUrl(this.name, figure.iconImage.fileId)
        : null;
    },
  },
};
</script>
