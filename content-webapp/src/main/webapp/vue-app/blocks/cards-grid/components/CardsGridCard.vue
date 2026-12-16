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
        <!-- In the platform's text color: the accent color is the badge's and the button's -->
        <v-icon :style="{color: cardStyle.color}" size="48">{{ card.imageIcon }}</v-icon>
      </div>
      <div
        v-if="hasBadge"
        :style="badgeStyle"
        class="block-cards-grid-card-badge position-absolute d-flex align-center justify-center border-radius"
        style="width: 48px; height: 48px; bottom: -24px; inset-inline-start: 16px;">
        <img
          v-if="badgeImageUrl"
          :src="badgeImageUrl"
          class="block-cards-grid-card-badge-image"
          style="width: 24px; height: 24px; object-fit: contain;"
          alt=""
          loading="lazy">
        <v-icon
          v-else
          :style="{color: badgeStyle.color}"
          size="20">
          {{ card.badgeIcon }}
        </v-icon>
      </div>
    </div>
    <div
      :class="hasBadge && hasImage ? 'pt-9' : 'pt-4'"
      class="block-cards-grid-card-body d-flex flex-column flex-grow-1 px-4 pb-4">
      <div
        v-if="hasBadge && !hasImage"
        :style="badgeStyle"
        class="block-cards-grid-card-badge d-flex align-center justify-center align-self-start border-radius mb-3"
        style="width: 48px; height: 48px;">
        <img
          v-if="badgeImageUrl"
          :src="badgeImageUrl"
          class="block-cards-grid-card-badge-image"
          style="width: 24px; height: 24px; object-fit: contain;"
          alt=""
          loading="lazy">
        <v-icon
          v-else
          :style="{color: badgeStyle.color}"
          size="20">
          {{ card.badgeIcon }}
        </v-icon>
      </div>
      <div
        v-if="card.topic"
        class="block-cards-grid-card-topic text-subtitle mb-1">
        {{ card.topic }}
      </div>
      <div
        v-if="card.name"
        class="block-cards-grid-card-name text-title mb-1">
        {{ card.name }}
      </div>
      <div
        v-if="card.subtitle"
        class="block-cards-grid-card-subtitle text-body">
        {{ card.subtitle }}
      </div>
      <div
        v-if="hasButton"
        class="block-cards-grid-card-footer mt-auto pt-4">
        <span
          v-if="wholeCard"
          :style="buttonStyle"
          :title="card.buttonLabel"
          class="btn block-cards-grid-card-button d-inline-block text-truncate font-weight-bold align-top">
          {{ card.buttonLabel }}
        </span>
        <a
          v-else
          :href="card.url"
          :target="target"
          :rel="target === '_blank' ? 'noopener noreferrer' : null"
          :style="buttonStyle"
          :title="card.buttonLabel"
          class="btn block-cards-grid-card-button d-inline-block text-truncate font-weight-bold align-top">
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
    badgeImageUrl() {
      return this.card?.badgeImage?.fileId && this.$cardsGridStyle.getImageUrl(this.name, this.card.badgeImage.fileId);
    },
    // The card's badge: an uploaded image, else an icon of the library
    hasBadge() {
      return !!this.badgeImageUrl || !!this.card?.badgeIcon;
    },
    accentColor() {
      return this.$cardsGridStyle.getAccentColor(this.card);
    },
    cardStyle() {
      return {
        'border-radius': this.$cardsGridStyle.getRadius(this.settings?.radius),
        'background-color': this.$cardsGridStyle.CARD_BACKGROUND,
        // A whole-card link takes the platform's text color
        'color': this.$cardsGridStyle.CARD_TEXT_COLOR,
      };
    },
    readableColor() {
      return this.$blockColors.getReadableTextColor(this.accentColor);
    },
    badgeStyle() {
      return {'background-color': this.accentColor, 'color': this.readableColor};
    },
    buttonStyle() {
      // Important: the skin's hover and focus color of a button is important too
      return {'background-color': this.accentColor, 'border-color': this.accentColor, 'color': `${this.readableColor} !important`, 'max-width': '100%'};
    },
  },
};
</script>
