<!--
 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2024 Meeds Association contact@meeds.io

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
  <v-app class="notesEditor">
    <note-full-rich-editor
      ref="editor"
      :note="article"
      :draft-saving-status="draftSavingStatus"
      :note-id-param="activityId"
      :post-key="postKey"
      :edit-mode="editMode"
      :body-placeholder="contentFormContentPlaceholder"
      :title-placeholder="contentFormTitlePlaceholder"
      :form-title="contentFormTitle"
      :suggester-space-url="spacePrettyName"
      :suggester-space-pretty-name="spacePrettyName"
      :suggester-space-id="spaceId"
      :app-name="appName"
      :note-space-id="articleSpaceId"
      :space-resolved="!!articleSpaceId"
      :languages="languages"
      :translations="translations"
      :selected-language="selectedLanguage"
      :lang-button-tooltip-text="langButtonTooltipText"
      :publish-button-text="publishButtonText"
      :is-mobile="isMobile"
      :editor-body-input-ref="editorBodyInputRef"
      :editor-title-input-ref="editorTitleInputRef"
      :space-group-id="spaceGroupId"
      :save-button-icon="saveButtonIcon"
      :save-button-disabled="disableSaveButton"
      :editor-icon="editorIcon"
      :publication-params="{
        spaceId: spaceId,
        canPublish: canPublishArticle,
        canSchedule: true,
        allowedTargets: allowedTargets
      }"
      :can-redact="canRedact"
      :is-posting="postingNews"
      :images-download-folder="'DRIVE_ROOT_NODE/News/images'"
      @editor-closed="editorClosed"
      @open-treeview="openTreeView"
      @post-note="postAndPublish"
      @auto-save="autoSaveActions"
      @editor-ready="editorReady"
      @update-data="updateArticleData" />
    <note-treeview-drawer
      ref="noteTreeview"
      @closed="closePluginsDrawer()" />
    <div
      v-for="(extension, i) in editorExtensions"
      :key="i">
      <extension-registry-component
        :component="extension"
        element="div" />
    </div>
  </v-app>
</template>

<script>

export default {
  data() {
    return {
      editor: null,
      article: {
        id: 0,
        title: '',
        content: '',
        body: '',
        properties: {},
        lang: '',
        draftPage: ''
      },
      originalArticle: {
        id: 0,
        title: '',
        content: '',
        body: '',
        properties: {}
      },
      autoSaveDelay: 1000,
      contentFormTitlePlaceholder: `${this.$t('news.composer.placeholderTitleInput')}*`,
      contentFormContentPlaceholder: `${this.$t('news.composer.placeholderContentInput')}*`,
      contentFormTitle: '',
      appName: 'content',
      translations: [],
      languages: [],
      allLanguages: [],
      postingNews: false,
      savingDraft: false,
      saveDraft: '',
      draftSavingStatus: '',
      initDone: false,
      canCreateArticle: false,
      loading: false,
      currentSpace: {},
      spaceUrl: null,
      currentUser: eXo.env.portal.userName,
      spaceDisplayName: null,
      oembedMinWidth: 300,
      editorBodyInputRef: 'articleContent',
      editorTitleInputRef: 'articleTitle',
      imagesURLs: new Map(),
      canPublishArticle: false,
      postKey: 1,
      editorIcon: 'fas fa-newspaper',
      articleId: null,
      spaceId: null,
      activityId: null,
      articleType: null,
      selectedLanguage: null,
      currentArticleInitDone: false,
      isSpaceMember: false,
      spacePrettyName: null,
      editorExtensions: null,
      draftObjectType: 'wikiDraft',
      autosaveProcessedFromEditorExtension: false,
      allowedTargets: [],
      canRedact: null,
    };
  },
  watch: {
    'article.title': function() {
      if (this.article.title !== this.originalArticle.title) {
        this.autoSave();
      }
    },
    'article.content': function() {
      this.autoSave();
    },
    postingNews() {
      this.$refs.editor.setPublishing(this.postingNews);
    }
  },
  computed: {
    /**
     * @returns {string} the space of the article written, the stored
     *          article's own, else the one the editor was opened in; none
     *          while it is not known, which keeps the assistant of the
     *          article's Properties off, since an article belongs to a space
     *          that may not be shared with it
     */
    articleSpaceId() {
      return this.article?.spaceId || this.spaceId || null;
    },
    scheduled() {
      return !!this.article.schedulePostDate || this.staged;
    },
    staged() {
      return this.article?.publicationState === 'staged';
    },
    editMode() {
      return !!this.activityId || this.scheduled;
    },
    spaceGroupId() {
      return this.currentSpace?.groupId;
    },
    isMobile() {
      return this.$vuetify.breakpoint.smAndDown;
    },
    langButtonTooltipText() {
      return this.articleId && this.$t('content.label.button.translations.options')
                            || this.$t('content.message.firstVersionShouldBeCreated');
    },
    publishButtonText() {
      return !this.editMode && this.$t('news.editor.publish') || this.$t('news.editor.save');
    },
    saveButtonIcon() {
      return this.editMode && 'fas fa-save' || 'fa-solid fa-paper-plane';
    },
    disableSaveButton() {
      return this.postingNews || !this.article.title
                              || this.savingDraft
                              || (!this.propertiesModified
                              && this.articleNotChanged
                              && this.article.publicationState !== 'draft');
    },
    articleNotChanged() {
      return this.originalArticle?.title === this.article.title && this.originalArticle?.content === this.article.content
                                                                && !this.propertiesModified;
    },
    propertiesModified() {
      return JSON.stringify(this.article?.properties) !== JSON.stringify(this.originalArticle?.properties);
    }
  },
  created() {
    this.getAvailableLanguages();
    this.initDataPropertiesFromUrl();
    this.getArticle();
    this.getAllowedTargets();
    this.refreshTranslationExtensions();
    document.addEventListener('automatic-translation-extensions-updated', () => {
      this.refreshTranslationExtensions();
    });
    document.addEventListener('note-editor-extensions-data-updated', (evt) => this.processAutoSaveFromEditorExtension(evt));
    this.$root.$on('display-treeview-items', filter => this.openTreeView(filter));
    this.$root.$on('add-translation', this.addTranslation);
    this.$root.$on('lang-translation-changed', this.changeTranslation);
    this.$root.$on('delete-lang-translation', this.deleteTranslation);
    this.contentFormTitle = this.articleId && this.$t('news.editor.label.edit') || this.$t('news.editor.label.create');
  },
  methods: {
    processAutoSaveFromEditorExtension(event) {
      if (event.detail.processAutoSave) {
        this.article.title = this.article?.title || this.$t('content.draft.title.untitled');
        this.autosaveProcessedFromEditorExtension = true;
        clearTimeout(this.saveDraft);
        this.saveDraft = setTimeout(() => {
          this.savingDraft = true;
          this.draftSavingStatus = this.$t('news.composer.draft.savingDraftStatus');
          this.$nextTick(() => {
            if (this.activityId || this.scheduled) {
              this.saveDraftForExistingArticle();
            } else {
              this.saveArticleDraft();
            }
          });
        }, this.autoSaveDelay);
      }
      else {
        this.draftSavingStatus = this.$t('news.composer.draft.savedDraftStatus');
      }
    },
    editorClosed() {
      window.close();
    },
    openTreeView(filter) {
      if (this.initDone) {
        this.$notesService.getNote('group', this.spaceGroupId, 'Home').then(note => {
          this.$refs.noteTreeview.open(note, 'includePages', null, filter);
        });
      } else if (this.spaceId) {
        this.$newsServices.getSpaceById(this.spaceId).then(space => {
          this.$notesService.getNote('group', space.groupId, 'Home').then(note => {
            this.$refs.noteTreeview.open(note, 'includePages', null, filter);
          });
        });
      }
    },
    addTranslation(lang) {
      this.initDone = false;
      const originNoteContent = {
        title: this.article.title,
        content: this.article.content,
        properties: structuredClone(this.article?.properties),
        lang: lang?.value
      };
      this.article.title = '';
      this.article.content = '';
      if (this.article.properties === null) {
        this.article.properties = {};
      }
      this.article.properties.summary = '';
      this.article.properties.featuredImage = {};
      this.setEditorData('');
      this.languages = this.languages.filter(item => item.value !== lang?.value);
      this.selectedLanguage = lang?.value;
      this.translations.unshift(lang);
      this.article.lang = this.selectedLanguage;
      document.dispatchEvent(new CustomEvent('translation-added',{ detail: originNoteContent }));
      this.$nextTick(() => {
        this.initDone = true;
      });
    },
    changeTranslation(lang) {
      this.currentArticleInitDone = false;
      this.selectedLanguage = lang.value;
      if (lang.value) {
        this.translations=this.translations.filter(item => item.value !== lang.value);
        this.translations.unshift(lang);
      }
      const articleId = !this.article.targetPageId ? this.article.id : this.article.targetPageId;
      this.fillArticle(articleId, true, lang.value).then(() => {
        this.updateUrl();
        this.draftSavingStatus = '';
        this.currentArticleInitDone = true;
      });
    },
    deleteTranslation(translation) {
      const articleId = this.article?.targetPageId || this.article?.id;
      return this.$newsServices.deleteArticleTranslation(articleId,translation.value).then(() => {
        this.translations=this.translations.filter(item => item.value !== translation.value);
        const messageObject = {
          type: 'success',
          message: this.$t('content.alert.success.label.translation.deleted')
        };
        this.displayAlert(messageObject);
      });
    },
    autoSaveActions() {
      this.autoSave();
    },
    autoSave: function() {
      // No draft saving if init not done or in edit mode for the moment
      if (!this.initDone || !this.currentArticleInitDone || this.postingNews || this.articleNotChanged || this.isEmptyDraft()) {
        return;
      }
      clearTimeout(this.saveDraft);
      this.saveDraft = setTimeout(() => {
        this.savingDraft = true;
        this.draftSavingStatus = this.$t('news.composer.draft.savingDraftStatus');
        this.$nextTick(() => {
          if (this.activityId || this.scheduled) {
            this.saveDraftForExistingArticle();
          } else {
            this.saveArticleDraft();
          }
        });
      }, this.autoSaveDelay);
    },
    saveDraftForExistingArticle() {
      const updatedArticle = this.getArticleToBeUpdated();
      if (updatedArticle?.properties) {
        updatedArticle.properties.draft = true;
      }
      updatedArticle.publicationState = 'draft';
      this.articleType = this.scheduled && 'latest_draft' || this.articleType;
      return this.$newsServices.updateNews(updatedArticle, false, this.articleType).then((createdArticle) => {
        this.spaceUrl = createdArticle.spaceUrl;
        this.articleId = this.article.id = createdArticle.id;
        this.article.id = this.articleId;
        this.article.targetPageId = createdArticle.targetPageId;
        this.article.properties = createdArticle.properties;
        this.article.draftPage = true;
        this.article.published = createdArticle.published;
        this.article.targetPageId = createdArticle.targetPageId;
        this.article.publicationState = createdArticle.publicationState;
        this.article.schedulePostDate = createdArticle.schedulePostDate;
        this.article.publicationState = createdArticle.publicationState;
        this.article.scheduleUnpublishDate = createdArticle.scheduleUnpublishDate;
        this.article.body = createdArticle.body;
        this.article.lang = createdArticle.lang;
        if (this.article.body !== createdArticle.body) {
          this.imagesURLs = this.extractImagesURLsDiffs(this.article.body, createdArticle.body);
        }
        document.dispatchEvent(new CustomEvent('update-processed-image-url', {detail: {
          content: createdArticle.body
        }}));
      }).then(() => this.$emit('draftUpdated'))
        .then(() => this.draftSavingStatus = this.$t('news.composer.draft.savedDraftStatus'))
        .finally(() => {
          this.savingDraft = false;
          this.enableClickOnce();
          if (this.articleType === 'latest_draft' && this.selectedLanguage) {
            this.updateUrl();
          }
          if (this.autosaveProcessedFromEditorExtension) {
            document.dispatchEvent(new CustomEvent('article-draft-auto-save-done', {
              detail: {
                draftId: this.article.id
              }
            }));
          }
          this.autosaveProcessedFromEditorExtension = false;
        });
    },
    updateAndPostArticle() {     
      this.postingNews = true;
      const updatedArticle = this.getArticleToBeUpdated();
      updatedArticle.publicationState = this.scheduled && 'staged' || 'posted';
      return this.$newsServices.updateNews(updatedArticle, true, 'article').then((createdArticle) => {
        this.spaceUrl = createdArticle.spaceUrl;
        if (this.article.body !== createdArticle.body) {
          this.imagesURLs = this.extractImagesURLsDiffs(this.article.body, createdArticle.body);
        }
        this.fillArticle(createdArticle.id, false, createdArticle.lang);
        document.dispatchEvent(new CustomEvent('update-processed-image-url', {detail: {
          content: updatedArticle.body
        }}));
        this.displayAlert({
          message: this.$t('news.save.success.message'),
          type: 'success',
          alertLinkText: this.$t('news.view.label'),
          alertLink: createdArticle.url
        });
      }).catch((error) => {
        this.displayAlert({type: 'error', message: this.$t('news.save.error.message', error?.message)});
      }).finally(() => {
        this.enableClickOnce();
        this.draftSavingStatus = '';
      });
    },
    getArticleToBeUpdated() {
      return {
        id: (this.article.activityId || this.scheduled) && this.article.targetPageId || this.article.id,
        targetPageId: this.article.targetPageId,
        title: this.article.title,
        body: this.replaceImagesURLs(this.$noteUtils.getContentToSave(this.editorBodyInputRef, this.oembedMinWidth)),
        published: this.originalArticle.published,
        referred: this.article.referred,
        activityPosted: this.originalArticle.activityPosted,
        categories: this.originalArticle.categories,
        schedulePostDate: this.article.schedulePostDate,
        publicationState: this.article.publicationState,
        scheduleUnpublishDate: this.article.scheduleUnpublishDate,
        audience: this.article.audience,
        properties: this.article?.properties,
        lang: this.article?.lang
      };
    },
    saveArticleDraft() {
      const properties = this.article?.properties;
      if (properties) {
        properties.draft = true;
      }
      const article = {
        title: this.article.title,
        body: this.replaceImagesURLs(this.$noteUtils.getContentToSave(this.editorBodyInputRef, this.oembedMinWidth)),
        author: this.currentUser,
        published: false,
        spaceId: this.spaceId,
        publicationState: '',
        properties: properties,
        draftPage: true
      };
      if (this.article.id) {
        // A saved draft is always updated, its title and body cleared
        // included: autoSave never saves a draft left with no summary and no
        // cover either, and the article keeps one id while it is written.
        article.id = this.article.id;
        this.$newsServices.updateNews(article, false, this.articleType)
          .then((updatedArticle) => {
            if (this.article.body !== updatedArticle.body) {
              this.imagesURLs = this.extractImagesURLsDiffs(this.article.body, updatedArticle.body);
            }
            this.article.owner = updatedArticle.owner;
            this.article.draftPage = true;
            this.article.id = updatedArticle.id;
            this.article.properties = updatedArticle?.properties;
            document.dispatchEvent(new CustomEvent('update-processed-image-url', {detail: {
              content: updatedArticle.body
            }}));
          })
          .then(() => this.$emit('draftUpdated'))
          .then(() => {
            this.draftSavingStatus = this.$t('news.composer.draft.savedDraftStatus');
            this.savingDraft = false;
          });
      } else if (this.article.title || this.article.body) {
        article.publicationState = 'draft';
        this.$newsServices.saveNews(article).then((createdArticle) => {
          this.draftSavingStatus = this.$t('news.composer.draft.savedDraftStatus');
          this.article.id = createdArticle.id;
          this.article.owner = createdArticle.owner;
          this.article.draftPage = true;
          this.article.lang = createdArticle.lang;
          this.article.properties = createdArticle?.properties;
          if (!this.articleId) {
            this.articleId = createdArticle.id;
          }
          document.dispatchEvent(new CustomEvent('update-processed-image-url', {detail: {
            content: createdArticle.body
          }}));
          this.$emit('draftCreated');
          this.savingDraft = false;
          if (this.autosaveProcessedFromEditorExtension) {
            document.dispatchEvent(new CustomEvent('article-draft-auto-save-done', {
              detail: {
                draftId: this.article.id
              }
            }));
          }
          this.autosaveProcessedFromEditorExtension = false;
        });
      } else {
        this.draftSavingStatus = '';
      }
    },
    doPostArticle(schedulePostDate, extensionsCallback) {
      if (this.savingDraft) {
        this.$on('draftCreated', this.saveArticle);
        this.$on('draftUpdated', this.saveArticle);
      } else {
        this.saveArticle(schedulePostDate, extensionsCallback);
      }
    },
    saveArticle(schedulePostDate, extensionsCallback) {
      clearTimeout(this.saveDraft);
      this.$off('draftCreated', this.saveNews);
      this.$off('draftUpdated', this.saveNews);

      const article = {
        id: this.article.id,
        title: this.article.title,
        body: this.replaceImagesURLs(this.$noteUtils.getContentToSave(this.editorBodyInputRef, this.oembedMinWidth)),
        author: this.currentUser,
        owner: this.article.owner,
        published: this.article.published,
        targets: this.article.targets,
        spaceId: this.spaceId,
        publicationState: 'posted',
        schedulePostDate: null,
        timeZoneId: null,
        activityPosted: this.article.activityPosted,
        categories: this.article.categories,
        audience: this.article.audience,
        draftPage: this.article.publicationState === 'draft',
        scheduleUnpublishDate: this.article.scheduleUnpublishDate,
        fromDraft: true,
        properties: this.article?.properties
      };

      if (schedulePostDate){
        article.publicationState ='staged';
        article.schedulePostDate = schedulePostDate;
      }
      if (article.scheduleUnpublishDate || schedulePostDate) {
        article.timeZoneId = new window.Intl.DateTimeFormat().resolvedOptions().timeZone;
      }
      if (article.publicationState ==='staged') {
        this.$newsServices.scheduleNews(article, this.articleType).then(async (scheduleArticle) => {
          this.articleType = 'latest_draft';
          this.fillArticle(scheduleArticle.id, false, null).then(() => {
            this.updateUrl();
            this.initDataPropertiesFromUrl();
          });
          document.dispatchEvent(new CustomEvent('update-processed-image-url', {
            detail: {
              content: scheduleArticle.body
            }
          }));
          this.displayAlert({
            message: this.$t('news.schedule.success.message'),
            type: 'success',
            alertLinkText: this.$t('news.view.label'),
            alertLink: scheduleArticle.url
          });
          this.enableClickOnce();
          await this.executePublishExtensions(extensionsCallback, scheduleArticle);
        }).finally(() => this.draftSavingStatus = '');
      } else {
        this.$newsServices.saveNews(article).then(async (createdArticle) => {
          this.articleType = 'latest_draft';
          document.dispatchEvent(new CustomEvent('update-processed-image-url', {
            detail: {
              content: createdArticle.body
            }
          }));
          this.fillArticle(createdArticle.id, false, createdArticle.lang || this.selectedLanguage).then(() => {
            this.updateUrl();
            this.initDataPropertiesFromUrl();
          });
          this.displayAlert({
            message: this.$t('news.publish.success.message'),
            type: 'success',
            alertLinkText: this.$t('news.view.label'),
            alertLink: this.isSpaceMember ? `${eXo.env.portal.context}/${eXo.env.portal.metaPortalName}/activity?id=${createdArticle.activityId}` : `${eXo.env.portal.context}/${eXo.env.portal.metaPortalName}/news-detail?newsId=${createdArticle.id}`
          });
          this.enableClickOnce();
          await this.executePublishExtensions(extensionsCallback, createdArticle);
        }).catch(error => {
          this.displayAlert({type: 'error', message: this.$t('news.save.error.message', error.message)});
          this.enableClickOnce();
        }).finally(() => this.draftSavingStatus = '');
      }
    },
    async executePublishExtensions(extensionsCallback, article) {
      const metadata = await extensionsCallback.executeExtensions(article);
      await this.$newsServices.updateArticleMetadataProperties(article.id, metadata);
    },
    updateUrl(){
      const url = new URL(window.location.href);
      const params = new URLSearchParams(url.search);
      params.delete('newsId');
      params.delete('type');
      if (params.has('activityId')) {
        params.delete('activityId');
      }
      params.append('newsId', this.article?.targetPageId ? this.article?.targetPageId : this.article?.id);
      if (this.article.activityId){
        params.append('activityId', this.article.activityId);
      }
      if (this.article?.activityId || this.scheduled) {
        params.append('type', 'latest_draft');
      } else {
        params.append('type', 'draft');
      }

      if (params.has('lang')) {
        params.delete('lang');
      }
      if (this.article.lang) {
        params.append('lang', this.article.lang);
      }
      window.history.pushState('news', '', `${url.origin}${url.pathname}?${params.toString()}`);

    },
    postAndPublish(publicationSettings, extensionsCallback) {
      this.article.activityPosted = publicationSettings?.post;
      this.article.published = publicationSettings?.publish;
      this.article.targets = publicationSettings?.selectedTargets;
      this.article.audience = publicationSettings?.selectedAudience;
      this.article.categories = publicationSettings?.selectedCategoryIds;
      if (this.editMode) {
        this.updateAndPostArticle();
        return;
      }
      this.postingNews = true;
      const scheduleSettings = publicationSettings?.scheduleSettings;
      const schedulePostDate = scheduleSettings?.postDate;
      this.article.scheduleUnpublishDate = scheduleSettings?.unpublishDate;
      this.doPostArticle(schedulePostDate, extensionsCallback);
    },
    updateArticleData(article) {
      if (this.initDone && this.currentArticleInitDone) {
        this.article.title = article.title;
        this.article.content = article.content;
        this.article.properties = article.properties;
      }
    },
    editorReady(editor) {
      this.currentArticleInitDone = false;
      try {
        this.editor = editor;
        this.setEditorData(this.article?.content);
        this.attachRemoveMentionClickHandler();
      } finally {
        this.currentArticleInitDone = true;
      }
    },
    initEditor() {
      this.$refs.editor.initCKEditor();
    },
    replaceImagesURLs: function(content) {
      let updatedContent = content;
      const specialCharactersRegex = /[-/\\^$*+?.()|[\]{}]/g;
      if (!this.imagesURLs) {
        return updatedContent;
      }
      this.imagesURLs.forEach(diff => {
        const { old, new: newURL } = diff;
        if (old && newURL) {
          const escapedOld = old.replace(specialCharactersRegex, '\\$&');
          const regex = new RegExp(`src="${escapedOld}"`, 'g');
          updatedContent = updatedContent.replace(regex, `src="${newURL}"`);
        } else if (old && !newURL) {
          const escapedOld = old.replace(specialCharactersRegex, '\\$&');
          const regex = new RegExp(`<img[^>]*src="${escapedOld}"[^>]*>`, 'g');
          updatedContent = updatedContent.replace(regex, '');
        } else if (!old && newURL) {
          updatedContent += `<img src="${newURL}">`;
        }
      });
      return updatedContent;
    },
    extractImagesURLsDiffs: function(originalHTMLString, updatedHTMLString) {
      const imagesURLs = new Map();

      const originalHTML = $(originalHTMLString);
      const updatedHTML = $(updatedHTMLString);
      const originalImages = originalHTML.find('img');
      const updatedImages = updatedHTML.find('img');

      const originalSet = new Set(originalImages.map((_, el) => $(el).attr('src')).get());
      const updatedSet = new Set(updatedImages.map((_, el) => $(el).attr('src')).get());

      originalSet.forEach(src => {
        if (!updatedSet.has(src)) {
          imagesURLs.set(src, null);
        }
      });
      updatedSet.forEach(src => {
        if (!originalSet.has(src)) {
          imagesURLs.set(null, src);
        }
      });
      const minLength = Math.min(originalImages.length, updatedImages.length);
      for (let i = 0; i < minLength; i++) {
        const oldSrc = $(originalImages[i]).attr('src');
        const newSrc = $(updatedImages[i]).attr('src');
        if (oldSrc && newSrc && oldSrc !== newSrc) {
          imagesURLs.set(oldSrc, newSrc);
        }
      }
      return imagesURLs;
    },
    async getArticle() {
      this.loading = true;
      const space = await this.$newsServices.getSpaceById(this.spaceId);
      this.currentSpace = space;
      this.canRedact = this.currentSpace?.canRedactOnSpace;
      this.spaceDisplayName = space.displayName;
      this.isSpaceMember = space.isMember;
      this.spaceUrl = this.currentSpace?.prettyName;
      const canCreateArticle = await  this.$newsServices.canUserCreateNews(this.currentSpace.id);
      this.canCreateArticle = canCreateArticle || this.articleId;
      if (this.canCreateArticle) {
        if (this.articleId) {
          await this.fillArticle(this.articleId, true, this.selectedLanguage).then(() => {
            this.updateUrl();
            if (!this.article.lang) {
              this.selectedLanguage = '';
            }
          });
        } else {
          let message = localStorage.getItem('exo-activity-composer-message');
          if (message) {
            const mentionedRoles = message.match(/@([A-Za-z0-9_'.+-]+:[0-9]+)/g)?.map(a => a.replace('@', '')) || null;
            message = this.replaceSuggestedRoles(message, mentionedRoles);
            const mentionedUsers = message.match(/@([A-Za-z0-9_'.+-]+)/g)?.map(a => a.replace('@', '')) || null;
            message = await this.replaceSuggestedUsers(message, mentionedUsers);
            message = message.replace(/<span([^>]*class="[^"]*atwho-inserted[^"]*"[^>]*)>/g, '<span$1 contenteditable="false">'
            );
            this.article.content = message;
            localStorage.removeItem('exo-activity-composer-message');
          }
        }
      }
      this.canPublishArticle = await this.$newsServices.canPublishNews(this.currentSpace.id);
      this.initDone = true;
      this.loading = false;
      if (this.canRedact) {
        this.$nextTick(() => {
          this.initEditor();
        });
      }
    },
    async replaceSuggestedUsers(message, mentionedUsers) {
      if (!mentionedUsers) {
        return message;
      }
      const userProfiles = (await Promise.all(
        mentionedUsers.map(username =>
          this.$identityService.getIdentityByProviderIdAndRemoteId('organization', username)
            .then(identity => identity?.profile || null)
            .catch(() => null)
        )
      )).filter(Boolean);
      userProfiles.forEach(profile => {
        const pattern = `@${profile.username}`;
        message = this.replaceSuggestedUser(message, profile, pattern);
      });
      return message;
    },
    replaceSuggestedUser(message, profile, pattern) {
      return message.replace(new RegExp(pattern, 'g'), ExtendedDomPurify.purify(`
                      <span class="atwho-inserted" data-atwho-at-query="@${profile.username}" data-atwho-at-value="${profile.username}">
                        <span class="exo-mention">&nbsp;${profile.fullname}${profile.isExternal === 'true' ? ` (${  this.$t('UsersManagement.type.external')  })` : ''}<a href="#" class="remove" ><i class="uiIconClose uiIconLightGray"></i></a></span>
                      </span>
                    `));
    },
    replaceSuggestedRoles(message, mentionedRoles) {
      if (!mentionedRoles) {
        return message;
      }
      mentionedRoles.forEach(role => {
        const pattern = `@${role}`;
        const roleWithoutIdentityId = role.substring(0, role.indexOf(':')) ;
        let icon;
        if (roleWithoutIdentityId === 'member') {
          icon = 'fa-users';
        } else if (roleWithoutIdentityId === 'manager') {
          icon = 'fa-user-cog';
        } else if (roleWithoutIdentityId === 'redactor') {
          icon = 'fa-user-edit';
        } else if (roleWithoutIdentityId === 'publisher') {
          icon = 'fa-paper-plane';
        }
        message =  this.replaceSuggestedRole(message, role, icon, pattern);
      });
      return message;
    },
    replaceSuggestedRole(message, role, icon, pattern) {
      const text = this.$t(`${role.substring(0, role.indexOf(':'))}s`);
      return message.replace(new RegExp(pattern, 'g'), ExtendedDomPurify.purify(`
                      <span class="atwho-inserted" data-atwho-at-query="@" data-atwho-at-value="${role}">
                        <span class="exo-mention">
                        <i aria-hidden="true" class="v-icon fa ${icon}" style="font-size: 14px;"></i> ${text}<a class="remove" href="#"><i class="uiIconClose uiIconLightGray"></i></a>
                        </span>
                      </span>
                    `));
    },
    fillArticle(articleId, setData, lang) {
      this.initDone = false;
      return this.$newsServices.getNewsById(articleId, true, this.articleType, lang).then(article => {
        if (article === 401) {
          this.unAuthorizedAccess = true;
        } else {
          this.article = structuredClone({
            id: article?.id,
            targetPageId: article?.targetPageId,
            title: article.title,
            content: this.$noteUtils.getContentToEdit(article.body),
            body: article.body,
            published: article.published,
            referred: article.referred,
            spaceId: article.spaceId,
            schedulePostDate: article.schedulePostDate,
            scheduleUnpublishDate: article.scheduleUnpublishDate,
            publicationState: article.publicationState,
            draftPage: article.publicationState === 'draft',
            latestVersionId: article.latestVersionId,
            activityId: article.activityId,
            updater: article.updater,
            draftUpdaterDisplayName: article.draftUpdaterDisplayName,
            draftUpdaterUserName: article.draftUpdaterUserName,
            draftUpdateDate: article.draftUpdateDate,
            activityPosted: article.activityPosted,
            categories: article.categories,
            audience: article.audience,
            url: article.url,
            properties: article.properties,
            lang: article.lang
          });
          this.originalArticle = structuredClone(this.article);
          if (setData) {
            this.setEditorData(this.article?.content);
          }
        }
      }).finally(() => {
        this.getArticleLanguages();
        this.initDone = true;
      });
    },
    getArticleLanguages(){
      if (!this.article.targetPageId && this.article.publicationState === 'draft') {
        // A draft that was never posted has no article page yet, so it has no translation to list
        this.translations = [];
        return Promise.resolve();
      }
      const articleId= this.article.targetPageId ? this.article.targetPageId : this.article.id;
      return this.$newsServices.getArticleLanguages(articleId,true).then(data => {
        this.translations =  data || [];
        if (this.translations.length>0) {
          this.translations = this.allLanguages.filter(item1 => this.translations.some(item2 => item2 === item1.value));
          this.translations.sort((a, b) => a.text.localeCompare(b.text));
          this.languages = this.allLanguages.filter(item1 => !this.translations.some(item2 => item2.value === item1.value));
        }
        if (this.isMobile) {
          //TODO
        }
        if (!this.selectedLanguage){
          const lang = this.translations.find(item => item.value === this.selectedLanguage);
          if (lang){
            this.translations=this.translations.filter(item => item.value !== lang.value);
            this.translations.unshift(lang);
          }
        }
      }).catch(() => {
        // The article is not found, or not visible to the user: it has no translation to list
        this.translations = [];
      });
    },
    setEditorData(content) {
      this.$refs.editor.setEditorData(content);
    },
    closePluginsDrawer() {
      this.$refs.editor.closePluginsDrawer();
    },
    getAvailableLanguages() {
      return this.$newsServices.getAvailableLanguages().then(data => {
        this.languages = data || [];
        this.languages.sort((a, b) => a.text.localeCompare(b.text));
        this.allLanguages = this.languages;
        this.languages.unshift({value: '', text: this.$t('article.label.chooseLanguage')});
        if (this.translations) {
          this.languages = this.languages.filter(item1 => !this.translations.some(item2 => item2.value === item1.value));
        }
      });
    },
    displayAlert(detail) {
      document.dispatchEvent(new CustomEvent('alert-message-html', {detail: {
        alertType: detail?.type,
        alertMessage: detail?.message,
        alertLinkText: detail?.alertLinkText,
        alertLink: detail?.alertLink
      }}));
    },
    initDataPropertiesFromUrl() {
      this.articleId = this.getURLQueryParam('newsId');
      this.activityId = this.getURLQueryParam('activityId');
      this.articleType = this.getURLQueryParam('type');
      this.spaceId = this.getURLQueryParam('spaceId');
      this.spacePrettyName = this.getURLQueryParam('spaceName');
      this.selectedLanguage = this.getURLQueryParam('lang');
    },
    enableClickOnce() {
      this.postingNews = false;
      this.postKey++;
    },
    getURLQueryParam(paramName) {
      const urlParams = new URLSearchParams(window.location.search);
      if (urlParams.has(paramName)) {
        return urlParams.get(paramName);
      }
    },
    refreshTranslationExtensions() {
      this.editorExtensions = extensionRegistry.loadExtensions('contentEditor', 'translation-extension');
    },
    getAllowedTargets() {
      this.$newsTargetingService.getAllowedTargets()
        .then(targets => {
          this.allowedTargets = targets.map(target => ({
            name: target.name,
            label: target?.properties?.label,
            tooltipInfo: `${target?.properties?.label}: ${target?.properties?.description || ''}`,
            description: target?.properties?.description,
            restrictedAudience: target?.restrictedAudience,
          }));
        });
    },
    isEmptyDraft() {
      const isTitleEmpty = !this.article?.title;
      const isContentEmpty = !this.article?.content;
      const isSummaryEmpty = !this.article?.properties || !this.article?.properties?.summary;
      const isFeaturedImageEmpty = !this.article.properties || !this.article?.properties?.featuredImage || this.article?.properties?.featuredImage.id === null || this.article?.properties?.featuredImage?.id <= 0 ;
      return isTitleEmpty && isContentEmpty && isSummaryEmpty && isFeaturedImageEmpty;
    },
    attachRemoveMentionClickHandler() {
      const container = this.editor.document?.$;
      container.querySelectorAll('.atwho-inserted').forEach((el) => {
        const removeBtn = el.querySelector('.remove');
        if (removeBtn) {
          removeBtn.addEventListener('click', function (event) {
            event.preventDefault();
            const parent = this.closest('[data-atwho-at-query]');
            if (parent) {
              parent.remove();
            }
          });
        }
      });
    }
  },
};
</script>
