<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2020 - 2023 Meeds Association contact@meeds.io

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
    :allow-expand="!$root.isMobile"
    :loading="loading || saving"
    :confirm-close="modified"
    :confirm-close-labels="confirmCloseLabels"
    class="linkSettingDrawer"
    eager
    @opened="stepper = 1"
    @closed="reset"
    @expand-updated="expanded = $event">
    <template slot="title">
      {{ $t('links.drawer.title') }}
    </template>
    <template v-if="settings" #content>
      <v-stepper
        v-model="stepper"
        :class="expanded && 'flex-row' || 'flex-column'"
        class="ma-0 pa-4 d-flex"
        vertical
        flat>
        <div
          :class="{
            'col-6': expanded,
            'flex-grow-1': expanded || stepper === 1,
            'flex-grow-0': !expanded && stepper !== 1,
          }"
          class="flex-shrink-0">
          <v-stepper-step
            :step="1"
            :editable="!expanded"
            width="100%"
            class="ma-0 pa-0 position-relative">
            <div class="d-flex">
              <div class="d-flex align-center flex-grow-1 flex-shrink-1 text-truncate text-header">
                {{ $t('links.label.addLinks') }}
              </div>
              <v-btn
                v-if="(stepper === 1 || expanded) && hasLinks"
                :title="$t('links.label.addLinks')"
                :class="{
                  'r-0': !$vuetify.rtl,
                  'l-0': $vuetify.rtl,
                }"
                class="position-absolute t-0 mt-n1"
                icon
                @click="$root.$emit('links-form-drawer')">
                <v-icon size="20">fa-plus</v-icon>
              </v-btn>
            </div>
          </v-stepper-step>
          <v-slide-y-transition>
            <div v-show="expanded || stepper === 1">
              <div v-if="hasLinks" class="d-flex flex-column mt-8">
                <v-scroll-y-transition
                  v-for="(link, index) in links"
                  :key="`${link.id}-${link.url}-${index}`"
                  hide-on-leave>
                  <div
                    :key="`${link.id}-${link.url}-${index}`"
                    class="mb-2">
                    <links-input
                      :link="link"
                      :first="index === 0"
                      :last="index === (links.length - 1)"
                      @move-top="moveTop(index)"
                      @move-down="moveDown(index)"
                      @edit="edit(link, index)"
                      @remove="remove(index)" />
                  </div>
                </v-scroll-y-transition>
              </div>
              <div v-else class="d-flex flex-grow-1 full-height full-width align-center justify-center">
                <v-btn
                  :title="$t('links.label.addLinksButton')"
                  outlined
                  border
                  class="flex-grow-0 flex-shrink-0 mx-auto my-8 primary"
                  @click="$root.$emit('links-form-drawer')">
                  {{ $t('links.label.add') }}
                </v-btn>
              </div>
            </div>
          </v-slide-y-transition>
        </div>
        <div
          :class="{
            'col-6': expanded,
            'mt-8': !expanded && stepper < 2,
            'mt-4': !expanded && stepper === 2,
          }"
          class="flex-grow-0 flex-shrink-0">
          <v-stepper-step
            :step="2"
            :editable="!expanded && !disabledSecondStep"
            class="ma-0 pa-0 position-relative">
            <div class="d-flex align-center flex-grow-1 flex-shrink-1 text-truncate text-header">
              {{ $t('links.label.configureDisplay') }}
            </div>
          </v-stepper-step>
          <v-slide-y-transition>
            <div v-show="expanded || stepper > 1" class="mt-4">
              <div class="d-flex flex-column">
                <v-form
                  ref="form"
                  autocomplete="off"
                  @submit.prevent.stop="0">
                  <div class="d-flex flex-column">
                    <layout-choice
                      :value="look.layout"
                      :layouts="layouts"
                      class="mb-4"
                      @input="pickLayout" />
                    <links-display-preview
                      :settings="settings"
                      :links="links"
                      class="pa-4 mb-4" />
                    <item-look-options
                      :look="look"
                      :own-colors-label="$t('links.label.linkColors')"
                      :own-colors-hint="$t('links.label.linkColors.hint')"
                      :version="lookVersion"
                      descriptions
                      @update="updateLook" />
                    <setting-group
                      :label="$t('itemLook.group.list')"
                      collapsible>
                      <setting-option
                        :label="$t('links.label.addHeader')"
                        :value="showHeader"
                        class="links-show-header"
                        @input="showHeader = $event" />
                      <translation-text-field
                        v-if="showHeader && settings?.header"
                        ref="linksHeader"
                        id="linksHeader"
                        v-model="header"
                        :rules="rules.header"
                        :placeholder="$t('links.label.headerPlaceHolder')"
                        :maxlength="maxHeaderLength"
                        drawer-title="links.label.headerTranslation"
                        class="width-auto flex-grow-1 mb-4"
                        no-expand-icon
                        back-icon
                        required />
                      <setting-option
                        :label="$t('links.label.addSeeMore')"
                        :value="seeMore"
                        class="links-show-see-all"
                        @input="seeMore = $event" />
                      <v-text-field
                        v-if="seeMore"
                        id="seeMoreInput"
                        name="seeMoreInput"
                        ref="seeMoreInput"
                        v-model="settings.seeMore"
                        :placeholder="$t('links.label.enterUrl')"
                        :rules="rules.seeMore"
                        class="border-box-sizing width-auto pt-0 mb-4"
                        type="text"
                        outlined
                        dense />
                      <section-anchor-suggestions
                        v-if="seeMore"
                        :value="settings.seeMore"
                        @select="settings.seeMore = $event" />
                      <setting-option
                        :label="$t('links.label.allowHide')"
                        :value="settings.allowHide"
                        class="links-allow-hide"
                        @input="settings.allowHide = $event" />
                      <setting-option
                        v-if="look.layout !== 'COLUMN'"
                        :label="$t('itemLook.listInRow')"
                        :value="look.listInRow"
                        class="links-list-in-row"
                        @input="updateLook({listInRow: $event})" />
                    </setting-group>
                  </div>
                </v-form>
              </div>
            </div>
          </v-slide-y-transition>
        </div>
      </v-stepper>

      <links-form-drawer
        @link-add="addLink"
        @link-edit="editLink" />
    </template>
    <template #footer>
      <div class="d-flex align-center">
        <v-btn
          v-if="!expanded && stepper > 1"
          :title="$t('links.label.previous')"
          :disabled="saving"
          class="btn me-2 hidden-xs-only"
          @click="stepper--">
          {{ $t('links.label.previous') }}
        </v-btn>
        <v-btn
          :title="$t('links.label.cancel')"
          class="btn ms-auto me-2"
          @click="close()">
          {{ $t('links.label.cancel') }}
        </v-btn>
        <v-btn
          v-if="!expanded && stepper === 1"
          :disabled="disabledSecondStep"
          :loading="saving"
          class="btn primary"
          @click="stepper++">
          {{ $t('links.label.next') }}
        </v-btn>
        <v-btn
          v-else-if="expanded || stepper > 1"
          :disabled="disabled"
          :loading="saving"
          class="btn primary"
          @click="save()">
          {{ $t('links.label.confirm') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
import {COLUMN_ALIGNMENT, toLook, toSettings, withoutOlderFill} from '../../js/linksLook.js';

export default {
  data: () => ({
    settings: null,
    originalSettings: null,
    links: null,
    loading: false,
    saving: false,
    drawer: false,
    expanded: false,
    stepper: 1,
    showHeader: false,
    seeMore: false,
    valid: false,
    maxHeaderLength: 50,
    settingsHeader: null,
    // The label key a new list's header holds, and the text shown for it
    headerKey: null,
    layouts: ['COLUMN', 'ROW', 'CARDS'],
    // The looks left since the drawer is opened, by layout
    visitedLooks: {},
    lookVersion: 0,
  }),
  computed: {
    look() {
      return toLook(this.settings);
    },
    hasLinks() {
      return this.links?.length;
    },
    hadLinks() {
      return this.originalSettings?.links?.length;
    },
    disabledSecondStep() {
      return !this.hasLinks && !this.hadLinks;
    },
    modified() {
      return this.originalSettings && JSON.stringify(this.originalSettings) !== JSON.stringify(this.settings && {...this.settings, links: this.links} || {});
    },
    disabled() {
      return !this.valid || !this.modified || (this.showHeader && !this.settings?.header?.[this.$root.defaultLanguage]?.length);
    },
    confirmCloseLabels() {
      return {
        title: this.$t('links.title.confirmCloseModification'),
        message: this.$t('links.message.confirmCloseModification'),
        ok: this.$t('confirm.yes'),
        cancel: this.$t('confirm.no'),
      };
    },
    rules() {
      return {
        header: [
          v => !!v?.length || ' ',
          v => (v && v.length <= this.maxHeaderLength) || this.$t('links.input.exceedsMaxLength', {
            0: this.maxHeaderLength,
          }),
        ],
        seeMore: [
          v => !!v?.length || ' ',
          v => {
            try {
              return !!this.$utils.toLinkUrl(v, {
                urls: true,
                email: true,
                phone: true,
                anchors: true,
              })?.length || this.$t('links.input.invalidLink');
            } catch (e) {
              return this.$t('links.input.invalidLink');
            }
          },
        ],
      };
    },
    header: {
      get () {
        return this.settings?.header || '';
      },
      set (value) {
        if (value) {
          this.$set(this.settings, 'header', value);
        } else {
          this.settings.header = null;
        }
      },
    }
  },
  watch: {
    showHeader() {
      if (this.loading) {
        return;
      }
      if (this.showHeader) {
        if (!this.settings.header?.[this.$root.defaultLanguage]) {
          this.settings.header = this.settingsHeader || {};
          if (!this.settingsHeader) {
            this.settings.header[this.$root.defaultLanguage] = '';
          }
          this.settingsHeader = null;
        }
      } else {
        this.settingsHeader = this.settings.header;
        this.settings.header = null;
      }
      this.refreshValidation();
    },
    seeMore() {
      if (!this.seeMore) {
        this.settings.seeMore = null;
      }
      this.refreshValidation();
    },
    settings: {
      deep: true,
      handler() {
        this.refreshValidation();
      },
    },
    expanded() {
      if (this.expanded) {
        this.stepper = 2;
      } else {
        this.stepper = 1;
      }
    },
  },
  created() {
    this.$root.$on('links-settings-drawer', this.open);
  },
  beforeDestroy() {
    this.$root.$off('links-settings-drawer', this.open);
  },
  mounted() {
    document.querySelector('#vuetify-apps').appendChild(this.$el);
  },
  methods: {
    open(openForm) {
      this.reset();
      this.loading = true;
      this.$nextTick().then(() => this.$refs?.drawer?.open?.());
      this.$linkService.getSettings(this.$root.name)
        .then(settings => {
          settings.showIcon = settings.showIcon !== false;
          settings.iconSize = settings.iconSize || (settings.largeIcon ? 48 : 34);
          this.settings = settings;
          this.links = settings?.links || [];
          this.links.forEach(link => {
            if (!link.name?.[this.$root.defaultLanguage]) {
              link.name[this.$root.defaultLanguage] = link.name['en'] || '';
            }
            if (!link.description?.[this.$root.defaultLanguage]) {
              link.description[this.$root.defaultLanguage] = link.description['en'] || '';
            }
          });
          this.showHeader = !!this.settings?.header?.[this.$root.defaultLanguage]?.length;
          if (this.showHeader) {
            const defaultHeaderValue = this.settings.header[this.$root.defaultLanguage];
            if (defaultHeaderValue.includes('.') && this.$te(defaultHeaderValue)) {
              this.settings.header[this.$root.defaultLanguage] = this.$t(defaultHeaderValue);
              this.headerKey = {key: defaultHeaderValue, text: this.settings.header[this.$root.defaultLanguage]};
            }
          }
          this.seeMore = !!this.settings?.seeMore?.length;
          if (!this.showHeader) {
            this.settings.header = null;
          }
          this.originalSettings = settings && JSON.parse(JSON.stringify({...settings, links: this.links}));
        })
        .finally(() => {
          this.loading = false;
          if (openForm) {
            window.setTimeout(() => {
              this.$nextTick().then(() => {
                this.$root.$emit('links-form-drawer');
              });
            }, 200);
          }
        });
    },
    reset() {
      this.settings = null;
      this.visitedLooks = {};
      this.lookVersion++;
      this.originalSettings = null;
      this.headerKey = null;
      this.links = null;
      this.loading = false;
      this.saving = false;
      this.valid = false;
    },
    close() {
      this.originalSettings = null;
      return this.$nextTick().then(() => this.$refs.drawer.close());
    },
    updateLook(values) {
      this.settings = {...this.settings, ...toSettings(values)};
    },
    pickLayout(layout) {
      const look = this.look;
      const picked = withoutOlderFill(this.$itemLook.pickLayout(look, layout, this.visitedLooks));
      this.updateLook(layout === 'COLUMN' ? {...picked, ...COLUMN_ALIGNMENT} : picked);
      this.visitedLooks[look.layout] = look;
      this.lookVersion++;
    },
    refreshValidation() {
      this.$nextTick().then(() => {
        if (this.$refs.form) {
          this.valid = this.$refs.form.validate();
          if (!this.modified) {
            this.$refs.form.resetValidation();
          }
        }
      });
    },
    save() {
      this.saving = true;
      const settings = {
        ...this.settings
      };
      // An unchanged header sends its key back, so that each viewer keeps reading it in their language
      if (this.headerKey && settings.header?.[this.$root.defaultLanguage] === this.headerKey.text) {
        settings.header = {...settings.header, [this.$root.defaultLanguage]: this.headerKey.key};
      }
      this.links.forEach((link, index) => link.order = index);
      settings.links = this.links && JSON.parse(JSON.stringify(this.links)) || [];
      settings.links.forEach(l => delete l.iconSrc);
      this.$linkService.saveSettings(settings)
        .then(() => {
          this.$root.$emit('links-refresh');
          this.close();
          this.$root.$emit('alert-message', this.$t('links.label.savedSuccessfully'), 'success');
        })
        .catch(error => {
          const message = error?.message && this.$te(error.message) ? error.message : 'links.label.errorSaving';
          this.$root.$emit('alert-message', this.$t(message), 'error');
        })
        .finally(() => this.saving = false);
    },
    moveTop(index) {
      const links = this.links.slice();
      const linkTmp = links[index - 1];
      links[index - 1] = links[index];
      links[index] = linkTmp;
      this.links = links;
    },
    moveDown(index) {
      const links = this.links.slice();
      const linkTmp = links[index + 1];
      links[index + 1] = links[index];
      links[index] = linkTmp;
      this.links = links;
    },
    edit(link, index) {
      this.$root.$emit('links-form-drawer', link, true, index);
    },
    remove(index) {
      this.links.splice(index, 1);
    },
    addLink(link) {
      this.links.push(link);
    },
    editLink(link, index) {
      this.links.splice(index, 1, link);
      this.links = this.links.slice();
    },
  },
};
</script>
