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
  <v-stepper-step
    :step="step"
    :complete="current > step"
    :editable="editable"
    :aria-current="current === step && 'step' || null"
    :aria-disabled="editable && 'false' || 'true'"
    class="newsletterStep ma-4 pa-0"
    edit-icon="$complete"
    role="button"
    tabindex="0"
    @keydown.native.enter.prevent="$event.currentTarget.click()"
    @keydown.native.space.prevent="$event.currentTarget.click()">
    <slot></slot>
  </v-stepper-step>
</template>
<script>
// Vuetify renders the header of a step as a div with a click listener: the keyboard neither reaches
// it nor opens it. This header takes the focus, is announced as a button with the step that is open,
// and turns Enter and Space into the click Vuetify listens to, which opens the step when it is editable
export default {
  props: {
    step: {
      type: Number,
      required: true,
    },
    current: {
      type: Number,
      default: 0,
    },
    editable: {
      type: Boolean,
      default: false,
    },
  },
};
</script>
