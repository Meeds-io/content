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

// How an image replaces the shown one in the frame: it fades, or it slides along the line

// The time an image takes to replace the shown one, in milliseconds
export const DURATION = 500;

function place(element, sliding, shown, offset) {
  if (sliding) {
    element.style.transform = `translateX(${shown ? 0 : offset}%)`;
  } else {
    element.style.opacity = shown ? 1 : 0;
  }
}

// Puts an image where it comes from, before it shows: `offset` is the side it comes from, as a share of the frame's
// width, when it slides
export function prepare(element, sliding, offset) {
  element.style.transition = 'none';
  place(element, sliding, false, offset);
}

// Moves an image into the frame (`shown`) or out of it, to the side `offset` when it slides, then calls `done`
export function move(element, sliding, shown, offset, done) {
  // The browser lays the image out where it starts from before it moves
  element.getBoundingClientRect();
  element.style.transition = `${sliding ? 'transform' : 'opacity'} ${DURATION}ms ease`;
  place(element, sliding, shown, offset);
  window.setTimeout(done, DURATION);
}
