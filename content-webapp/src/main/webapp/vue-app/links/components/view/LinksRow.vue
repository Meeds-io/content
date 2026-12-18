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
<template>
  <v-card
    :title="description || name"
    :href="url"
    :target="target"
    :class="[shape.classes, hoverClass, look.compact && 'rounded-pill']"
    :style="shape.style"
    class="links-row-item d-flex flex-shrink-0 align-center ma-1 px-4 py-2"
    flat>
    <links-icon
      v-if="look.showIcon"
      :icon-size="look.iconSize"
      :icon-url="iconUrl"
      :icon="icon"
      :color="iconColor" />
    <div
      v-if="showText"
      :class="look.showIcon && 'ms-2'"
      class="text-start text-no-wrap">
      <div v-if="showName" class="text-body">
        <span :style="nameColor && {color: nameColor}">{{ name }}</span>
        <v-icon
          v-if="!link.sameTab"
          :color="nameColor"
          :class="!nameColor && 'icon-default-color'"
          size="12">
          fa-external-link-alt
        </v-icon>
      </div>
      <div v-if="showDescription" class="text-subtitle">
        <span :style="nameColor && {color: nameColor}">{{ description }}</span>
      </div>
    </div>
  </v-card>
</template>
<script>
import linkItem from '../../js/linkItem.js';

export default {
  mixins: [linkItem],
};
</script>
