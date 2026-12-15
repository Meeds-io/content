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
    <block-item-list
      :items="rows"
      :item-class="rowClass"
      class="block-accordion-items"
      no-add
      @input="updateRows"
      @edit="edit(rows[$event])">
      <template #default="{item}">
        <span v-if="item.kind === 'group'" class="block-accordion-settings-group-name font-weight-bold">
          {{ $t('contentBlock.accordion.groupLabel', {0: groupLabel(item.value)}) }}
        </span>
        <template v-else>{{ itemLabel(item.value) }}</template>
      </template>
    </block-item-list>
    <div class="d-flex flex-wrap mt-2">
      <block-add-link
        v-if="items.length < $accordionStyle.MAX_ITEMS"
        label-key="contentBlock.accordion.addItem"
        class="block-accordion-add-item me-4"
        @click="$emit('add-item')" />
      <block-add-link
        v-if="groups.length < $accordionStyle.MAX_GROUPS"
        label-key="contentBlock.accordion.addGroup"
        class="block-accordion-add-group"
        @click="$emit('add-group')" />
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
    rows() {
      // One list, in the order the application shows: the items with no group, then each group followed by its items
      const groupIds = this.groups.map(group => group.id);
      // An item added in this session has no id until the block is saved
      const toRow = item => ({id: `item-${item.id || `new-${this.items.indexOf(item)}`}`, kind: 'item', value: item});
      return [
        ...this.items.filter(item => !groupIds.includes(item.group)).map(toRow),
        ...this.groups.flatMap(group => [
          {id: `group-${group.id}`, kind: 'group', value: group},
          ...this.items.filter(item => item.group === group.id).map(toRow),
        ]),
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
    rowClass(row) {
      return row.kind === 'group' ? 'block-accordion-settings-group-row light-grey-background-color' : null;
    },
    edit(row) {
      this.$emit(row.kind === 'group' ? 'edit-group' : 'edit-item', row.value);
    },
    updateRows(rows, changed) {
      if (changed?.kind !== 'group') {
        this.updateItems(rows);
      } else if (rows.includes(changed)) {
        this.moveGroup(changed.value, rows);
      } else {
        this.deleteGroup(changed.value);
      }
    },
    updateItems(rows) {
      // A moved item belongs to the group above it in the list, and to none above the first group
      // The group of an edited item with no group is an empty text
      let groupId = '';
      const items = [];
      rows.forEach(row => {
        if (row.kind === 'group') {
          groupId = row.value.id;
        } else {
          items.push((row.value.group || '') === groupId ? row.value : {...row.value, group: groupId});
        }
      });
      this.$emit('update:items', items);
    },
    moveGroup(group, rows) {
      // A group moves with its items: the place of its row among the other groups' rows is its new position
      let groups = rows.filter(row => row.kind === 'group').map(row => row.value);
      const index = this.groups.indexOf(group);
      if (groups.indexOf(group) === index) {
        // Its row passed no other group's row. Moved by one row, as its arrows do, it takes the place of the
        // next group in that direction; dropped further among its own items, it stays where it is.
        const offset = rows.findIndex(row => row.value === group) - this.rows.findIndex(row => row.value === group);
        const target = index + offset;
        if (Math.abs(offset) !== 1 || target < 0 || target >= groups.length) {
          return;
        }
        groups = this.groups.slice();
        groups.splice(target, 0, groups.splice(index, 1)[0]);
      }
      this.$emit('update:groups', groups);
      this.$emit('update:items', this.$accordionStyle.sortItems(this.items, groups));
    },
    deleteGroup(group) {
      // The items of a deleted group stay, with no group
      this.$emit('update:groups', this.groups.filter(current => current !== group));
      this.$emit('update:items', this.$accordionStyle.sortItems(
        this.items.map(item => (item.group === group.id ? {...item, group: ''} : item)),
        this.groups.filter(current => current !== group)));
    },
  },
};
</script>
