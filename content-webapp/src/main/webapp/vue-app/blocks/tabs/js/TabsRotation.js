/*
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */

// How often the rotation measures the time played, in milliseconds
const TICK = 100;

/**
 * The automatic rotation of the tabs: the component gives `rotating` (whether its tabs rotate), `duration` (the time
 * per tab, in milliseconds) and `next()` (selects the next tab, and resets `elapsed`). The rotation stops while the
 * pointer is over the tabs or the keyboard focus is in them, when the visitor pauses it, while the component says that
 * its visitor watches the video of the selected tab (`videoInUse`), and while an element of the page fills the screen.
 */
export default {
  data: () => ({
    // The time the selected tab has played, in milliseconds
    elapsed: 0,
    paused: false,
    hovered: false,
    focused: false,
    // Whether the video of the selected tab runs, or is paused under the pointer
    videoInUse: false,
    reducedMotion: false,
    reducedMotionQuery: null,
    timer: null,
    lastTick: 0,
  }),
  computed: {
    running() {
      return this.rotating && !this.paused && !this.hovered && !this.focused && !this.videoInUse;
    },
    progress() {
      return this.duration > 0 ? Math.min(1, this.elapsed / this.duration) : 0;
    },
  },
  watch: {
    videoInUse() {
      // A tab whose video ended or was paused is given its whole time again
      this.elapsed = 0;
    },
    rotating() {
      this.updateTimer();
    },
  },
  mounted() {
    this.reducedMotionQuery = window.matchMedia?.('(prefers-reduced-motion: reduce)') || null;
    this.reducedMotion = !!this.reducedMotionQuery?.matches;
    this.reducedMotionQuery?.addEventListener?.('change', this.updateReducedMotion);
    this.updateTimer();
  },
  beforeDestroy() {
    this.reducedMotionQuery?.removeEventListener?.('change', this.updateReducedMotion);
    this.stopTimer();
  },
  methods: {
    togglePause() {
      this.paused = !this.paused;
    },
    enterFocus(event) {
      // Only a focus the browser shows stops the rotation: a click focuses a tab in Chrome, and the focus stays there
      // once the pointer leaves, where the rotation restarts from the clicked tab
      let visible = true;
      try {
        visible = event.target.matches(':focus-visible');
      } catch (e) {
        // A browser that does not know the selector shows every focus
      }
      this.focused = visible;
    },
    leaveFocus(event) {
      // The focus moving between the tabs and the pause button stays in them
      if (!event.currentTarget.contains(event.relatedTarget)) {
        this.focused = false;
      }
    },
    updateReducedMotion() {
      this.reducedMotion = !!this.reducedMotionQuery?.matches;
    },
    updateTimer() {
      if (this.rotating && !this.timer) {
        this.lastTick = Date.now();
        this.timer = window.setInterval(this.tick, TICK);
      } else if (!this.rotating) {
        this.stopTimer();
      }
    },
    stopTimer() {
      if (this.timer) {
        window.clearInterval(this.timer);
        this.timer = null;
      }
    },
    tick() {
      const now = Date.now();
      // A hidden page throttles the timer: the time it was hidden does not count,
      // nor does the time a video fills the screen, paused included: leaving its tab would take it away
      if (this.running && !document.hidden && !document.fullscreenElement) {
        this.elapsed += Math.min(now - this.lastTick, TICK * 2);
        if (this.elapsed >= this.duration) {
          this.next();
        }
      }
      this.lastTick = now;
    },
  },
};
