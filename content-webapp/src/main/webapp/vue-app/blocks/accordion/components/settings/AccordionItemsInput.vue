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
  <div class="block-accordion-items-input">
    <div
      v-for="(section, sectionIndex) in sections"
      :key="section.id"
      :class="section.group && 'block-accordion-settings-group'"
      class="block-accordion-settings-section">
      <div
        v-if="section.group"
        class="block-accordion-settings-group-row d-flex align-center py-1">
        <span class="block-accordion-settings-group-name flex-grow-1 text-truncate font-weight-bold">
          {{ groupLabel(section.group) }}
        </span>
        <v-btn
          :disabled="sectionIndex === 1"
          :title="$t('contentBlock.list.moveUp')"
          :aria-label="$t('contentBlock.list.moveUp')"
          class="block-accordion-settings-group-up"
          icon
          small
          @click="moveGroup(section.group, -1)">
          <v-icon size="14">fa-arrow-up</v-icon>
        </v-btn>
        <v-btn
          :disabled="sectionIndex === sections.length - 1"
          :title="$t('contentBlock.list.moveDown')"
          :aria-label="$t('contentBlock.list.moveDown')"
          class="block-accordion-settings-group-down"
          icon
          small
          @click="moveGroup(section.group, 1)">
          <v-icon size="14">fa-arrow-down</v-icon>
        </v-btn>
        <v-btn
          :title="$t('contentBlock.list.edit')"
          :aria-label="$t('contentBlock.list.edit')"
          class="block-accordion-settings-group-edit"
          icon
          small
          @click="$emit('edit-group', section.group)">
          <v-icon class="icon-default-color" size="14">fa-edit</v-icon>
        </v-btn>
        <v-btn
          :title="$t('contentBlock.list.delete')"
          :aria-label="$t('contentBlock.list.delete')"
          class="block-accordion-settings-group-delete"
          icon
          small
          @click="deleteGroup(section.group)">
          <v-icon class="error-color" size="14">fa-trash-alt</v-icon>
        </v-btn>
      </div>
      <block-item-list
        :items="section.items"
        :class="section.group && 'ms-4'"
        class="block-accordion-items"
        no-add
        @input="updateSection(section, $event)"
        @edit="$emit('edit-item', section.items[$event])">
        <template #default="{item}">
          {{ itemLabel(item) }}
        </template>
      </block-item-list>
    </div>
    <div class="d-flex flex-wrap mt-2">
      <v-btn
        v-if="items.length < $accordionStyle.MAX_ITEMS"
        class="btn block-accordion-add-item me-2"
        text
        @click="$emit('add-item')">
        <v-icon size="14" class="me-2">fa-plus</v-icon>
        {{ $t('contentBlock.accordion.addItem') }}
      </v-btn>
      <v-btn
        v-if="groups.length < $accordionStyle.MAX_GROUPS"
        class="btn block-accordion-add-group"
        text
        @click="$emit('add-group')">
        <v-icon size="14" class="me-2">fa-plus</v-icon>
        {{ $t('contentBlock.accordion.addGroup') }}
      </v-btn>
    </div>
  </div>
</template>
<script>
export default {
  props: {
    items: {
      type: Array,
      default: () => [],
    },
    groups: {
      type: Array,
      default: () => [],
    },
  },
  computed: {
    sections() {
      // The items with no group, then each group with its items: the order the application shows them in. The
      // first section, with no group, is always there: a group's up button is disabled at index 1.
      const groupIds = this.groups.map(group => group.id);
      return [
        {id: 'ungrouped', group: null, items: this.items.filter(item => !groupIds.includes(item.group))},
        ...this.groups.map(group => ({
          id: group.id,
          group,
          items: this.items.filter(item => item.group === group.id),
        })),
      ];
    },
  },
  methods: {
    itemLabel(item) {
      return this.$accordionStyle.getText(item.heading, this.$root.language, this.$root.defaultLanguage)
        || this.$t('contentBlock.accordion.untitledItem');
    },
    groupLabel(group) {
      return this.$accordionStyle.getText(group.name, this.$root.language, this.$root.defaultLanguage)
        || this.$t('contentBlock.accordion.untitledGroup');
    },
    updateSection(section, items) {
      // A section's list reorders or deletes its own items
      this.$emit('update:items', this.sections.flatMap(current => (current.id === section.id ? items : current.items)));
    },
    moveGroup(group, offset) {
      const groups = this.groups.slice();
      const index = groups.indexOf(group);
      const target = index + offset;
      if (index < 0 || target < 0 || target >= groups.length) {
        return;
      }
      groups.splice(target, 0, groups.splice(index, 1)[0]);
      this.$emit('update:groups', groups);
      this.$emit('update:items', this.$accordionStyle.sortItems(this.items, groups));
    },
    deleteGroup(group) {
      // The items of a deleted group stay, with no group
      const groups = this.groups.filter(current => current.id !== group.id);
      this.$emit('update:groups', groups);
      this.$emit('update:items', this.items.map(item => (item.group === group.id ? {...item, group: null} : item)));
    },
  },
};
</script>
