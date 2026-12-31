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
  <div v-if="news">
    <div
      ref="pdfContent"
      class="newsDetails-description">
      <div
        class="newsDetails-header">
        <v-img
          v-if="illustrationURL"
          :alt="featuredImageAltText"
          :src="illustrationSrc"
          :max-height="illustrationMaxHeight"
          contain
          class="mt-5"
          width="100%" />
      </div>
      <div class="newsDetails">
        <div class="news-top-information d-flex">
          <p class="text-color font-weight-bold articleTitle text-break mt-5 mb-0">
            <span>
              {{ newsTitle }}
            </span>
            <v-tooltip bottom>
              <template #activator="{ on }">
                <span
                  v-on="on"
                  class="text-no-wrap">
                  <v-icon
                    size="20"
                    class="ms-3 icon-default-color"
                    aria-hidden="true">
                    fas fa-eye
                  </v-icon>
                  <span
                    class="article-views position-relative text-subtitle"
                    aria-hidden="true">
                    {{ newsViews }}
                  </span>
                  <span class="d-sr-only">{{ newsViewsCount }}</span>
                </span>
              </template>
              <span class="caption">
                {{ newsViewsCount }}
              </span>
            </v-tooltip>
            <span>
              <content-translation-menu
                :translations="translations"
                :selected-translation="selectedTranslation"
                :article="news" />
            </span>
            <extension-registry-components
              name="NewsDetailTitle"
              type="content-details-extension"
              element-class="ms-3"
              parent-element="span"
              element="span" />
          </p>
        </div>
        <p
          v-if="newsSummary"
          v-sanitized-html="newsSummary"
          class="article-summary text-break text-sub-title mt-4 mb-0">
        </p>
        <div class="mt-4">
          <div
            v-if="!hiddenSpace && !isPublicAccess"
            class="d-flex">
            <exo-space-avatar
              :space-id="spaceId"
              size="30"
              link-style
              avatar />
            <exo-space-avatar
              :space-id="spaceId"
              size="30"
              extra-class="ms-4 fill-height text-truncate"
              fullname
              popover />
          </div>
          <div>
            <div
              v-if="showUpdaterInfo"
              class="d-flex">
              <exo-user-avatar
                :profile-id="articleUpdater"
                :size="25"
                :class="{'ms-4 mt-n3': !hiddenSpace}"
                avatar />
              <div
                :class="{'mt-n2': !hiddenSpace}"
                class="text-sub-title align-center d-flex">
                <span v-if="isArticleEdited" class="text-caption ms-2">{{ $t('article.edited.by.label') }}</span>
                <span v-else class="text-caption ms-2">{{ $t('article.created.by.label') }}</span>
                <exo-user-avatar
                  :profile-id="articleUpdater"
                  extra-class="ms-2"
                  fullname
                  small-font-size />
                <span class="px-1">-</span>
                <date-format
                  :value="updatedDate"
                  :format="dateFormat"
                  class="text-caption" />
                <span v-if="articlePublisher" class="px-1">-</span>
                <span v-if="articlePublisher" class="text-caption">{{ $t('article.published.by.label') }} {{ articlePublisher }}</span>
              </div>
            </div>
            <div
              v-else
              :class="{'no-updater-info': !hiddenSpace && !isPublicAccess}"
              class="text-sub-title">
              <date-format
                :value="updatedDate"
                :format="dateFormat"
                class="text-caption" />
              <span
                v-if="articlePublisher && !hideAuthor"
                class="text-caption">
                {{ $t('article.published.by.label') }} {{ articlePublisher }}
              </span>
            </div>
          </div>
        </div>
        <div
          :class="{ 'd-flex align-start': !mdAndDown }">
          <!-- Always rendered, so that the body stays in place when the
               breakpoint flips: otherwise Vue re-inserts it, which reloads an
               embedded iframe and exits its fullscreen (EXO-90272). -->
          <div>
            <extension-registry-components
              v-if="mdAndDown"
              v-show="!hideElementsForSavingPDF"
              :key="eventExtensionsKey"
              :params="contentDetailsExtensionsParams"
              name="ContentDetails"
              type="content-event-detail"
              parent-element="div"
              element="div"
              class="mt-8" />
          </div>
          <div
            class="mt-8 flex-grow-1 min-width-0 content-treeview-processor rich-editor-content extended-rich-content"
            v-sanitized-html="newsBody">
          </div>
          <extension-registry-components
            v-if="!mdAndDown"
            v-show="!hideElementsForSavingPDF"
            :key="eventExtensionsKey"
            :params="contentDetailsExtensionsParams"
            name="ContentDetails"
            type="content-event-detail"
            parent-element="div"
            element="div"
            class="position-sticky t-1 d-flex flex-shrink-0 mt-8 ms-auto" />
        </div>
        <extension-registry-components
          v-show="!hideElementsForSavingPDF"
          name="NewsDetailsFooter"
          type="content-details-extension"
          :params="{
            entityId: news.latestVersionId,
            entityType: 'WIKI_PAGE_VERSIONS',
            spaceId: news.spaceId
          }"
          element-class="ms-3"
          parent-element="span"
          element="span" />
      </div>
    </div>
  </div>
</template>

<script>
export default {
  props: {
    news: {
      type: Object,
      required: false,
      default: null
    },
    currentUser: {
      type: String,
      required: false,
      default: null
    },
    translations: {
      type: Array,
      default: () => {
        return [];
      }
    },
    selectedTranslation: {
      type: Object,
      default: () => {
        return {};
      }
    }
  },
  data: () => ({
    dateFormat: {
      year: 'numeric',
      month: 'long',
      day: 'numeric',
    },
    dateTimeFormat: {
      hour: '2-digit',
      minute: '2-digit',
    },
    illustrationMaxHeight: 400,
    newsTitleContent: null,
    newsSummaryContent: null,
    newsBodyContent: null,
    hideElementsForSavingPDF: false,
    pdfPending: false,
    mdAndDown: false,
  }),
  watch: {
    // A data flag rather than a computed: the render then depends on the
    // threshold only, not on every pixel of width, which would rebuild the
    // article body and exit an embedded video's fullscreen (EXO-90272).
    '$vuetify.breakpoint.width': {
      immediate: true,
      handler(width) {
        this.mdAndDown = width < this.$vuetify.breakpoint.thresholds.md;
      },
    },
  },
  created() {
    this.setNewsTitle(this.news?.title);
    this.setNewsSummary(this.news?.properties?.summary);
    this.setNewsContent(this.news?.body);
    this.$root.$on('update-news-title', this.setNewsTitle);
    this.$root.$on('update-news-summary', this.setNewsSummary);
    this.$root.$on('update-news-body', this.setNewsContent);
  },
  beforeDestroy() {
    this.$root.$off('update-news-title', this.setNewsTitle);
    this.$root.$off('update-news-summary', this.setNewsSummary);
    this.$root.$off('update-news-body', this.setNewsContent);
  },
  computed: {
    contentDetailsExtensionsParams() {
      return {
        eventId: this.news?.parameters?.eventId
      };
    },
    eventExtensionsKey() {
      // extension-registry-components evaluates each extension's isEnabled(params)
      // only when it is created: recreate it when the article's event changes.
      return `content-event-detail-${this.contentDetailsExtensionsParams.eventId || ''}`;
    },
    showUpdaterInfo() {
      return !this.isPublicAccess && !this.hideAuthor;
    },
    hideAuthor() {
      return this.news?.properties?.hideAuthor;
    },
    isPublicAccess() {
      return !eXo?.env?.portal?.userIdentityId;
    },
    isArticleEdited() {
      return this.news?.author !== this.news?.owner;
    },
    params() {
      return {
        news: this.news,
      };
    },
    illustrationURL() {
      return this?.news.illustrationURL;
    },
    illustrationSrc() {
      // Twice the displayed height, for HiDPI. The server never upscales.
      return `${this.illustrationURL}&size=0x${2 * this.illustrationMaxHeight}`;
    },
    featuredImageAltText() {
      return this.news?.properties?.featuredImage?.altText || null;
    },
    newsTitle() {
      return this.news && this.newsTitleContent;
    },
    newsViewsCount() {
      return `${this.news?.viewsCount === 1 ? this.$t('news.details.view',{ 0: this.news.viewsCount }) : this.$t('news.details.views', { 0: this.news.viewsCount })}`;
    },
    newsViews() {
      if (this.news?.viewsCount < 1000) {
        return this.news?.viewsCount;
      }
      if (this.news?.viewsCount < 10000) {
        return `${(this.news?.viewsCount / 1000).toFixed(1)}k`;
      }
      if (this.news?.viewsCount < 1000000) {
        return `${parseInt(this.news?.viewsCount / 1000)}k`;
      }
      return '+999k';
    },
    articleUpdater() {
      return this.news?.updater || this.news?.author;
    },
    published() {
      return this.news?.published;
    },
    articlePublisher() {
      return this.published && this.news?.publisher;
    },
    hiddenSpace() {
      return this.news && this.news.hiddenSpace;
    },
    newsBody() {
      return this.news && this.newsBodyContent;
    },
    updaterFullName() {
      return this.news && this.news.updaterFullName;
    },
    publicationDate() {
      return this.news?.publicationDate && new Date(this.news.publicationDate);
    },
    updatedDate() {
      return this.news?.updateDate && new Date(this.news.updateDate);
    },
    newsSummary() {
      return this.news && this.newsSummaryContent;
    },
    spaceId() {
      return this.news && this.news.spaceId;
    },
    postedDate() {
      return this.news && this.news.postedDate;
    },
    summary() {
      return this.news?.properties?.summary;
    },
    attachmentsIds() {
      return this.news?.attachmentsIds;
    },
    publicationState() {
      return this.news && this.news.publicationState;
    }
  },
  methods: {
    setNewsTitle(title) {
      this.newsTitleContent = title;
    },
    setNewsSummary(content) {
      this.newsSummaryContent = content;
    },
    setNewsContent(translation) {
      this.newsBodyContent = this.$noteUtils.getContentWithScrollableTables(translation);
    },
    createPDF() {
      if (this.pdfPending) {
        return;
      }
      this.pdfPending = true;
      const element = this.$refs.pdfContent;
      const libraries = ['SHARED/html2canvas', 'SHARED/jspdf'];
      document.dispatchEvent(new CustomEvent('displayTopBarLoading'));
      new Promise((resolve, reject) => window.require(libraries, resolve, error => {
        libraries.forEach(library => window.require.undef(library));
        reject(error);
      }))
        .then(() => {
          if (element?.isConnected) {
            this.exportPDF();
          }
        })
        .catch(e => this.displayExportError(e))
        .finally(() => {
          this.pdfPending = false;
          document.dispatchEvent(new CustomEvent('hideTopBarLoading'));
        });
    },
    // NOTE: This client-side PDF export intentionally duplicates the notes
    // webapp logic (NotePage.vue createPDF). It cannot be shared today: the
    // only light notes shared modules newsDetails depends on (NotesTreeview /
    // NotesPublication) are side-effect component-registration AMD modules
    // that export nothing, so exposing a shared createPdfFromElement() helper
    // would require restructuring + rebuilding + redeploying the shipped notes
    // webapp (out of scope here). Unify into a shared util when such a helper
    // becomes importable by both webapps. See EXO-88356.
    exportPDF() {
      // Hide the extension-registry columns/footer so html2canvas captures
      // only the cover banner + title + article body (matching the note PDF).
      this.hideElementsForSavingPDF = true;
      window.setTimeout(() => {
        this.$nextTick(() => {
          const element = this.$refs.pdfContent;
          if (!element) {
            this.hideElementsForSavingPDF = false;
            return;
          }
          const title = this.newsTitle || this.news?.title || 'article';
          window.html2canvas(element, {
            useCORS: true
          }).then(canvas => {
            const JSPDF = window.jspdf.jsPDF;
            const pdf = new JSPDF('p', 'mm', 'a4');
            const ctx = canvas.getContext('2d');
            const a4w = 170;
            const a4h = 257;
            const imgHeight = Math.floor(a4h * canvas.width / a4w);
            let renderedHeight = 0;

            while (renderedHeight < canvas.height) {
              const page = document.createElement('canvas');
              page.width = canvas.width;
              page.height = Math.min(imgHeight, canvas.height - renderedHeight);

              page.getContext('2d').putImageData(ctx.getImageData(0, renderedHeight, canvas.width, Math.min(imgHeight, canvas.height - renderedHeight)), 0, 0);
              pdf.addImage(page.toDataURL('image/jpeg', 1.0), 'JPEG', 10, 10, a4w, Math.min(a4h, a4w * page.height / page.width));
              renderedHeight += imgHeight;
              if (renderedHeight < canvas.height) {
                pdf.addPage();
              }
            }
            pdf.save(`${title}.pdf`);
          }).catch(e => this.displayExportError(e)).finally(() => {
            this.hideElementsForSavingPDF = false;
          });
        });
      }, 200);
    },
    displayExportError(error) {
      document.dispatchEvent(new CustomEvent('alert-message', {
        detail: {
          alertType: 'error',
          alertMessage: this.$t('news.details.header.menu.exportPdf.error')
        }
      }));
      console.error('Error when exporting article to PDF: ', error);
    },
  }
};
</script>
