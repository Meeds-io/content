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
// The scrolling band: a row of images that moves by itself, with no request to the server but for its images

/**
 * @returns {boolean} whether the visitor asked their system for reduced motion
 */
export function prefersReducedMotion() {
  return !!window.matchMedia?.('(prefers-reduced-motion: reduce)')?.matches;
}

/**
 * @returns {boolean} whether the band can move by itself here
 */
export function canScroll() {
  return !!window.requestAnimationFrame && !prefersReducedMotion();
}

/**
 * Scrolls a band whose track holds two copies of the same row of images, by one copy, and starts again. The band is
 * scrolled as a visitor would scroll it, so that what the browser scrolls to show a focused link is kept
 *
 * @param {Element} band the band to scroll: it hides what goes over its width
 * @param {object} options speed in pixels a second, getLength the width of one copy in pixels, isPaused whether the
 *          band is held where it is, rtl whether the page reads right to left
 * @returns {Function} stops the scroll
 */
export function scroll(band, {speed, getLength, isPaused, rtl}) {
  let frame = null;
  let last = null;
  let offset = 0;
  const step = now => {
    const length = getLength();
    if (last !== null && length > 0) {
      // Where the band is, when something else scrolled it: the browser showing a focused link. A page that reads
      // right to left counts its scroll down from zero
      const scrolled = Math.abs(band.scrollLeft);
      if (Math.abs(scrolled - offset) > 1) {
        offset = scrolled % length;
      }
      if (!isPaused()) {
        // A tab left in the background comes back with one long frame: it moves the band by a short one
        offset = (offset + speed * Math.min(now - last, 100) / 1000) % length;
        band.scrollLeft = rtl ? -offset : offset;
      }
    }
    last = now;
    frame = window.requestAnimationFrame(step);
  };
  frame = window.requestAnimationFrame(step);
  return () => window.cancelAnimationFrame(frame);
}
