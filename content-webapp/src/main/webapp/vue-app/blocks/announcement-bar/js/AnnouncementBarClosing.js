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
// What a visitor closed, per bar: the time the bar was last changed and, per language it was read in, its message
const STORAGE_PREFIX = 'content-announcement-bar-closed-';

/**
 * Keeps in the visitor's browser that a bar is closed
 *
 * @param {string} name the name of the bar's block
 * @param {string} language the language the message is read in
 * @param {string} message the message closed
 * @param {number} lastModified the time the bar was last changed
 * @returns {void}
 */
export function close(name, language, message, lastModified) {
  const closed = getClosed(name);
  const messages = closed?.lastModified === lastModified ? closed.messages : {};
  write(name, {lastModified, messages: {...messages, [language]: message}});
}

/**
 * @param {string} name the name of the bar's block
 * @param {string} language the language the message is read in
 * @param {string} message the message to show
 * @param {number} lastModified the time the bar was last changed
 * @returns {boolean} true when the visitor closed this message: another setting of the bar, or the language it is
 *          read in, may have changed since. After both, the bar shows again: the browser only gets the message in the
 *          language it is read in, and can't tell that it is the one closed in another
 */
export function isClosed(name, language, message, lastModified) {
  const closed = getClosed(name);
  if (!closed) {
    return false;
  }
  const isSame = closed.messages[language] === message || closed.lastModified === lastModified;
  if (isSame && closed.messages[language] !== message) {
    // Read in this language for the first time since it was closed: remembered for the next change of the bar
    write(name, {...closed, messages: {...closed.messages, [language]: message}});
  }
  return isSame;
}

function getClosed(name) {
  try {
    const closed = JSON.parse(window.localStorage.getItem(STORAGE_PREFIX + name));
    return closed?.messages ? closed : null;
  } catch (e) {
    // The browser refuses its storage, or what it holds isn't readable: the bar shows
    return null;
  }
}

function write(name, closed) {
  try {
    window.localStorage.setItem(STORAGE_PREFIX + name, JSON.stringify(closed));
  } catch (e) {
    // The browser refuses its storage: the bar is closed until the page is loaded again
  }
}
