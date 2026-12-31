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
      class="block-tabs-settings-drawer"
      allow-expand
      eager
      @closed="reset">
      <template slot="title">
        {{ $t('contentBlock.tabs.drawer.title') }}
      </template>
      <template v-if="settings" #content>
        <v-form
          ref="form"
          v-model="valid"
          class="pa-4"
          @submit.prevent="save">
          <div class="text-header mb-2">{{ $t('contentBlock.tabs.tabs') }}</div>
          <block-item-list
            :items="settings.tabs"
            :max="$tabsStyle.MAX_TABS"
            add-label-key="contentBlock.tabs.addTab"
            class="block-tabs-list-input"
            @input="settings.tabs = $event"
            @edit="editTab"
            @add="addTab">
            <template #default="{item}">
              {{ tabLabel(item) }}
            </template>
          </block-item-list>

          <block-choice-input
            v-model="settings.tabPosition"
            :choices="$tabsStyle.TAB_POSITIONS"
            label-key="contentBlock.tabs.tabPosition"
            class-prefix="block-tabs"
            name="tabPosition" />

          <div class="d-flex align-center mt-4">
            <div class="text-header text-start flex-grow-1">{{ $t('contentBlock.tabs.mediaFrame') }}</div>
            <v-btn
              :title="$t('contentBlock.tabs.mediaFrame.edit')"
              :aria-label="$t('contentBlock.tabs.mediaFrame.edit')"
              class="block-tabs-edit-frame"
              icon
              small
              @click="editFrame">
              <v-icon size="16" class="icon-default-color">fas fa-edit</v-icon>
            </v-btn>
          </div>

          <div class="d-flex align-center mt-4">
            <div class="text-header text-start flex-grow-1">{{ $t('contentBlock.tabs.autoplay') }}</div>
            <v-switch
              ref="autoplay"
              v-model="settings.autoplay"
              :aria-label="$t('contentBlock.tabs.autoplay')"
              class="my-0 ms-auto block-tabs-autoplay"
              hide-details />
          </div>
          <div class="text-header mt-4 mb-2">{{ $t('contentBlock.tabs.timePerTab') }}</div>
          <v-select
            v-model="settings.timePerTab"
            :items="timesPerTab"
            :aria-label="$t('contentBlock.tabs.timePerTab')"
            class="pt-0 mt-0 block-tabs-time-per-tab"
            item-text="label"
            item-value="value"
            hide-details
            outlined
            dense />
          <div class="d-flex align-center mt-4">
            <div class="text-header text-start flex-grow-1">{{ $t('contentBlock.tabs.showProgress') }}</div>
            <v-switch
              ref="showProgress"
              v-model="settings.showProgress"
              :aria-label="$t('contentBlock.tabs.showProgress')"
              class="my-0 ms-auto block-tabs-show-progress"
              hide-details />
          </div>
          <div class="caption text-sub-title mt-4 block-tabs-autoplay-help">{{ $t('contentBlock.tabs.autoplay.rotationHelp') }}</div>
          <div class="caption text-sub-title mt-4 block-tabs-anchors-help">{{ $t('contentBlock.tabs.anchors.help') }}</div>
        </v-form>
      </template>
      <template #footer>
        <div class="d-flex">
          <v-btn
            class="btn ms-auto me-2 block-tabs-cancel"
            @click="close">
            {{ $t('contentBlock.label.cancel') }}
          </v-btn>
          <v-btn
            :disabled="disabled"
            :loading="saving"
            class="btn primary block-tabs-save"
            @click="save">
            {{ $t('contentBlock.label.apply') }}
          </v-btn>
        </div>
      </template>
    </exo-drawer>
    <block-tabs-item-drawer
      ref="itemDrawer"
      :upload-previews="uploadPreviews"
      :frame-color="settings && settings.frame && settings.frame.frameColor"
      @apply="applyTab" />
    <image-frame-drawer
      ref="frameDrawer"
      :accent-color="$tabsStyle.getActiveColor(framedTab)"
      use-frame-color
      @apply="settings.frame = $event" />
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
    // Previews of the images uploaded and not saved yet, by upload id
    uploadPreviews: {},
  }),
  computed: {
    modified() {
      return !!this.settings && JSON.stringify(this.settings) !== this.originalSettings;
    },
    // The tab whose image the frame is previewed around
    framedTab() {
      return this.settings?.tabs.find(tab => tab.media === 'image' && (tab.image?.fileId || tab.image?.uploadId));
    },
    disabled() {
      return !this.valid || !this.modified;
    },
    timesPerTab() {
      return this.$tabsStyle.TIMES_PER_TAB.map(value => ({value, label: this.$t(`contentBlock.tabs.timePerTab.${value}`)}));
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
    'settings.autoplay'() {
      this.syncSwitch('autoplay');
    },
    'settings.showProgress'() {
      this.syncSwitch('showProgress');
    },
  },
  beforeDestroy() {
    // Each drawer moves itself under the page's applications root: it is removed with this component
    this.$refs.drawer?.$el?.remove();
    this.$refs.itemDrawer?.$el?.remove();
    this.$refs.frameDrawer?.$el?.remove();
  },
  methods: {
    open() {
      this.reset();
      this.loading = true;
      this.$refs.drawer.open();
      return this.$blockService.getBlockForEdit(this.$root.name)
        .then(block => {
          this.settings = this.$tabsStyle.toEditedSettings(block?.settings);
          this.originalSettings = JSON.stringify(this.settings);
        })
        .catch(() => {
          this.$root.$emit('alert-message', this.$t('contentBlock.error.loading'), 'error');
          this.close();
        })
        .finally(() => this.loading = false);
    },
    tabLabel(tab) {
      return this.$tabsStyle.getText(tab.name, this.$root.language, this.$root.defaultLanguage)
        || this.$t('contentBlock.tabs.untitledTab');
    },
    addTab() {
      this.$refs.itemDrawer.open(null, this.$root.name, this.usedAnchors(null));
    },
    editTab(index) {
      const tab = this.settings.tabs[index];
      this.$refs.itemDrawer.open(tab, this.$root.name, this.usedAnchors(tab));
    },
    editFrame() {
      const tab = this.framedTab;
      const preview = tab && (tab.image.uploadId
        ? this.uploadPreviews[tab.image.uploadId]
        : this.$tabsStyle.getImageUrl(this.$root.name, tab.image.fileId));
      const format = this.$tabsStyle.isDeviceImage(tab) ? tab.format : null;
      this.$refs.frameDrawer.open(this.settings.frame, preview, format, this.$tabsStyle.getOrientation(tab));
    },
    usedAnchors(tab) {
      return this.settings.tabs.filter(other => other !== tab && other.anchor).map(other => other.anchor);
    },
    applyTab(tab, original) {
      const tabs = this.settings.tabs.slice();
      const index = original ? tabs.indexOf(original) : -1;
      if (index < 0) {
        tabs.push(tab);
      } else {
        tabs.splice(index, 1, tab);
      }
      this.settings.tabs = tabs;
    },
    save() {
      if (this.disabled) {
        return;
      }
      this.saving = true;
      return this.$blockService.saveBlock(this.$root.name, this.$tabsStyle.toStoredSettings(this.settings))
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
