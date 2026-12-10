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
 * Moves a track of images, made of two copies of the same row, by one copy and starts again
 *
 * @param {Element} track the track to move
 * @param {object} options speed in pixels a second, getLength the width of one copy in pixels, isPaused whether the
 *          band is held where it is, isAtStart whether it is put back at its start and held there, rtl whether the
 *          page reads right to left
 * @returns {Function} stops the move
 */
export function scroll(track, {speed, getLength, isPaused, isAtStart, rtl}) {
  let frame = null;
  let last = null;
  let offset = 0;
  const step = now => {
    const length = getLength();
    if (isAtStart()) {
      if (offset) {
        offset = 0;
        track.style.transform = '';
      }
    } else if (last !== null && length > 0 && !isPaused()) {
      // A tab left in the background comes back with one long frame: it moves the band by a short one
      offset = (offset + speed * Math.min(now - last, 100) / 1000) % length;
      track.style.transform = `translateX(${rtl ? offset : -offset}px)`;
    }
    last = now;
    frame = window.requestAnimationFrame(step);
  };
  frame = window.requestAnimationFrame(step);
  return () => {
    window.cancelAnimationFrame(frame);
    track.style.transform = '';
  };
}
