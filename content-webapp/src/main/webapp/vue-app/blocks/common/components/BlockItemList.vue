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
  <div class="block-item-list">
    <!-- The row is a mouse drop target only: the up and down buttons are its keyboard equivalent -->
    <!-- eslint-disable-next-line vuejs-accessibility/no-static-element-interactions -->
    <div
      v-for="(item, index) in items"
      :key="item.id || index"
      :class="[itemClass && itemClass(item), {'block-item-row-dragged': draggedIndex === index, 'block-item-row-target': targetIndex === index}]"
      class="block-item-row d-flex align-center py-1"
      @dragover.prevent="targetIndex = index"
      @dragleave="targetIndex = null"
      @drop.prevent="drop(index)">
      <v-icon
        :title="$t('contentBlock.list.drag')"
        class="block-item-grip icon-default-color me-2"
        size="16"
        draggable="true"
        @dragstart="dragStart($event, index)"
        @dragend="dragEnd">
        fa-grip-vertical
      </v-icon>
      <div class="block-item-label flex-grow-1 text-start text-truncate">
        <slot :item="item" :index="index"></slot>
      </div>
      <v-btn
        :disabled="index === 0"
        :title="$t('contentBlock.list.moveUp')"
        :aria-label="$t('contentBlock.list.moveUp')"
        class="block-item-up"
        icon
        small
        @click="move(index, index - 1)">
        <v-icon size="14">fa-arrow-up</v-icon>
      </v-btn>
      <v-btn
        :disabled="index === items.length - 1"
        :title="$t('contentBlock.list.moveDown')"
        :aria-label="$t('contentBlock.list.moveDown')"
        class="block-item-down"
        icon
        small
        @click="move(index, index + 1)">
        <v-icon size="14">fa-arrow-down</v-icon>
      </v-btn>
      <v-btn
        v-if="!noEdit"
        :title="$t('contentBlock.list.edit')"
        :aria-label="$t('contentBlock.list.edit')"
        class="block-item-edit"
        icon
        small
        @click="$emit('edit', index)">
        <v-icon class="icon-default-color" size="14">fa-edit</v-icon>
      </v-btn>
      <v-btn
        v-if="!noDelete && (!canDelete || canDelete(item))"
        :title="$t('contentBlock.list.delete')"
        :aria-label="$t('contentBlock.list.delete')"
        class="block-item-delete"
        icon
        small
        @click="remove(index)">
        <v-icon class="error-color" size="14">fa-trash-alt</v-icon>
      </v-btn>
    </div>
    <block-add-link
      v-if="!noAdd && (!max || items.length < max)"
      :label-key="addLabelKey"
      class="block-item-add mt-2"
      @click="$emit('add')" />
  </div>
</template>
<script>
import BlockAddLink from './BlockAddLink.vue';

export default {
  components: {
    'block-add-link': BlockAddLink,
  },
  props: {
    items: {
      type: Array,
      default: () => [],
    },
    max: {
      type: Number,
      default: 0,
    },
    addLabelKey: {
      type: String,
      default: null,
    },
    // The list of a part of the items, added from a button of its own
    noAdd: {
      type: Boolean,
      default: false,
    },
    // A list of fixed items, which are only put in order
    noEdit: {
      type: Boolean,
      default: false,
    },
    noDelete: {
      type: Boolean,
      default: false,
    },
    // Whether an item can be removed, for a list with one that can't
    canDelete: {
      type: Function,
      default: null,
    },
    // The classes of an item's row, for a list whose items are not all of one kind
    itemClass: {
      type: Function,
      default: null,
    },
  },
  data: () => ({
    draggedIndex: null,
    targetIndex: null,
  }),
  methods: {
    dragStart(event, index) {
      this.draggedIndex = index;
      event.dataTransfer.effectAllowed = 'move';
      // Firefox starts a drag only when it carries data
      event.dataTransfer.setData('text/plain', String(index));
    },
    dragEnd() {
      this.draggedIndex = null;
      this.targetIndex = null;
    },
    drop(index) {
      if (this.draggedIndex !== null) {
        this.move(this.draggedIndex, index);
      }
      this.dragEnd();
    },
    move(from, to) {
      if (from === to || to < 0 || to >= this.items.length) {
        return;
      }
      const items = this.items.slice();
      items.splice(to, 0, items.splice(from, 1)[0]);
      // The moved item, for a list whose items are not all of one kind
      this.$emit('input', items, this.items[from]);
    },
    remove(index) {
      const items = this.items.slice();
      items.splice(index, 1);
      this.$emit('input', items, this.items[index]);
    },
  },
};
</script>
