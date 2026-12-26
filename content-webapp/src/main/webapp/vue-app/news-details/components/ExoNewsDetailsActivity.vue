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
  <exo-news-details
    v-if="news"
    :news="news"
    :key="`activity_${news.id}${news.lang && '_' + news.lang || ''}`"
    :news-id="newsId || sharedNewsId"
    :activity-id="activityId"
    :activity="activity"
    :show-edit-button="showEditButton"
    :show-publish-button="showPublishButton"
    :show-delete-button="showDeleteButton"
    :show-copy-link-button="true"
    :show-refer-button="showReferButton"
    :translations="translations"
    :selected-translation="selectedTranslation" />
</template>

<script>

export default {
  props: {
    activity: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    news: null,
    selectedTranslation: {value: eXo.env.portal.language},
    translations: [],
    languages: [],
    originalVersion: null,
    previousSelectedTranslation: null,
    switchTranslation: false,
  }),
  computed: {
    activityId() {
      return this.activity && this.activity.id;
    },
    sharedActivity() {
      return this.activity && this.activity.originalActivity;
    },
    sharedTemplateParams() {
      return this.sharedActivity && this.sharedActivity.templateParams;
    },
    templateParams() {
      return this.activity && this.activity.templateParams;
    },
    newsId() {
      return this.templateParams && this.templateParams.newsId;
    },
    sharedNewsId() {
      return this.sharedTemplateParams && this.sharedTemplateParams.newsId;
    },
    showDeleteButton() {
      return this.news?.canDelete;
    },
    showEditButton() {
      return this.news?.canEdit;
    },
    showReferButton() {
      return this.news?.canRefer;
    },
    showPublishButton() {
      return this.news?.canPublish || this.news?.canSchedule;
    },
  },
  created() {
    this.getAvailableLanguages();
    const url = new URL(window.location.href);
    const params = new URLSearchParams(url.search);
    if (params.has('lang')) {
      this.selectedTranslation.value = params.get('lang');
    }
    this.originalVersion = { value: '', text: this.$root.$t('article.label.translation.originalVersion') };
    this.$root.$on('change-article-translation', this.handleChangeArticleTranslation);
    this.markAsRead();
    this.$root.$on('update-content-selected-translation', this.handleUpdateContentSelectedTranslation);
    window.addEventListener('popstate', this.handleUrlUpdate);
  },
  beforeDestroy() {
    this.$root.$off('change-article-translation', this.handleChangeArticleTranslation);
    this.$root.$off('update-content-selected-translation', this.handleUpdateContentSelectedTranslation);
    window.removeEventListener('popstate', this.handleUrlUpdate);
  },
  methods: {
    handleChangeArticleTranslation(lang) {
      this.previousSelectedTranslation = this.selectedTranslation.value;
      this.changeTranslation(lang);
    },
    handleUpdateContentSelectedTranslation(translation) {
      this.updateSelectedTranslation(translation);
      this.previousSelectedTranslation = translation.value;
    },
    handleUrlUpdate() {
      const url = new URL(window.location.href);
      const params = new URLSearchParams(url.search);
      const langParam = params?.get('lang');
      const targetLang = this.languages.find(lang => lang.value === langParam);
      if (targetLang) {
        this.selectedTranslation = targetLang;
      } else {
        this.selectedTranslation = this.originalVersion;
      }
      this.retrieveNews();
    },
    getAvailableLanguages() {
      return this.$newsServices.getAvailableLanguages().then(data => {
        this.languages = data || [];
      });
    },
    retrieveNews() {
      if (this.activity.news) {
        this.activityId = this.activity.news.activityId;
        const newsId = this.activity.news.id;
        // the news a post carries holds no original body: it isn't the article, which is read by its own request
        const isPostCopy = typeof this.activity.news.originalBody !== 'string';
        if (newsId && (this.activity.news.lang !== this.selectedTranslation.value || isPostCopy)) {
          this.getArticleVersionWithLang(newsId, this.selectedTranslation.value);
          this.fetchTranslation(newsId);
        } else {
          this.news = this.activity.news;
          this.fetchTranslation(newsId);
          if (this.news.lang) {
            this.addParamToUrl('lang', this.news.lang);
          } else {
            this.removeParamFromUrl('lang');
            this.selectedTranslation = this.originalVersion;
          }
        }
      } else {
        this.$newsServices.getNewsByActivityId(this.activityId, this.selectedTranslation.value)
          .then(news => {
            if (this.previousSelectedTranslation === 'autoTranslation') {
              // reset the news model after the automatic translation
              this.news = null;
            }
            this.news = news;
            if (this.news.lang) {
              this.addParamToUrl('lang', this.news.lang);
            } else {
              this.removeParamFromUrl('lang');
              this.selectedTranslation = this.originalVersion;
            }
          })
          .catch(() => {
            this.$root.$emit('activity-extension-abort', this.activityId);
          });
      }
    },
    getArticleVersionWithLang(id, lang) {
      if (this.previousSelectedTranslation === 'autoTranslation') {
        // reset the news model after the automatic translation
        this.news = null;
      }
      return this.$newsServices.getNewsById(id, false, 'article', lang).then((resp) => {
        // a refused read resolves without an article
        if (!resp?.id) {
          throw new Error('The article could not be read');
        }
        this.news = resp;
        if (this.news.lang) {
          this.addParamToUrl('lang', this.news.lang);
        } else {
          this.removeParamFromUrl('lang');
          this.selectedTranslation = this.originalVersion;
        }
      }).catch(() => {
        // an article already on the screen stays there
        if (!this.news) {
          this.$root.$emit('activity-extension-abort', this.activityId);
        }
      });
    },
    updateBrowserHistoryState(url) {
      if (this.switchTranslation) {
        history.pushState({}, null, url.toString());
        this.switchTranslation = false;
      }
    },
    addParamToUrl(paramName, paramValue) {
      const url = new URL(window.location.href);
      url.searchParams.set(paramName, paramValue);
      this.updateBrowserHistoryState(url);
    },
    removeParamFromUrl(paramName) {
      const url = new URL(window.location.href);
      url.searchParams.delete(paramName);
      this.updateBrowserHistoryState(url);
    },
    changeTranslation(translation) {
      this.switchTranslation = true;
      this.selectedTranslation = translation;
      this.getArticleVersionWithLang(this.news.id, this.selectedTranslation.value);
      this.$forceUpdate();
      this.markAsRead();
    },
    fetchTranslation(articleId) {
      this.$newsServices.getArticleLanguages(articleId, false).then((resp) => {
        this.translations =  resp || [];
        if (this.translations.length) {
          this.translations = this.languages.filter(item1 => this.translations.some(item2 => item2 === item1.value));
          this.translations.sort((a, b) => a.text.localeCompare(b.text));
        }
        this.translations.unshift(this.originalVersion);
      }).catch(() => null); // refused with the article: the list stays as it is
    },
    updateSelectedTranslation(translation) {
      this.selectedTranslation = translation;
    },
    markAsRead() {
      if (this.newsId || this.sharedNewsId) {
        return this.$newsServices.markNewsAsRead(this.newsId || this.sharedNewsId, this.selectedTranslation?.value || '').then(() => {
          this.retrieveNews();
        }).catch(() => this.retrieveNews());
      }
    }
  },
};
</script>
