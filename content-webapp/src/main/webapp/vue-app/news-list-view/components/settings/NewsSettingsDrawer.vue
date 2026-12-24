<!--

    This file is part of the Meeds project (https://meeds.io/).

  Copyright (C) 2020 - 2024 Meeds Association contact@meeds.io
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
    v-if="showDrawer"
    ref="newsSettingsDrawer"
    id="newsSettingsDrawer"
    right
    fixed
    detached
    @closed="close">
    <template #title>
      <div class="flex flex-row">
        <v-btn
          v-if="showAdvancedSettings"
          class="flex flex-column me-1"
          icon
          text>
          <v-icon
            @click="switchSettingsDrawer">
            mdi-keyboard-backspace
          </v-icon>
        </v-btn>
        <div v-else class="flex flex-column">{{ $t('news.list.settings.title') }}</div>
      </div>
    </template>
    <template #content>
      <form ref="form1" class="pa-2 ms-2">
        <div v-if="!showAdvancedSettings" class="d-flex flex-column flex-grow-1">
          <div class="d-flex flex-column">
            <label for="headerName" class="text-header me-1 my-4">
              {{ $t('news.list.settings.header') }}
            </label>
            <translation-text-field
              ref="headerNameInput"
              id="headerName"
              v-model="newsHeader"
              :placeholder="$t('news.list.settings.placeHolderName')"
              drawer-title="news.list.settings.translation.header"
              maxlength="100"
              class="flex"
              no-expand-icon
              back-icon
              autofocus
              required />
          </div>
          <news-source-settings
            :news-targets="newsTargets"
            :news-target="newsTarget"
            :articles-source-option="articlesSourceOption"
            :articles="selectedArticles"
            @update-source-option="updateArticlesSourceOption" />
          <div class="flex-column">
            <label for="viewTemplate" class="text-header my-4">
              {{ $t('news.list.settings.blockDisplay') }}
            </label>
            <v-select
              id="viewTemplate"
              ref="viewTemplateRefs"
              v-model="viewTemplate"
              :items="displayedViewTemplates"
              :menu-props="{ bottom: true, offsetY: true, contentClass: 'application-menu layout-drawer' }"
              item-text="label"
              item-value="name"
              dense
              outlined
              @change="initDefaultValue"
              class="pa-0"
              @blur="blurSelection" />
          </div>
          <div class="d-flex flex-row mt-4 mx-8">
            <v-img
              :src="previewTemplate"
              class="previewTemplate" />
          </div>
        </div>
        <news-advanced-settings
          v-show="showAdvancedSettings"
          :show-article-summary="showArticleSummary"
          :show-see-all="showSeeAll"
          :see-all-url-invalid="seeAllUrlInvalid"
          :limit-invalid="limitInvalid"
          :show-header="showHeader"
          :show-article-author="showArticleAuthor"
          :view-template="viewTemplate"
          :articles-source-option="articlesSourceOption"
          @limit-value="limit = $event"
          @see-all-url="setSeeAllUrl"
          @selected-option="selectedOption" />
      </form>
      <div
        v-if="!showAdvancedSettings"
        class="d-flex align-center justify-space-between px-4">
        <span id="edit-display-settings-label" class="text-body">
          {{ $t('news.list.settings.drawer.editDisplaySettings') }}
        </span>
        <v-btn
          icon
          :aria-labelledby="'edit-display-settings-label'"
          @click="showAdvancedSettings = !showAdvancedSettings">
          <v-icon size="20">
            fa-edit
          </v-icon>
        </v-btn>
      </div>
      <show-hidden-application-dialog ref="showHiddenApplicationDialog" />
    </template>
    <template #footer>
      <div class="d-flex">
        <v-spacer />
        <v-btn
          class="btn me-2"
          @click="close">
          <template>
            {{ $t('news.button.cancel') }}
          </template>
        </v-btn>
        <v-btn
          :disabled="saving || disabled"
          :loading="saving"
          class="btn btn-primary"
          @click="save">
          {{ $t('news.list.settings.drawer.save') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
export default {
  data: () => ({
    showDrawer: false,
    initialized: false,
    initializing: false,
    saving: false,
    viewTemplate: null,
    newsTargets: [],
    viewExtensions: {},
    newsTarget: null,
    limit: 4,
    newsHeader: null,
    showAdvancedSettings: false,
    showHeader: false,
    showSeeAll: false,
    allowHide: false,
    showArticleTitle: false,
    showArticleSummary: false,
    showArticleImage: false,
    showArticleAuthor: false,
    showArticleSpace: false,
    showArticleDate: false,
    showArticleReactions: false,
    showTooltip: false,
    seeAllUrl: '',
    isValidSeeAllUrl: false,
    saveSettingsURL: '',
    translationObjectType: 'newsListView',
    headerTitleFieldName: 'headerNameInput',
    articlesSourceOption: null,
    selectedArticles: []
  }),
  props: {
    language: {
      type: String,
      default: 'en'
    },
    applicationId: {
      type: String,
      default: null,
    },
    savedHeaderTranslations: {
      type: Object,
      default: null
    },
  },
  computed: {
    backgroundColor(){
      return this.newsTargets.length === 0 ? '#E1E8EE': '';
    },
    viewTemplates() {
      if (this.viewExtensions) {
        return Object.keys(this.viewExtensions).map(name => ({
          name,
          label: this.getLabel(`news.list.settings.viewTemplate.${name}`, name),
        }));
      }
      return [];
    },
    displayedViewTemplates() {
      return this.viewTemplates.filter(e=> !e.name.includes('EmptyTemplate'));
    },
    isTargetSourceOption() {
      return this.articlesSourceOption === 'target';
    },
    isSelectedListSourceOption() {
      return this.articlesSourceOption === 'selectedList';
    },
    maxArticlesLimit() {
      if (this.viewTemplate === 'NewsMosaic') {
        return 3;
      } else if (this.viewTemplate === 'NewsLatest') {
        return 4;
      }
      return null;
    },
    limitExceeded() {
      return this.maxArticlesLimit !== null && Number(this.limit) > this.maxArticlesLimit;
    },
    limitInvalid() {
      // the rule the server saves with: blank, or a positive whole number of at most 9 digits
      const limit = String(this.limit ?? '').trim();
      return limit !== '' && (!/^\d{1,9}$/.test(limit) || Number(limit) < 1);
    },
    seeAllUrlInvalid() {
      // the rule the server saves with: a link read as a browser reads it, with no scheme or an http(s) one
      const url = String(this.seeAllUrl ?? '').replace(/[\t\r\n]/g, '');
      let start = 0;
      while (start < url.length && url.charCodeAt(start) <= 0x20) {
        start++;
      }
      const scheme = url.substring(start).match(/^([A-Za-z][A-Za-z0-9+.-]*):/);
      return !!scheme && !['http', 'https'].includes(scheme[1].toLowerCase());
    },
    disabled() {
      return (this.showSeeAll && !this.isValidSeeAllUrl)
          || this.seeAllUrlInvalid
          || (this.isTargetSourceOption && !this.newsTarget)
          || (this.isSelectedListSourceOption && !this.selectedArticles?.length)
          || this.limitExceeded
          || this.limitInvalid;
    },
    previewTemplate() {
      if ( this.viewTemplate === 'NewsLatest') {
        return '/content/images/latestNews.png';
      } else if ( this.viewTemplate === 'NewsSlider') {
        return '/content/images/sliderNews.png';
      } else if ( this.viewTemplate === 'NewsAlert') {
        return '/content/images/alertNews.png';
      } else if ( this.viewTemplate === 'NewsList') {
        return '/content/images/listNews.png';
      } else if ( this.viewTemplate === 'NewsMosaic') {
        return '/content/images/mosaicNews.png';
      } else if ( this.viewTemplate === 'NewsStories') {
        return '/content/images/storiesNews.png';
      } else if ( this.viewTemplate === 'NewsCards') {
        return '/content/images/cardsNews.png';
      } else {
        return '';
      }
    }
  },
  watch: {
    saving() {
      if (this.saving) {
        this.$refs.newsSettingsDrawer.startLoading();
      } else {
        this.$refs.newsSettingsDrawer.endLoading();
      }
    },
    initializing() {
      if (this.initializing) {
        if (this.$refs && this.$refs.newsSettingsDrawer) {
          this.$refs.newsSettingsDrawer.startLoading();
        }
      } else {
        this.$refs.newsSettingsDrawer.endLoading();
      }
    },
    seeAllUrl(){
      this.isValidSeeAllUrl = !!this.seeAllUrl?.length;
    }
  },
  created() {
    this.disabled = true;
    this.$root.$on('news-settings-drawer-open', () => {
      this.showDrawer = true;
      this.init();
      setTimeout(() => this.open(), 100);
    });
    this.$root.$on('new-news-target-created', (target) => {
      const newTarget = {
        name: target.name,
        label: target?.properties?.label && target.properties.label.length > 35 ? target.properties.label.substring(0, 35).concat('...'): target.properties.label,
        toolTipInfo: target?.properties?.label,
        description: target?.properties?.description
      };
      this.newsTargets.push(newTarget);
      this.newsTarget = newTarget.name;
    });
    this.saveSettingsURL = this.$root.canManageNewsList && this.$root.saveSettingsURL || null;
  },
  methods: {
    open() {
      this.reset();
      this.$refs.newsSettingsDrawer.open();
    },
    close() {
      this.$refs.newsSettingsDrawer.close();
      window.setTimeout(() => {
        this.showAdvancedSettings = false;
        this.showDrawer = false;
      }, 200);
      
    },
    reset() {
      this.viewTemplate = this.$root.viewTemplate;
      this.viewExtensions = this.$root.viewExtensions;
      this.newsTarget = this.$root.newsTarget;
      this.articlesSourceOption = this.$root.articlesSourceOption;
      this.selectedArticles = this.$root?.newsList.map(item => {
        return {
          id: item?.id,
          title: item?.title
        };
      });
      this.newsHeader = ((Object.keys(this.savedHeaderTranslations || {})?.length && this.savedHeaderTranslations
                                                       || {[this.$root.defaultLanguage]: this.$root.headerTitle}))
                                                       || this.$root.headerTitle;
      this.limit = this.maxArticlesLimit !== null && Number(this.$root.limit) > this.maxArticlesLimit ? this.maxArticlesLimit : this.$root.limit;
      this.showHeader = this.viewTemplate === 'NewsSlider' || this.viewTemplate === 'NewsMosaic' || this.viewTemplate === 'NewsStories' ? false : this.$root.showHeader;
      this.showSeeAll = this.$root.showSeeAll;
      this.allowHide = !!this.$root.allowHide;
      this.showArticleTitle = this.$root.showArticleTitle;
      this.showArticleImage = this.viewTemplate === 'NewsAlert' ? false : this.$root.showArticleImage;
      this.showArticleSummary = this.viewTemplate === 'NewsAlert' || this.viewTemplate === 'NewsMosaic' || this.viewTemplate === 'NewsStories' ? false : this.$root.showArticleSummary;
      this.showArticleAuthor = this.viewTemplate === 'NewsAlert' ? false : this.$root.showArticleAuthor;
      this.showArticleSpace = this.viewTemplate === 'NewsStories' ? false : this.$root.showArticleSpace;
      this.showArticleDate = this.$root.showArticleDate;
      this.showArticleReactions = this.viewTemplate === 'NewsAlert' ? false : this.$root.showArticleReactions;
      this.seeAllUrl = this.$root.seeAllUrl || '';
    },
    async init() {
      if (!this.initialized) {
        this.initializing = true;
        const newsTargets = await this.$newsTargetingService.getAllowedTargets();
        this.newsTargets = newsTargets.map(newsTarget => ({
          name: newsTarget.name,
          label: newsTarget.properties && newsTarget.properties.label && newsTarget.properties.label.length > 35 ? newsTarget.properties.label.substring(0, 35).concat('...'): newsTarget.properties.label,
          toolTipInfo: newsTarget.properties && newsTarget.properties.label,
          description: newsTarget.properties && newsTarget.properties.description
        }));
        this.initializing = false;
      }
    },
    async save() {
      const showAgain = await this.askShowAgain();
      if (showAgain === null) {
        return;
      }
      this.saving = true;
      const settings = {
        viewTemplate: this.viewTemplate,
        newsTarget: this.newsTarget,
        selectedArticleIds: this.selectedArticles.map(item => item.id),
        articlesSourceOption: this.articlesSourceOption,
        showHeader: this.showHeader,
        showSeeAll: this.showSeeAll,
        allowHide: this.allowHide,
        showArticleTitle: this.showArticleTitle,
        showArticleSummary: this.showArticleSummary,
        showArticleImage: this.showArticleImage,
        showArticleAuthor: this.showArticleAuthor,
        showArticleSpace: this.showArticleSpace,
        showArticleReactions: this.showArticleReactions,
        showArticleDate: this.showArticleDate,
        seeAllUrl: this.seeAllUrl,
        limit: this.limit,
      };
      if (showAgain) {
        settings.showAgain = true;
      }
      this.$newsListService.saveSettings(this.saveSettingsURL , settings)
        .then(() => {
          const selectedArticleIds = this.selectedArticles?.map(item => item.id) || [];
          const newlySelectedArticleIds = selectedArticleIds.filter(id => !this.$root.selectedArticleIds?.includes(id)
          );
          this.saveHeaderTranslations();
          this.$root.viewTemplate = this.viewTemplate;
          this.$root.newsTarget = this.newsTarget;
          this.$root.articlesSourceOption = this.articlesSourceOption;
          this.$root.selectedArticleIds = selectedArticleIds.join(',');
          this.$root.headerTranslations = this.newsHeader;
          this.$root.headerTitle =  this.newsHeader?.[this.language]
              || this.newsHeader?.[this.$root.defaultLanguage];
          this.$root.limit = this.limit;
          this.$root.showHeader = this.showHeader;
          this.$root.showSeeAll = this.showSeeAll;
          if (this.$root.canEditNewsList) {
            // Turned off, the option shows the application again to every user
            this.$root.hidden = this.allowHide && this.$root.hidden;
            this.$root.allowHide = this.allowHide;
            this.$root.hiddenByUsers = this.allowHide && !showAgain && this.$root.hiddenByUsers;
          }
          this.$root.showArticleTitle = this.showArticleTitle;
          this.$root.showArticleSummary = this.showArticleSummary;
          this.$root.showArticleAuthor = this.showArticleAuthor;
          this.$root.showArticleSpace = this.showArticleSpace;
          this.$root.showArticleImage = this.showArticleImage;
          this.$root.showArticleDate = this.showArticleDate;
          this.$root.showArticleReactions = this.showArticleReactions;
          this.$root.seeAllUrl = this.seeAllUrl;
          this.$root.$emit('saved-news-settings', newlySelectedArticleIds);
          this.close();
        })
        .finally(() => {
          this.saving = false;
        });
    },
    /**
     * @returns {Promise<boolean>} whether to show the application again to the
     *          users who hid it, null when the editor cancels the save. Asked
     *          only when the application still allows hiding and some users
     *          hid it: turning the option off already shows it again to them.
     */
    async askShowAgain() {
      if (!this.$root.canEditNewsList || !this.$root.allowHide || !this.allowHide || !this.$root.hiddenByUsers) {
        return false;
      }
      const answer = await this.$refs.showHiddenApplicationDialog.open();
      return answer === 'cancel' ? null : answer === 'yes';
    },
    saveHeaderTranslations() {
      return this.$translationService.saveTranslations(this.translationObjectType, this.applicationId,
        this.headerTitleFieldName, this.newsHeader);
    },
    getLabel(label, defaultLabel) {
      if (label === this.$t(label)) {
        return defaultLabel || label;
      } else {
        return this.$t(label);
      }
    },
    selectedOption(selectedOption, optionValue) {
      switch (selectedOption) {
      case 'showArticleSpace':
        this.showArticleSpace = optionValue;
        break;
      case 'showArticleDate':
        this.showArticleDate = optionValue;
        break;
      case 'showArticleReactions':
        this.showArticleReactions = optionValue;
        break;
      case 'showArticleAuthor':
        this.showArticleAuthor = optionValue;
        break;
      case 'showArticleImage':
        this.showArticleImage = optionValue;
        break;
      case 'showArticleSummary':
        this.showArticleSummary = optionValue;
        break;
      case 'showArticleTitle':
        this.showArticleTitle = optionValue;
        break;
      case 'showSeeAll':
        this.showSeeAll = optionValue;
        break;
      case 'allowHide':
        this.allowHide = optionValue;
        break;
      case 'showHeader':
        this.showHeader = optionValue;
        break;
      case 'seeAllUrl':
        this.seeAllUrl = optionValue;
        break;
      }
    },
    initDefaultValue() {
      this.showHeader = true;
      this.showSeeAll = false;
      this.showArticleTitle = true;
      this.showArticleSummary = true;
      this.showArticleImage = true;
      this.showArticleAuthor = true;
      this.showArticleSpace = true;
      this.showArticleDate = true;
      this.showArticleReactions = true;
      if ( this.viewTemplate === 'NewsLatest' || this.viewTemplate === 'NewsAlert') {
        this.showArticleAuthor = false;
        this.showArticleSummary = false;
        if ( this.viewTemplate === 'NewsAlert') {
          this.showArticleImage = false;
          this.showArticleReactions = false;
        }
      } else if ( this.viewTemplate === 'NewsSlider') {
        this.showHeader = false;
      } else if ( this.viewTemplate === 'NewsMosaic' || this.viewTemplate === 'NewsStories' ) {
        this.showArticleSummary = false;
        this.showHeader = false;
        if ( this.viewTemplate === 'NewsStories') {
          this.showArticleSpace = false;
        }
      }
    },
    blurSelection() {
      if (this.$refs && this.$refs.newsTargetRefs && this.$refs.newsTargetRefs.isFocused) {
        this.$refs.newsTargetRefs.isFocused = false;
        this.$refs.newsTargetRefs.isMenuActive = false;
      } else if (this.$refs && this.$refs.viewTemplateRefs && this.$refs.viewTemplateRefs.isFocused) {
        this.$refs.viewTemplateRefs.isFocused = false;
        this.$refs.viewTemplateRefs.isMenuActive = false;
      }
    },
    switchSettingsDrawer() {
      this.showAdvancedSettings = !this.showAdvancedSettings;
    },
    setSeeAllUrl(newUrl) {
      this.seeAllUrl = newUrl;
    },
    updateArticlesSourceOption(options) {
      this.articlesSourceOption = options?.articlesSourceOption;
      this.newsTarget = options?.newsTarget;
      this.selectedArticles = options?.selectedArticles;
    }
  },
};
</script>
