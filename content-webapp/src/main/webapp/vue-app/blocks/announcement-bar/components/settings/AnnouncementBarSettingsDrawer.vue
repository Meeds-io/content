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
  <exo-drawer
    ref="drawer"
    v-model="drawer"
    :right="!$vuetify.rtl"
    :loading="loading || saving"
    :confirm-close="modified"
    :confirm-close-labels="confirmCloseLabels"
    class="block-announcement-bar-settings-drawer"
    eager
    @closed="reset">
    <template slot="title">
      {{ $t('contentBlock.announcementBar.drawer.title') }}
    </template>
    <template v-if="settings" #content>
      <v-form
        ref="form"
        v-model="valid"
        class="pa-4"
        @submit.prevent="save">
        <div class="text-header mb-2">{{ $t('contentBlock.announcementBar.badge') }}</div>
        <translation-text-field
          id="blockAnnouncementBarBadge"
          v-model="settings.badge"
          :rules="rules.badge"
          :placeholder="$t('contentBlock.announcementBar.badge.placeholder')"
          :maxlength="maxLengths.badge"
          drawer-title="contentBlock.announcementBar.badge.translation"
          class="width-auto flex-grow-1 block-announcement-bar-badge-field"
          no-expand-icon
          back-icon />
        <styling-color-picker
          :value="settings.badgeColor"
          :placeholder="$announcementBarStyle.getBadgeColor({...settings, badgeColor: null})"
          :label="$t('contentBlock.announcementBar.badgeColor')"
          class="mt-4 block-announcement-bar-badge-color"
          resettable
          @input="settings.badgeColor = $event || null" />
        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.announcementBar.message') }}</div>
        <translation-text-field
          id="blockAnnouncementBarMessage"
          v-model="settings.message"
          :rules="rules.message"
          :placeholder="$t('contentBlock.announcementBar.message.placeholder')"
          :maxlength="maxLengths.message"
          drawer-title="contentBlock.announcementBar.message.translation"
          class="width-auto flex-grow-1 block-announcement-bar-message-field"
          no-expand-icon
          back-icon
          required />
        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.announcementBar.linkLabel') }}</div>
        <translation-text-field
          id="blockAnnouncementBarLinkLabel"
          v-model="settings.linkLabel"
          :rules="rules.linkLabel"
          :placeholder="$t('contentBlock.announcementBar.linkLabel.placeholder')"
          :maxlength="maxLengths.linkLabel"
          drawer-title="contentBlock.announcementBar.linkLabel.translation"
          class="width-auto flex-grow-1 block-announcement-bar-link-label-field"
          no-expand-icon
          back-icon />
        <block-link-input
          :url="settings.url"
          :same-tab="settings.sameTab"
          label-key="contentBlock.announcementBar.url"
          placeholder-key="contentBlock.announcementBar.url.placeholder"
          same-tab-key="contentBlock.announcementBar.sameTab"
          class-prefix="block-announcement-bar"
          same-tab-switch
          @update:url="settings.url = $event"
          @update:same-tab="settings.sameTab = $event" />
        <styling-color-picker
          :value="settings.backgroundColor"
          :placeholder="$announcementBarStyle.getBackgroundColor()"
          :label="$t('contentBlock.announcementBar.backgroundColor')"
          class="mt-4 block-announcement-bar-background-color"
          resettable
          @input="settings.backgroundColor = $event || null" />
        <styling-color-picker
          :value="settings.textColor"
          :placeholder="$announcementBarStyle.getTextColor({...settings, textColor: null})"
          :label="$t('contentBlock.announcementBar.textColor')"
          class="mt-4 block-announcement-bar-text-color"
          resettable
          @input="settings.textColor = $event || null" />
        <!-- The region is always there: a screen reader announces what appears inside an existing one -->
        <div role="status">
          <div
            v-if="lowContrast"
            class="error-color text-font-small-size text-start mt-2 block-announcement-bar-contrast-warning">
            {{ $t('contentBlock.warning.lowContrast') }}
          </div>
        </div>
        <block-switch-input
          v-model="settings.closable"
          label-key="contentBlock.announcementBar.closable"
          class-prefix="block-announcement-bar"
          name="closable" />
      </v-form>
    </template>
    <template #footer>
      <div class="d-flex">
        <v-btn
          class="btn ms-auto me-2 block-announcement-bar-cancel"
          @click="close">
          {{ $t('contentBlock.label.cancel') }}
        </v-btn>
        <v-btn
          :disabled="disabled"
          :loading="saving"
          class="btn primary block-announcement-bar-save"
          @click="save">
          {{ $t('contentBlock.label.apply') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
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
    maxLengths: {
      badge: 30,
      message: 200,
      linkLabel: 100,
    },
  }),
  computed: {
    rules() {
      const maxLength = length => v => !v?.length || v.length <= length || this.$t('contentBlock.error.textTooLong');
      return {
        badge: [maxLength(this.maxLengths.badge)],
        message: [v => !!v?.trim()?.length || ' ', maxLength(this.maxLengths.message)],
        linkLabel: [maxLength(this.maxLengths.linkLabel)],
      };
    },
    modified() {
      return !!this.settings && JSON.stringify(this.settings) !== this.originalSettings;
    },
    hasMessage() {
      return !!this.settings?.message?.[this.$root.defaultLanguage]?.trim()?.length;
    },
    disabled() {
      return !this.valid || !this.modified || !this.hasMessage;
    },
    lowContrast() {
      return !!this.settings
        && this.$blockColors.hasLowContrast(this.$announcementBarStyle.getTextColor(this.settings),
          [this.$announcementBarStyle.getBackgroundColor(this.settings)]);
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
  mounted() {
    document.querySelector('#vuetify-apps').appendChild(this.$el);
  },
  methods: {
    open() {
      this.reset();
      this.loading = true;
      this.$refs.drawer.open();
      return this.$blockService.getBlockForEdit(this.$root.name)
        .then(block => {
          this.settings = this.$announcementBarStyle.toEditedSettings(block?.settings, this.$root.defaultLanguage);
          this.originalSettings = JSON.stringify(this.settings);
        })
        .catch(() => {
          this.$root.$emit('alert-message', this.$t('contentBlock.error.loading'), 'error');
          this.close();
        })
        .finally(() => this.loading = false);
    },
    save() {
      if (this.disabled) {
        return;
      }
      this.saving = true;
      return this.$blockService.saveBlock(this.$root.name, this.$announcementBarStyle.toStoredSettings(this.settings))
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
