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
  <nav
    :aria-label="$t('contentBlock.languageSwitcher.label')"
    class="block-language-switcher d-flex align-center">
    <v-menu
      v-if="dropdown"
      ref="menu"
      v-model="menu"
      content-class="block-language-switcher-menu rounded-lg"
      offset-y>
      <template #activator="{on, attrs}">
        <v-btn
          ref="button"
          :aria-label="$t('contentBlock.languageSwitcher.choose', {0: getName(current)})"
          :style="buttonStyle"
          class="block-language-switcher-button text-none"
          height="36"
          elevation="0"
          text
          v-bind="attrs"
          v-on="on">
          <v-icon
            :style="buttonTextStyle"
            size="16"
            class="icon-default-color me-2">
            fa-language
          </v-icon>
          <span :style="buttonTextStyle" class="block-language-switcher-current text-body">{{ getLabel(current) }}</span>
          <v-icon
            :style="buttonTextStyle"
            size="12"
            class="icon-default-color ms-2">
            fa-chevron-down
          </v-icon>
        </v-btn>
      </template>
      <v-list
        :style="menuStyle"
        class="pa-0"
        dense>
        <v-list-item
          v-for="language in languages"
          :key="language"
          :href="getUrl(language)"
          :lang="language"
          :hreflang="language"
          :aria-current="language === current && 'true' || null"
          :class="`block-language-switcher-item-${language}`"
          class="block-language-switcher-item px-4"
          @click="choose(language)">
          <v-list-item-title
            :style="language === current && selectedTextStyle || null"
            class="text-body">
            {{ getName(language) }}
          </v-list-item-title>
          <v-icon
            v-if="language === current"
            :color="selectedColor"
            class="block-language-switcher-check"
            size="14">
            fa-check
          </v-icon>
        </v-list-item>
      </v-list>
    </v-menu>
    <div
      v-else
      :style="inlineStyle"
      class="block-language-switcher-inline d-flex align-center flex-wrap">
      <a
        v-for="language in languages"
        :key="language"
        :href="getUrl(language)"
        :lang="language"
        :hreflang="language"
        :title="getName(language)"
        :aria-label="getName(language)"
        :aria-current="language === current && 'true' || null"
        :style="getItemStyle(language)"
        :class="[`block-language-switcher-item-${language}`, {'block-language-switcher-item-selected': language === current}]"
        class="block-language-switcher-item text-body text-decoration-none d-flex align-center justify-center"
        @click="choose(language)">{{ getLabel(language) }}</a>
    </div>
  </nav>
</template>
<script>
export default {
  props: {
    settings: {
      type: Object,
      default: null,
    },
    languages: {
      type: Array,
      default: () => [],
    },
  },
  data: () => ({
    menu: false,
  }),
  computed: {
    isMobile() {
      return this.$vuetify.breakpoint.smAndDown;
    },
    dropdown() {
      // A narrow screen has no room for a row of languages
      return this.isMobile || this.settings?.display !== 'inline';
    },
    showNames() {
      return this.isMobile || this.settings?.label !== 'code';
    },
    circle() {
      return this.settings?.shape === 'circle';
    },
    current() {
      return this.$languageSwitcherStyle.getCurrentLanguage(this.languages);
    },
    chosenBackgroundColor() {
      // An inline text switcher has no background setting
      const inlineText = this.settings?.display === 'inline' && !this.circle;
      return (!inlineText && this.settings?.backgroundColor) || null;
    },
    backgroundColor() {
      // A circle is always filled
      return this.chosenBackgroundColor || this.$languageSwitcherStyle.DEFAULT_BACKGROUND_COLOR;
    },
    selectedColor() {
      return this.settings?.selectedColor || this.$blockColors.getPrimaryColor();
    },
    selectedTextStyle() {
      // The theme's text classes set their color and weight as important
      return {
        color: `${this.selectedColor} !important`,
        fontWeight: 'bold !important',
      };
    },
    buttonStyle() {
      // The dropdown's button is filled only with a chosen background
      return {
        backgroundColor: this.chosenBackgroundColor || 'transparent',
        borderRadius: '4px',
        padding: '0 10px',
      };
    },
    buttonTextStyle() {
      // The theme's text and icon classes set their color as important
      return this.chosenBackgroundColor && {
        color: `${this.$blockColors.getReadableTextColor(this.chosenBackgroundColor)} !important`,
      } || null;
    },
    menuStyle() {
      return {
        minWidth: '200px',
      };
    },
    inlineStyle() {
      return {
        gap: this.circle && '8px' || '12px',
      };
    },
  },
  watch: {
    menu() {
      // The list closes on a press anywhere else in the page, with a mouse or a finger
      if (this.menu) {
        document.addEventListener('pointerdown', this.closeOnPressOutside);
      } else {
        document.removeEventListener('pointerdown', this.closeOnPressOutside);
      }
    },
  },
  beforeDestroy() {
    document.removeEventListener('pointerdown', this.closeOnPressOutside);
  },
  methods: {
    closeOnPressOutside(event) {
      // This switcher's own button and list: a press on another switcher of the page closes this one
      const own = [this.$refs.button?.$el, this.$refs.menu?.$refs?.content];
      if (!own.some(element => element?.contains?.(event.target))) {
        this.menu = false;
      }
    },
    getName(language) {
      return language && this.$languageSwitcherStyle.getLanguageLabel(language) || '';
    },
    getLabel(language) {
      if (!language) {
        return this.$t('contentBlock.languageSwitcher.label');
      }
      return this.showNames ? this.getName(language) : this.$languageSwitcherStyle.getLanguageCode(language);
    },
    getUrl(language) {
      return this.$languageSwitcherStyle.getLanguageUrl(language);
    },
    getItemStyle(language) {
      const selected = language === this.current;
      if (!this.circle) {
        return selected ? this.selectedTextStyle : {color: 'inherit'};
      }
      const background = selected ? this.selectedColor : this.backgroundColor;
      return {
        backgroundColor: background,
        color: `${this.$blockColors.getReadableTextColor(background)} !important`,
        fontWeight: selected && 'bold !important' || 'normal',
        boxSizing: 'border-box',
        minWidth: '36px',
        height: '36px',
        padding: this.showNames && '0 12px' || '0 6px',
        borderRadius: '18px',
      };
    },
    choose(language) {
      // The link leads to the page in that language: the choice is kept for the visits that name none
      this.$languageSwitcherStyle.keepChoice(language);
    },
  },
};
</script>
