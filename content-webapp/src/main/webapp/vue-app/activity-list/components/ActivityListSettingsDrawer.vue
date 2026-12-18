<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2026 Meeds Association contact@meeds.io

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
    :id="`activityListSettingsDrawer${$root.applicationId}`"
    ref="drawer"
    v-model="drawer"
    :loading="saving"
    allow-expand
    right>
    <template #title>
      {{ $t('activityList.settings.title') }}
    </template>
    <template v-if="drawer && form" #content>
      <div class="pa-5">
        <activity-list-display-settings v-model="form" />
        <activity-list-content-settings
          v-model="form"
          :targets="targets" />
      </div>
    </template>
    <template #footer>
      <div class="d-flex">
        <v-btn
          :id="`activityListCancelButton${$root.applicationId}`"
          :disabled="saving"
          class="btn ms-auto me-2"
          @click="close">
          {{ $t('activityList.settings.cancel') }}
        </v-btn>
        <v-btn
          :id="`activityListSaveButton${$root.applicationId}`"
          :disabled="!valid"
          :loading="saving"
          class="btn btn-primary"
          elevation="0"
          @click="save">
          {{ $t('activityList.settings.save') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
import {isUrl} from '../js/ActivityListUrl.js';

// A save the server refuses still answers 200 (portal turns the portlet's
// refusal into a message on the page): every refusal a user can reach is
// checked here first, as the server checks it
export default {
  data: () => ({
    drawer: false,
    saving: false,
    form: null,
    targets: [],
  }),
  computed: {
    valid() {
      const form = this.form;
      if (!form) {
        return false;
      }
      if ((form.titleEnabled && (form.title || '').length > 100) || (form.seeAllEnabled && !isUrl(form.seeAllUrl))) {
        return false;
      }
      if (form.type === 'SELECTED') {
        // Sources, categories and the chosen period's days are neither used
        // nor sent for selected activities, and the period they ignore is
        // one of the radio group's values
        return form.selections.length <= 20;
      }
      const included = form.includeEnabled ? form.includeCategories.map(category => category.id) : [];
      const excluded = form.excludeEnabled ? form.excludeCategories.map(category => category.id) : [];
      return form.sources.length <= 50
        && included.length <= 50
        && excluded.length <= 50
        && !included.some(id => excluded.includes(id))
        && (form.period !== 'CUSTOM' || (!!form.periodFrom && !!form.periodTo && form.periodFrom <= form.periodTo));
    },
  },
  methods: {
    async open() {
      this.form = null;
      this.$refs.drawer.open();
      this.targets = (await this.$activityListService.getTargets(this.$root.administrator).catch(() => []))
        .map(target => ({name: target.name, label: target?.properties?.label || target.name}));
      this.form = await this.toForm(this.$root.settings || {});
    },
    close() {
      this.$refs.drawer.close();
    },
    async toForm(settings) {
      const split = value => (value || '').split(',').filter(item => !!item);
      const spaces = await Promise.all(split(settings.spaceIds).map(id => this.$spaceService.getSpaceById(id)
        .then(space => ({type: 'space', id, label: space?.displayName || id}))
        .catch(() => ({type: 'space', id, label: id}))));
      // Each target name is URL-encoded in the preference
      const targets = split(settings.targetNames).map(encoded => decodeURIComponent(encoded.replace(/\+/g, ' '))).map(name => ({
        type: 'target',
        id: name,
        label: this.targets.find(target => target.name === name)?.label || name,
      }));
      const toCategories = value => Promise.all(split(value).map(id => this.$categoryService.getCategory(id)
        .catch(() => ({id: Number(id), name: id}))));
      const includeCategories = await toCategories(settings.includeCategoryIds);
      const excludeCategories = await toCategories(settings.excludeCategoryIds);
      const selections = await Promise.all(split(settings.selectedItems).map(item => {
        const [objectType, objectId] = item.split(':');
        return this.$activityListService.getContentLink(objectType, objectId)
          .then(link => ({objectType, objectId, title: link?.title || objectId}))
          .catch(() => ({objectType, objectId, title: objectId}));
      }));
      return {
        type: settings.type || 'ANY_ACTIVITY',
        sources: [...spaces, ...targets],
        includeEnabled: includeCategories.length > 0,
        includeCategories,
        excludeEnabled: excludeCategories.length > 0,
        excludeCategories,
        period: settings.period || 'WEEK',
        periodFrom: settings.periodFrom || null,
        periodTo: settings.periodTo || null,
        selections,
        limit: Number(settings.limit) || 3,
        titleEnabled: !!settings.headerTitle,
        title: settings.headerTitle || '',
        seeAllEnabled: !!settings.seeAllUrl,
        seeAllUrl: settings.seeAllUrl || '',
        showNumbers: settings.showNumbers !== 'false',
      };
    },
    toSettings(form) {
      const selected = form.type === 'SELECTED';
      const ids = (enabled, categories) => (enabled && !selected ? categories.map(category => category.id).join(',') : '');
      return {
        type: form.type,
        spaceIds: selected ? '' : form.sources.filter(source => source.type === 'space').map(source => source.id).join(','),
        targetNames: form.type === 'ARTICLES' ? form.sources.filter(source => source.type === 'target').map(source => encodeURIComponent(source.id)).join(',') : '',
        includeCategoryIds: ids(form.includeEnabled, form.includeCategories),
        excludeCategoryIds: ids(form.excludeEnabled, form.excludeCategories),
        period: form.period,
        periodFrom: !selected && form.period === 'CUSTOM' ? form.periodFrom : '',
        periodTo: !selected && form.period === 'CUSTOM' ? form.periodTo : '',
        selectedItems: selected ? form.selections.map(item => `${item.objectType}:${item.objectId}`).join(',') : '',
        limit: form.limit,
        headerTitle: form.titleEnabled ? (form.title || '').trim() : '',
        showNumbers: form.showNumbers,
        seeAllUrl: form.seeAllEnabled ? (form.seeAllUrl || '').trim() : '',
      };
    },
    save() {
      this.saving = true;
      return this.$activityListService.saveSettings(this.$root.saveSettingsURL, this.toSettings(this.form))
        .then(() => window.location.reload())
        .catch(() => {
          this.saving = false;
          this.$root.$emit('alert-message', this.$t('activityList.settings.saveError'), 'error');
        });
    },
  },
};
</script>
