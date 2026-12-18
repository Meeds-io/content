/*
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
// The rule of ApplicationSettingsUtils#toUrl (content-service): an http(s)
// URL whose host labels are letters and digits with inner hyphens, or a path
// of the platform, ending with a character a link keeps
const PATH_CHAR = '[!#$%&\'()*+,\\-./\\d:;=?@\\[\\]^_a-z{|}~]';
const URL_PATTERN = new RegExp(`^(?:https?://([a-z\\d.-]+)(?::\\d{1,5})?(/${PATH_CHAR}*)?|(\\.?/${PATH_CHAR}*))$`, 'i');
const HOST_LABEL = /^[a-z\d](?:[a-z\d-]{0,61}[a-z\d])?$/i;
const LAST_CHARS = '#$%&\'(*+-/=@[_{|~';

function isLinkedLastChar(url) {
  const last = url.charAt(url.length - 1);
  if (/[\p{L}\p{N}]/u.test(last) || LAST_CHARS.includes(last)) {
    return true;
  }
  const closer = ')]}'.indexOf(last);
  const count = character => url.split(character).length - 1;
  return closer >= 0 && count('([{'.charAt(closer)) >= count(last);
}

export function isUrl(value) {
  const url = (value || '').trim();
  if (!url || url.length > 2000) {
    return false;
  }
  const match = URL_PATTERN.exec(url);
  if (!match) {
    return false;
  }
  const host = match[1];
  if (host && (host.length > 253 || host.split('.').some(label => !HOST_LABEL.test(label)))) {
    return false;
  }
  const path = host ? match[2] : match[3];
  return !path || isLinkedLastChar(url);
}
