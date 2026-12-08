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
    class="block-accordion-item-drawer"
    allow-expand
    go-back-button
    eager
    @closed="item = null">
    <template slot="title">
      {{ $t(original ? 'contentBlock.accordion.item.editTitle' : 'contentBlock.accordion.item.addTitle') }}
    </template>
    <template v-if="item" #content>
      <v-form
        v-model="valid"
        class="pa-4"
        @submit.prevent="apply">
        <div class="text-header mb-2">{{ $t('contentBlock.accordion.item.group') }}</div>
        <v-select
          v-model="item.group"
          :items="groupChoices"
          :aria-label="$t('contentBlock.accordion.item.group')"
          class="pt-0 mt-0 block-accordion-item-group"
          outlined
          dense
          hide-details />
        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.accordion.item.heading') }}</div>
        <translation-text-field
          id="blockAccordionItemHeading"
          v-model="item.heading"
          :maxlength="$accordionStyle.MAX_HEADING_LENGTH"
          drawer-title="contentBlock.accordion.item.heading.translation"
          class="width-auto flex-grow-1 block-accordion-item-heading"
          no-expand-icon
          back-icon
          @input="followHeading" />
        <div v-if="!hasHeading" class="caption text-sub-title block-accordion-item-heading-required">
          {{ $t('contentBlock.accordion.item.heading.required') }}
        </div>
        <translation-text-field
          ref="answerTranslation"
          v-model="item.answer"
          :field-value.sync="answer"
          :maxlength="$accordionStyle.MAX_ANSWER_LENGTH"
          drawer-title="contentBlock.accordion.item.answer.translation"
          class="mt-4 block-accordion-item-answer"
          no-expand-icon
          back-icon
          rich-editor>
          <template #title>
            <span class="text-header">{{ $t('contentBlock.accordion.item.answer') }}</span>
          </template>
          <rich-editor
            v-if="drawer"
            id="blockAccordionItemAnswer"
            v-model="answer"
            :max-length="$accordionStyle.MAX_ANSWER_LENGTH"
            :tag-enabled="false"
            hide-chars-max-count
            ck-editor-type="blockAccordionAnswer"
            disable-suggester />
        </translation-text-field>
        <v-alert
          v-if="answerTooLong"
          type="error"
          class="mt-2 mb-0 block-accordion-item-answer-error"
          dense
          outlined
          text>
          {{ $t('contentBlock.accordion.item.answerTooLong') }}
        </v-alert>
        <div class="text-header mt-4 mb-2">{{ $t('contentBlock.accordion.item.anchor') }}</div>
        <v-text-field
          v-model="item.anchor"
          :rules="anchorRules"
          :counter="$accordionStyle.MAX_ANCHOR_LENGTH"
          :maxlength="$accordionStyle.MAX_ANCHOR_LENGTH"
          :aria-label="$t('contentBlock.accordion.item.anchor')"
          class="pt-0 mt-0 block-accordion-item-anchor"
          prefix="#"
          outlined
          dense
          @input="anchorEdited = true" />
        <div class="caption text-sub-title">{{ $t('contentBlock.accordion.item.anchor.help') }}</div>
        <v-alert
          v-if="anchorUsedOnPage"
          type="warning"
          class="mt-2 mb-0 block-accordion-item-anchor-warning"
          dense
          outlined
          text>
          {{ $t('contentBlock.accordion.item.anchor.usedOnPage') }}
        </v-alert>
      </v-form>
    </template>
    <template #footer>
      <div class="d-flex">
        <v-btn
          class="btn ms-auto me-2 block-accordion-item-cancel"
          @click="close">
          {{ $t('contentBlock.label.cancel') }}
        </v-btn>
        <v-btn
          :disabled="!valid || !hasHeading || answerTooLong"
          class="btn primary block-accordion-item-apply"
          @click="apply">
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
    valid: true,
    item: null,
    original: null,
    groups: [],
    usedAnchors: [],
    answer: null,
    anchorEdited: false,
  }),
  computed: {
    groupChoices() {
      return [
        {text: this.$t('contentBlock.accordion.item.noGroup'), value: ''},
        ...this.groups.map(group => ({
          text: this.$accordionStyle.getText(group.name, this.$root.language, this.$root.defaultLanguage)
            || this.$t('contentBlock.accordion.untitledGroup'),
          value: group.id,
        })),
      ];
    },
    hasHeading() {
      return Object.values(this.item?.heading || {}).some(value => value?.trim?.());
    },
    answerTooLong() {
      // The block keeps an answer of at most this length in each language, its HTML markup included
      return Object.values(this.item?.answer || {}).some(value => (value?.length || 0) > this.$accordionStyle.MAX_ANSWER_LENGTH);
    },
    anchorUsedOnPage() {
      // The page's element with this id is what a link ending with it targets (AccordionView#openAnchoredItem)
      const anchor = this.item?.anchor;
      return !!anchor && this.$accordionStyle.ANCHOR_PATTERN.test(anchor) && !!document.getElementById(anchor);
    },
    anchorRules() {
      return [
        value => !value || this.$accordionStyle.ANCHOR_PATTERN.test(value) || this.$t('contentBlock.accordion.item.anchor.invalid'),
        value => !value || !this.usedAnchors.includes(value) || this.$t('contentBlock.error.duplicateAnchor'),
      ];
    },
  },
  watch: {
    answer() {
      // The editor edits the answer in the default language, which the translation field keeps among the others
      this.$refs.answerTranslation?.setValue(this.answer);
    },
  },
  methods: {
    open(item, groups, usedAnchors) {
      this.original = item || null;
      this.groups = groups || [];
      this.usedAnchors = usedAnchors || [];
      this.item = this.$accordionStyle.toEditedItem(item);
      // An item with no anchor gets the one of its heading, until its editor writes one
      this.anchorEdited = !!this.item.anchor;
      // The editor shows the answer in the default language only: another language's would be stored under it
      const defaultLanguage = this.$root.defaultLanguage?.replace?.('_', '-');
      this.answer = this.item.answer[defaultLanguage] || this.item.answer[this.$root.defaultLanguage] || null;
      this.$refs.drawer.open();
    },
    followHeading() {
      if (!this.anchorEdited && this.item) {
        const heading = this.$accordionStyle.getText(this.item.heading, this.$root.defaultLanguage, this.$root.language);
        this.item.anchor = this.$accordionStyle.toAnchor(heading, this.usedAnchors);
      }
    },
    apply() {
      if (!this.valid || !this.hasHeading || this.answerTooLong) {
        return;
      }
      this.$emit('apply', this.item, this.original);
      this.close();
    },
    close() {
      this.$refs.drawer.close();
    },
  },
};
</script>
