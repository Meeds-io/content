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
  <component
    :is="wholeCard ? 'a' : 'div'"
    :href="wholeCard ? card.url : null"
    :target="wholeCard ? target : null"
    :rel="wholeCard && target === '_blank' ? 'noopener noreferrer' : null"
    :style="cardStyle"
    :class="{'elevation-2': shadow, 'block-cards-grid-card-link': wholeCard}"
    class="block-cards-grid-card d-flex flex-column flex-grow-1 overflow-hidden text-decoration-none">
    <div
      v-if="hasImage"
      class="block-cards-grid-card-image position-relative"
      style="aspect-ratio: 16 / 9;">
      <img
        v-if="imageUrl"
        :src="imageUrl"
        :alt="card.image.altText || ''"
        :style="{'object-fit': settings.imageFit || 'cover'}"
        class="d-block"
        style="width: 100%; height: 100%;"
        loading="lazy">
      <div
        v-else
        class="block-cards-grid-card-image-icon d-flex align-center justify-center"
        style="width: 100%; height: 100%;">
        <!-- In the card's text color, as its texts: the accent color is the badge icon's and the button's -->
        <v-icon :style="{color: cardStyle.color}" size="48">{{ card.imageIcon }}</v-icon>
      </div>
      <v-icon
        v-if="card.badgeIcon"
        :style="badgeStyle"
        class="block-cards-grid-card-badge position-absolute pa-2 rounded-circle"
        style="bottom: 8px; inset-inline-start: 16px;"
        size="20">
        {{ card.badgeIcon }}
      </v-icon>
    </div>
    <div class="block-cards-grid-card-body d-flex flex-column flex-grow-1 pa-4">
      <v-icon
        v-if="card.badgeIcon && !hasImage"
        :style="{color: accentColor}"
        class="block-cards-grid-card-badge align-self-start mb-3"
        size="24">
        {{ card.badgeIcon }}
      </v-icon>
      <div
        v-if="card.topic"
        :style="labelStyle"
        class="block-cards-grid-card-topic text-subtitle-2 mb-1">
        {{ card.topic }}
      </div>
      <div
        v-if="card.name"
        :style="labelStyle"
        class="block-cards-grid-card-name text-h6 font-weight-bold mb-1">
        {{ card.name }}
      </div>
      <div
        v-if="card.subtitle"
        :style="labelStyle"
        class="block-cards-grid-card-subtitle text-body-2">
        {{ card.subtitle }}
      </div>
      <div
        v-if="hasButton"
        class="block-cards-grid-card-footer mt-auto pt-4">
        <span
          v-if="wholeCard"
          :style="buttonStyle"
          class="btn block-cards-grid-card-button">
          {{ card.buttonLabel }}
        </span>
        <a
          v-else
          :href="card.url"
          :target="target"
          :rel="target === '_blank' ? 'noopener noreferrer' : null"
          :style="buttonStyle"
          class="btn block-cards-grid-card-button">
          {{ card.buttonLabel }}
        </a>
      </div>
    </div>
  </component>
</template>
<script>
export default {
  props: {
    card: {
      type: Object,
      default: null,
    },
    settings: {
      type: Object,
      default: null,
    },
    name: {
      type: String,
      default: null,
    },
  },
  computed: {
    shadow() {
      // A block saved by another writer than the drawer may hold no shadow: it shows the drawer's default
      return this.settings?.shadow ?? this.$cardsGridStyle.DEFAULTS.shadow;
    },
    // A card with no link shows no button and is not clickable
    hasLink() {
      return !!this.card?.url;
    },
    wholeCard() {
      return this.hasLink && this.settings?.clickable !== 'button';
    },
    hasButton() {
      return this.hasLink && !!this.card?.buttonLabel;
    },
    target() {
      return this.$cardsGridStyle.getTarget(this.card);
    },
    imageUrl() {
      return this.card?.image?.fileId && this.$cardsGridStyle.getImageUrl(this.name, this.card.image.fileId);
    },
    // The card's image: an uploaded image, else an icon of the library
    hasImage() {
      return !!this.imageUrl || !!this.card?.imageIcon;
    },
    accentColor() {
      return this.$cardsGridStyle.getAccentColor(this.card);
    },
    cardStyle() {
      return {
        'border-radius': this.$cardsGridStyle.getRadius(this.settings?.radius),
        'background-color': this.$cardsGridStyle.CARD_BACKGROUND,
        // Its texts take the label color, else the platform's text one, a whole-card link included
        'color': this.settings?.labelColor || this.$cardsGridStyle.CARD_TEXT_COLOR,
      };
    },
    labelStyle() {
      return this.settings?.labelColor ? {color: this.settings.labelColor} : null;
    },
    badgeStyle() {
      return {'background-color': this.accentColor, 'color': this.$blockColors.getReadableTextColor(this.accentColor)};
    },
    buttonStyle() {
      return {'background-color': this.accentColor, 'border-color': this.accentColor, 'color': this.$blockColors.getReadableTextColor(this.accentColor)};
    },
  },
};
</script>
