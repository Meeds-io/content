const path = require('path');
const ESLintPlugin = require('eslint-webpack-plugin');
const { VueLoaderPlugin } = require('vue-loader');

const config = {
  context: path.resolve(__dirname, '.'),
  // set the entry point of the application
  // can use multiple entry
  entry: {
    newsActivityComposer: './src/main/webapp/vue-app/news-activity-composer-app/main.js',
    newsDetails: './src/main/webapp/vue-app/news-details/main.js',
    latestNews: './src/main/webapp/vue-app/latest-news/main.js',
    newsSearchCard: './src/main/webapp/vue-app/news-search/main.js',
    newsDetailsApp: './src/main/webapp/vue-app/news-details-app/main.js',
    newsListView: './src/main/webapp/vue-app/news-list-view/main.js',
    contentListView: './src/main/webapp/vue-app/content-list-view/main.js',
    activityList: './src/main/webapp/vue-app/activity-list/main.js',
    newsPublishTargetsManagement: './src/main/webapp/vue-app/news-publish-targets-management/main.js',
    newsActivityStreamExtensions: './src/main/webapp/vue-app/news-extensions/activity-stream-extensions/main.js',
    newsFavoriteDrawerExtensions: './src/main/webapp/vue-app/news-extensions/favorite-drawer-extensions/main.js',
    newsAnalyticsExtensions: './src/main/webapp/vue-app/news-extensions/analytics-extensions/main.js',
    newsNotificationExtensions: './src/main/webapp/vue-app/news-extensions/notification-extensions/main.js',
    engagementCenterExtensions: './src/main/webapp/vue-app/engagementCenterExtensions/extensions.js',
    contentTranslationMenu: './src/main/webapp/vue-app/newsTranslationMenu/main.js',
    notePublishExtensions: './src/main/webapp/vue-app/news-extensions/note-publish-extensions/main.js',
    analyticsExtensionContent: './src/main/webapp/vue-app/content-analytics-extension/main.js',
    links: './src/main/webapp/vue-app/links/main.js',
    newsletters: './src/main/webapp/vue-app/newsletters/main.js',
    newsletterCampaign: './src/main/webapp/vue-app/newsletter-campaign/main.js',
    newsletterBuilder: './src/main/webapp/vue-app/newsletter-builder/main.js',
    newsletterNotification: './src/main/webapp/vue-app/newsletter-notification/main.js',
    image: './src/main/webapp/vue-app/image/main.js',
    blockButton: './src/main/webapp/vue-app/blocks/button/main.js',
    blockButtonSettings: './src/main/webapp/vue-app/blocks/button/settings.js',
    blockCardsGrid: './src/main/webapp/vue-app/blocks/cards-grid/main.js',
    blockCardsGridSettings: './src/main/webapp/vue-app/blocks/cards-grid/settings.js',
    blockAccordion: './src/main/webapp/vue-app/blocks/accordion/main.js',
    blockAccordionSettings: './src/main/webapp/vue-app/blocks/accordion/settings.js',
    blockTabs: './src/main/webapp/vue-app/blocks/tabs/main.js',
    blockTabsSettings: './src/main/webapp/vue-app/blocks/tabs/settings.js',
    blockVideo: './src/main/webapp/vue-app/blocks/video/main.js',
    blockVideoSettings: './src/main/webapp/vue-app/blocks/video/settings.js',
    blockTemplateNotices: './src/main/webapp/vue-app/blocks/template-notices/main.js',
    blockKeyFigures: './src/main/webapp/vue-app/blocks/key-figures/main.js',
    blockKeyFiguresSettings: './src/main/webapp/vue-app/blocks/key-figures/settings.js',
    blockFeatureList: './src/main/webapp/vue-app/blocks/feature-list/main.js',
    blockFeatureListSettings: './src/main/webapp/vue-app/blocks/feature-list/settings.js',
    blockImageWall: './src/main/webapp/vue-app/blocks/image-wall/main.js',
    blockImageWallSettings: './src/main/webapp/vue-app/blocks/image-wall/settings.js',
    blockComparisonTable: './src/main/webapp/vue-app/blocks/comparison-table/main.js',
    blockComparisonTableSettings: './src/main/webapp/vue-app/blocks/comparison-table/settings.js',
    blockResourceList: './src/main/webapp/vue-app/blocks/resource-list/main.js',
    blockResourceListSettings: './src/main/webapp/vue-app/blocks/resource-list/settings.js',
    blockLanguageSwitcher: './src/main/webapp/vue-app/blocks/language-switcher/main.js',
    blockLanguageSwitcherSettings: './src/main/webapp/vue-app/blocks/language-switcher/settings.js',
    blockImageSlideshow: './src/main/webapp/vue-app/blocks/image-slideshow/main.js',
    blockImageSlideshowSettings: './src/main/webapp/vue-app/blocks/image-slideshow/settings.js',
    blockAnnouncementBar: './src/main/webapp/vue-app/blocks/announcement-bar/main.js',
    blockAnnouncementBarSettings: './src/main/webapp/vue-app/blocks/announcement-bar/settings.js',
    blockCookieConsent: './src/main/webapp/vue-app/blocks/cookie-consent/main.js',
    blockCookieConsentSettings: './src/main/webapp/vue-app/blocks/cookie-consent/settings.js',
  },
  output: {
    filename: 'js/[name].bundle.js',
    // Fixed (empty) publicPath so webpack 5 does NOT emit the
    // document.currentScript-based auto publicPath runtime, which throws
    // "Automatic publicPath is not supported in this browser" when the
    // bundle is executed inside eXo's AMD (eXo.define) loader.
    publicPath: '',
    libraryTarget: 'amd'
  },
  plugins: [
    new ESLintPlugin({
      files: [
        './src/main/webapp/**/*.js',
        './src/main/webapp/**/*.vue',
        './src/main/webapp/**/**/*.js',
      ],
    }),
    new VueLoaderPlugin()
  ],
  module: {
    rules: [
      {
        test: /\.js$/,
        exclude: /node_modules/,
        use: [
          'babel-loader',
        ]
      },
      {
        test: /\.vue$/,
        use: [
          'vue-loader',
        ]
      }
    ]
  },
  // html2canvas + jspdf are NOT bundled here: the NewsDetail module <depends> on
  // Social's html2canvas and jspdf modules (gatein-resources.xml), which set the
  // window.html2canvas / window.jspdf globals that createPDF() uses directly.
};

module.exports = config;
