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
  <v-app
    v-if="!hiddenByUser"
    v-show="!hideEmptyNewsTemplate"
    class="news-list-view-app hover-reveal-parent hover-swap-trigger position-relative">
    <v-card
      :class="newsListViewClass"
      class="application-body application-layout-style"
      height="100%"
      flat>
      <v-card-text class="pa-0">
        <news-settings v-if="displayHeader" />
        <extension-registry-component
          v-if="selectedViewExtension"
          element-class="news-list-view"
          :component="selectedViewComponent"
          :params="viewComponentParams" />
      </v-card-text>
    </v-card>
    <news-settings-drawer
      v-if="canManageNewsList"
      :saved-header-translations="headerTranslations"
      :language="language"
      :application-id="applicationId" />
    <news-publish-targets-management-drawer v-if="canCreateNewsTarget" />
    <content-list-drawer ref="contentListDrawer" />
  </v-app>
</template>

<script>
export default {
  props: {
    applicationId: {
      type: String,
      default: null,
    },
    headerTranslations: {
      type: Object,
      default: null
    },
    viewTemplate: {
      type: String,
      default: null,
    },
    newsTarget: {
      type: Array,
      default: null,
    },
    headerTitle: {
      type: String,
      default: null,
    },
    limit: {
      type: String,
      default: null,
    },
    showHeader: {
      type: Boolean,
      default: false,
    },
    showSeeAll: {
      type: Boolean,
      default: false,
    },
    showArticleTitle: {
      type: Boolean,
      default: false,
    },
    showArticleSummary: {
      type: Boolean,
      default: false,
    },
    showArticleImage: {
      type: Boolean,
      default: false,
    },
    showArticleAuthor: {
      type: Boolean,
      default: false,
    },
    showArticleReactions: {
      type: Boolean,
      default: false,
    },
    showArticleSpace: {
      type: Boolean,
      default: false,
    },
    showArticleDate: {
      type: Boolean,
      default: false,
    },
    seeAllUrl: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    extensionApp: 'NewsList',
    extensionType: 'views',
    newsList: [],
    viewExtensions: {},
    loading: false,
    hasMore: false,
    offset: 0,
    language: eXo?.env?.portal?.language,
    inLayoutEditor: false,
  }),
  computed: {
    displayHeader() {
      return this.viewTemplate &&
            this.selectedViewExtension?.id !== 'NewsEmptyTemplate' &&
            this.viewTemplate !== 'NewsSlider' && 
            this.viewTemplate !== 'NewsAlert' && 
            this.viewTemplate !== 'NewsStories' && 
            (this.viewTemplate !== 'NewsMosaic');
    },
    selectedViewExtension() {
      if (this.viewTemplate) {
        if (this.newsList.length === 0) {
          const sortedViewExtensions = Object.values(this.viewExtensions).sort();
          return sortedViewExtensions[0];
        } else {
          return this.viewExtensions[this.viewTemplate];
        }
      } else if (Object.keys(this.viewExtensions).length && (this.newsList.length > 0 || this.newsTarget)) {
        const sortedViewExtensions = Object.values(this.viewExtensions).sort();
        return sortedViewExtensions[0];
      }
      return Object.values(this.viewExtensions).sort()[0];
    },
    selectedViewComponent() {
      return this.selectedViewExtension && {
        componentName: this.selectedViewExtension.id,
        componentOptions: this.selectedViewExtension,
      };
    },
    isMobile() {
      return this.$vuetify.breakpoint.width < 651;
    },
    viewComponentParams() {
      return {
        viewExtension: this.selectedViewExtension,
        newsTarget: this.newsTarget,
        newsList: this.newsList,
        headerTranslations: this.headerTranslations,
        headerTitle: this.headerTitle,
        limit: this.limit,
        showHeader: this.showHeader,
        showSeeAll: this.showSeeAll,
        showArticleTitle: this.showArticleTitle,
        showArticleSummary: this.showArticleSummary,
        showArticleImage: this.showArticleImage,
        showArticleAuthor: this.showArticleAuthor,
        showArticleSpace: this.showArticleSpace,
        showArticleReactions: this.showArticleReactions,
        showArticleDate: this.showArticleDate,
        seeAllUrl: this.seeAllUrl,
        hasMore: this.hasMore,
        loading: this.loading,
        selectedOption: {
          limit: this.limit,
          showHeader: this.showHeader,
          showSeeAll: this.showSeeAll,
          showArticleTitle: this.showArticleTitle,
          showArticleSummary: this.showArticleSummary,
          showArticleAuthor: this.showArticleAuthor,
          showArticleSpace: this.showArticleSpace,
          showArticleDate: this.showArticleDate,
          showArticleReactions: this.showArticleReactions,
          showArticleImage: this.showArticleImage,
          seeAllUrl: this.seeAllUrl,
        },
      };
    },
    // The current user hid the application, which the page layout editor still
    // displays
    hiddenByUser() {
      return this.$root.allowHide && this.$root.hidden && !this.inLayoutEditor;
    },
    hideEmptyNewsTemplate() {
      return this.selectedViewExtension?.id === 'NewsEmptyTemplate' && !this.canManageNewsList && !this.canAddArticle;
    },
    newsListViewClass() {
      let newsListViewClass = 'list-view-card';
      const displayPadding = this.viewTemplate && !['NewsStories', 'NewsSlider', 'NewsAlert', 'NewsMosaic'].includes(this.viewTemplate) || this.selectedViewExtension?.id === 'NewsEmptyTemplate';
      const backgroundTransparent = this.viewTemplate === 'NewsStories' && this.selectedViewExtension?.id !== 'NewsEmptyTemplate';
      if (displayPadding) {
        newsListViewClass = `${newsListViewClass} border-box-sizing px-4 py-5`;
      }
      if (backgroundTransparent) {
        newsListViewClass = `${newsListViewClass} background-transparent`;
      }
      if (this.viewTemplate !== 'NewsList') {
        newsListViewClass = `${newsListViewClass} overflow-hidden`;
      } else {
        newsListViewClass = `${newsListViewClass} specific-scrollbar`;
      }
      return newsListViewClass;
    },
    canManageNewsList() {
      return this.$root.canManageNewsList;
    },
    canCreateNews() {
      return this.$root.canCreateNews;
    },
    canAddArticle() {
      return this.canCreateNews && this.articlesSourceOption !== 'target';
    },
    canCreateNewsTarget() {
      return this.$root.canCreateNewsTarget;
    },
    articlesSourceOption() {
      return this.$root.articlesSourceOption;
    },
    selectedArticleIds() {
      return this.$root.selectedArticleIds.split(',');
    }
  },
  watch: {
    viewExtensions() {
      this.$root.viewExtensions = this.viewExtensions;
    },
    hiddenByUser() {
      this.$root.$updateApplicationVisibility(!this.hiddenByUser);
    },
  },
  created() {
    this.$root.$on('saved-news-settings', this.handleSaveSettingsEvent);
    this.$root.$on('open-content-list-drawer', this.openContentListDrawer);
    this.initFromRoot();
    this.retrieveNewsList().finally(() => this.$root.$applicationLoaded());
    document.addEventListener(`component-${this.extensionApp}-${this.extensionType}-updated`, this.refreshViewExtensions);
    this.refreshViewExtensions();
  },
  mounted() {
    const element = this.$el?.closest ? this.$el : this.$el?.parentElement;
    this.inLayoutEditor = !!element?.closest?.('.layout-application[data-storage-id]');
    if (this.hiddenByUser) {
      this.$root.$updateApplicationVisibility(false);
    }
  },
  beforeDestroy() {
    document.removeEventListener(`component-${this.extensionApp}-${this.extensionType}-updated`, this.refreshViewExtensions);
    this.$root.$off('saved-news-settings', this.handleSaveSettingsEvent);
    this.$root.$off('open-content-list-drawer', this.openContentListDrawer);
  },
  methods: {
    openContentListDrawer(categoryId) {
      this.$refs.contentListDrawer.open(categoryId);
    },
    async retrieveNewsList() {
      this.loading = true;
      let newsList = [];
      switch (this.articlesSourceOption) {
      case 'posted':
        newsList = await this.$newsListService.getPostedNews(this.offset, this.limit, true);
        this.newsList = newsList?.news?.filter(news => !!news) || [];
        break;
      case 'target':
        if (this.newsTarget?.trim()) {
          newsList = await this.$newsListService.getNewsListByTarget(this.newsTarget, this.offset, this.limit, true);
          this.newsList = newsList?.news?.filter(news => !!news) || [];
        } else {
          this.newsList = [];
        }
        break;
      case 'selectedList':
        newsList = await this.$newsListService.getSelectedNewsList(this.selectedArticleIds, this.language);
        newsList.sort((a, b) => {
          return this.selectedArticleIds.indexOf(a.id) - this.selectedArticleIds.indexOf(b.id);
        });
        this.newsList = newsList || [];
        this.$root.newsList = this.newsList;
      }
      this.hasMore = this.newsList.length > this.limit;
      this.loading = false;
    },
    refreshViewExtensions() {
      const extensions = extensionRegistry.loadComponents(this.extensionApp)
        .filter(component => component.componentName === this.extensionType)
        .map(component => component.componentOptions);
      extensions.forEach(extension => {
        if (extension.id && (!this.viewExtensions[extension.id] || this.viewExtensions[extension.id] !== extension)) {
          this.$set(this.viewExtensions, extension.id, extension);
        }
      });
    },
    initFromRoot() {
      this.seeAllUrl = this.$root.seeAllUrl;
      this.showSeeAll = this.$root.showSeeAll;
      this.showHeader = this.$root.showHeader;
      this.newsTarget = this.$root.newsTarget;
      this.limit = this.$root.limit;
    },
    async handleSaveSettingsEvent(newlySelectedArticleIds) {
      this.initFromRoot();
      await this.retrieveNewsList();
      const newlySelectedArticles = this.newsList.filter(article => newlySelectedArticleIds?.includes(article.id)) || [];
      this.sendSelectStatistics(newlySelectedArticles);
    },
    sendSelectStatistics(newlySelectedArticles) {
      if (newlySelectedArticles?.length) {
        newlySelectedArticles.forEach((article) => {
          document.dispatchEvent(new CustomEvent('exo-statistic-message', {
            detail: {
              module: 'Content',
              userId: eXo.env.portal.userIdentityId,
              userName: eXo.env.portal.userName,
              operation: 'Select content',
              parameters: {
                contentTitle: article?.title,
                contentType: 'News',
              },
              spaceId: article?.spaceId,
              timestamp: Date.now()
            }
          }));
        });
      }
    },
  },
};
</script>
