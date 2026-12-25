<!--
  This file is part of the Meeds project (https://meeds.io/).

  Copyright (C) 2026 Meeds Association contact@meeds.io

  This program is free software; you can redistribute it and/or
  modify it under the terms of the GNU Lesser General Public
  License as published by the Free Software Foundation; either
  version 3 of the License, or (at your option) any later version.
  This program is distributed in the hope that it will be useful,
  but WITHOUT ANY WARRANTY; without even the implied warranty of
  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
  Lesser General Public License for more details.

  You should have received a copy of the GNU Lesser General Public License
  along with this program; if not, write to the Free Software Foundation,
  Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
-->
<template>
  <!--
    The email holds what its editors wrote and the contents it lists: its frame runs
    no script and submits no form. It keeps the page's origin only for the page to read
    its height, never together with allow-scripts, which could lift the sandbox.
  -->
  <iframe
    ref="frame"
    :srcdoc="frameDocument"
    :title="$t('newsletters.campaign.frame', {0: newsletterName})"
    :style="{height: `${height}px`, visibility: visible ? 'visible' : 'hidden'}"
    sandbox="allow-same-origin allow-popups allow-popups-to-escape-sandbox"
    class="newsletterCampaignFrame d-block full-width no-border"
    @load="onLoad"></iframe>
</template>
<script>
import {toFrameDocument} from '../js/NewsletterCampaignPage.js';

export default {
  props: {
    html: {
      type: String,
      default: null,
    },
    newsletterName: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    height: 0,
    visible: false,
    observer: null,
  }),
  computed: {
    frameDocument() {
      return toFrameDocument(this.html);
    },
  },
  watch: {
    // Another campaign is loading
    frameDocument() {
      this.visible = false;
    },
  },
  beforeDestroy() {
    this.observer?.disconnect();
  },
  methods: {
    // Shown only while it holds the email: whatever else a frame would navigate to is not the campaign
    onLoad() {
      this.observer?.disconnect();
      const doc = this.$refs.frame.contentDocument;
      this.visible = doc?.URL === 'about:srcdoc';
      if (this.visible) {
        this.observer = new ResizeObserver(() => this.height = Math.ceil(doc.documentElement.getBoundingClientRect().height));
        this.observer.observe(doc.documentElement);
      }
    },
  },
};
</script>
