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
  <div>
    <exo-drawer
      ref="drawer"
      v-model="drawer"
      :right="!$vuetify.rtl"
      :loading="loading || saving"
      :confirm-close="modified"
      :confirm-close-labels="confirmCloseLabels"
      class="block-accordion-settings-drawer"
      eager
      @closed="reset">
      <template slot="title">
        {{ $t('contentBlock.accordion.drawer.title') }}
      </template>
      <template v-if="settings" #content>
        <v-form
          ref="form"
          v-model="valid"
          class="pa-4"
          @submit.prevent="save">
          <div class="text-header mb-2">{{ $t('contentBlock.accordion.items') }}</div>
          <block-accordion-items-input
            :items="settings.items"
            :groups="settings.groups"
            @update:items="settings.items = $event"
            @update:groups="settings.groups = $event"
            @add-item="addItem"
            @edit-item="editItem"
            @add-group="addGroup"
            @edit-group="editGroup" />

          <div class="d-flex align-center mt-4">
            <div class="text-header text-start flex-grow-1">{{ $t('contentBlock.accordion.firstItemOpen') }}</div>
            <v-switch
              ref="firstItemOpen"
              v-model="settings.firstItemOpen"
              :aria-label="$t('contentBlock.accordion.firstItemOpen')"
              class="my-0 ms-auto block-accordion-first-item-open"
              hide-details />
          </div>
          <div class="d-flex align-center mt-4">
            <div class="text-header text-start flex-grow-1">{{ $t('contentBlock.accordion.oneOpenAtATime') }}</div>
            <v-switch
              ref="oneOpenAtATime"
              v-model="settings.oneOpenAtATime"
              :aria-label="$t('contentBlock.accordion.oneOpenAtATime')"
              class="my-0 ms-auto block-accordion-one-open-at-a-time"
              hide-details />
          </div>
          <styling-color-picker
            :value="settings.openItemColor"
            :placeholder="defaultOpenItemColor"
            :label="$t('contentBlock.accordion.openItemColor')"
            class="mt-4 block-accordion-open-item-color"
            resettable
            @input="settings.openItemColor = $event || null" />
          <!-- The region is always there: a screen reader announces what appears inside an existing one -->
          <div role="status">
            <div
              v-if="lowContrast"
              class="error-color text-font-small-size text-start mt-2 block-accordion-contrast-warning">
              {{ $t('contentBlock.warning.lowContrast') }}
            </div>
          </div>
        </v-form>
      </template>
      <template #footer>
        <div class="d-flex">
          <v-btn
            class="btn ms-auto me-2 block-accordion-cancel"
            @click="close">
            {{ $t('contentBlock.label.cancel') }}
          </v-btn>
          <v-btn
            :disabled="disabled"
            :loading="saving"
            class="btn primary block-accordion-save"
            @click="save">
            {{ $t('contentBlock.label.save') }}
          </v-btn>
        </div>
      </template>
    </exo-drawer>
    <block-accordion-item-drawer
      ref="itemDrawer"
      @apply="applyItem" />
    <block-accordion-group-drawer
      ref="groupDrawer"
      @apply="applyGroup" />
  </div>
</template>
<script>
export default {
  data: () => ({
    drawer: false,
    loading: false,
    saving: false,
    valid: false,
    settings: null,
    originalSettings: null,
  }),
  computed: {
    modified() {
      return !!this.settings && JSON.stringify(this.settings) !== this.originalSettings;
    },
    disabled() {
      return !this.valid || !this.modified;
    },
    defaultOpenItemColor() {
      return this.settings && this.$blockColors.getPrimaryColor();
    },
    lowContrast() {
      // An open item's heading shows on its color, in the more readable of a light and a dark text
      const color = this.settings?.openItemColor || this.defaultOpenItemColor;
      return !!color && this.$blockColors.hasLowContrast(this.$blockColors.getReadableTextColor(color), [color]);
    },
    confirmCloseLabels() {
      return {
        title: this.$t('contentBlock.title.confirmClose'),
        message: this.$t('contentBlock.message.confirmClose'),
        ok: this.$t('confirm.yes'),
        cancel: this.$t('confirm.no'),
      };
    },
  },
  watch: {
    'settings.firstItemOpen'() {
      this.syncSwitch('firstItemOpen');
    },
    'settings.oneOpenAtATime'() {
      this.syncSwitch('oneOpenAtATime');
    },
  },
  beforeDestroy() {
    // Each drawer moves itself under the page's applications root: it is removed with this component
    this.$refs.drawer?.$el?.remove();
    this.$refs.itemDrawer?.$el?.remove();
    this.$refs.groupDrawer?.$el?.remove();
  },
  methods: {
    open() {
      this.reset();
      this.loading = true;
      this.$refs.drawer.open();
      return this.$blockService.getBlockForEdit(this.$root.name)
        .then(block => {
          this.settings = this.$accordionStyle.toEditedSettings(block?.settings);
          this.originalSettings = JSON.stringify(this.settings);
        })
        .catch(() => {
          this.$root.$emit('alert-message', this.$t('contentBlock.error.loading'), 'error');
          this.close();
        })
        .finally(() => this.loading = false);
    },
    addItem() {
      this.$refs.itemDrawer.open(null, this.settings.groups, this.usedAnchors(null));
    },
    editItem(item) {
      this.$refs.itemDrawer.open(item, this.settings.groups, this.usedAnchors(item));
    },
    usedAnchors(item) {
      return this.settings.items.filter(other => other !== item && other.anchor).map(other => other.anchor);
    },
    applyItem(item, original) {
      const items = this.settings.items.slice();
      const index = original ? items.indexOf(original) : -1;
      if (index < 0) {
        items.push(item);
      } else {
        items.splice(index, 1, item);
      }
      this.settings.items = this.$accordionStyle.sortItems(items, this.settings.groups);
    },
    addGroup() {
      this.$refs.groupDrawer.open(null);
    },
    editGroup(group) {
      this.$refs.groupDrawer.open(group);
    },
    applyGroup(group, original) {
      const groups = this.settings.groups.slice();
      const index = original ? groups.indexOf(original) : -1;
      if (index < 0) {
        groups.push(group);
      } else {
        groups.splice(index, 1, group);
      }
      this.settings.groups = groups;
    },
    save() {
      if (this.disabled) {
        return;
      }
      this.saving = true;
      return this.$blockService.saveBlock(this.$root.name, this.$accordionStyle.toStoredSettings(this.settings))
        .then(() => {
          this.originalSettings = JSON.stringify(this.settings);
          this.$emit('saved');
          this.$root.$emit('alert-message', this.$t('contentBlock.label.savedSuccessfully'), 'success');
          this.$nextTick().then(() => this.close());
        })
        .catch(e => {
          const key = e?.message?.startsWith?.('contentBlock.error.') && this.$te(e.message) ? e.message : 'contentBlock.error.saving';
          this.$root.$emit('alert-message', this.$t(key), 'error');
        })
        .finally(() => this.saving = false);
    },
    syncSwitch(key) {
      // A screen reader announces the input's native checked, which the browser restores after the switch's click:
      // it is set once the click is over
      window.setTimeout(() => {
        const input = this.$refs[key]?.$el?.querySelector?.('input');
        if (input && this.settings) {
          input.checked = !!this.settings[key];
        }
      });
    },
    close() {
      this.$refs.drawer.close();
    },
    reset() {
      this.settings = null;
      this.originalSettings = null;
    },
  },
};
</script>
