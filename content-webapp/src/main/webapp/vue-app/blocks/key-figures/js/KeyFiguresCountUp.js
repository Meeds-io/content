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
// The count-up of a figure: from zero to its number, once, when it enters the screen

// How long a number takes to reach its value, in milliseconds
export const DURATION = 1500;

/**
 * @returns {boolean} whether the visitor asked their system for less motion: the numbers then show at once
 */
export function prefersReducedMotion() {
  return !!window.matchMedia?.('(prefers-reduced-motion: reduce)')?.matches;
}

/**
 * @param {number} target the number to reach
 * @param {number} elapsed the time since the count started, in milliseconds
 * @returns {number} the number to show: fast at first, slower as it nears its value
 */
export function getValue(target, elapsed) {
  const progress = Math.min(Math.max(elapsed / DURATION, 0), 1);
  return Math.round(target * (1 - Math.pow(1 - progress, 3)));
}

/**
 * Counts up to a number once its element enters the screen
 *
 * @param {Element} element the element of the figure
 * @param {number} target the number to reach
 * @param {Function} show called with each number to show, the target last
 * @returns {Function} stops the count, nothing shown after it; null when the number shows at once
 */
export function countUpWhenVisible(element, target, show) {
  if (!window.IntersectionObserver || !window.requestAnimationFrame || prefersReducedMotion()) {
    show(target);
    return null;
  }
  let frame = null;
  let start = null;
  let stopped = false;
  const step = time => {
    if (stopped) {
      return;
    }
    start = start ?? time;
    const elapsed = time - start;
    show(getValue(target, elapsed));
    frame = elapsed < DURATION ? window.requestAnimationFrame(step) : null;
  };
  const observer = new window.IntersectionObserver(entries => {
    if (entries.some(entry => entry.isIntersecting)) {
      observer.disconnect();
      frame = window.requestAnimationFrame(step);
    }
  });
  show(0);
  observer.observe(element);
  return () => {
    stopped = true;
    observer.disconnect();
    if (frame !== null) {
      window.cancelAnimationFrame(frame);
    }
  };
}
