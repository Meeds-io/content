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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
import {LIGHT_TEXT_COLOR, resolveColor} from '../../common/js/BlockColors.js';

export const DISPLAYS = ['dropdown', 'inline'];
export const LABELS = ['code', 'name'];
export const SHAPES = ['text', 'circle'];
export const DEFAULT_DISPLAY = 'dropdown';
export const DEFAULT_LABEL = 'name';
export const DEFAULT_SHAPE = 'text';
export const DEFAULT_BACKGROUND_COLOR = '#F0F0F0';
// A year, in seconds: how long a visitor's choice of language is kept for a site
export const CHOICE_MAX_AGE = 31536000;
// What the inline switcher is drawn on: the site's base background, then the top bar's background
export const TOP_BAR_BACKDROP = ['var(--allPagesBaseBackground, #ffffff)', 'var(--allPagesTopBarBackgroundColor, var(--allPagesBaseBackground, #ffffff))'];
// The same top bar once the page is scrolled, the shared top bar being sticky: its scroll color, its color when none
export const TOP_BAR_SCROLL_BACKDROP = ['var(--allPagesBaseBackground, #ffffff)', 'var(--allPagesTopBarBackgroundScrollColor, var(--allPagesTopBarBackgroundColor, var(--allPagesBaseBackground, #ffffff)))'];

/**
 * @param {Element} element an element of the application, the page's root when none
 * @returns {string[]} the colors of the top bar the inline switcher is drawn on, before and after the page is
 *   scrolled, as hex colors
 */
export function getTopBarColors(element) {
  return [TOP_BAR_BACKDROP, TOP_BAR_SCROLL_BACKDROP].map(backdrop => resolveColor(backdrop, element) || LIGHT_TEXT_COLOR);
}

/**
 * @param {string} language a language as the platform names it, 'fr', 'pt_BR' or 'pt-BR'
 * @returns {string} its name as a page address and a lang attribute carry it, 'pt-BR'
 */
export function toLanguageName(language) {
  return language && String(language).trim().replace('_', '-') || null;
}

/**
 * @param {string} language a language name
 * @returns {string} its code as a switcher shows it, 'FR' or 'PT-BR'
 */
export function getLanguageCode(language) {
  return toLanguageName(language)?.toUpperCase?.() || '';
}

/**
 * @param {string} language a language name
 * @param {string} fallback the label to use when the browser can't name the language
 * @returns {string} the name of the language in that language, 'Français'
 */
export function getLanguageLabel(language, fallback) {
  const name = toLanguageName(language);
  try {
    const label = new Intl.DisplayNames([name], {type: 'language'}).of(name);
    if (label && label !== name) {
      return `${label.charAt(0).toLocaleUpperCase(name)}${label.slice(1)}`;
    }
  } catch (e) {
    // A language the browser doesn't know keeps the name the platform gives it
  }
  return fallback || getLanguageCode(name);
}

/**
 * @param {object} settings the stored settings of a switcher
 * @returns {Array} the names of the languages the switcher offers, in its order: those the site offers when
 *          the page knows them, as a site keeps only the languages the platform still has
 */
export function getLanguages(settings) {
  const languages = (settings?.languages || []).map(toLanguageName).filter(Boolean);
  const siteLanguages = (eXo.env.portal.siteLanguages || []).map(toLanguageName);
  return siteLanguages.length ? languages.filter(language => siteLanguages.includes(language)) : languages;
}

/**
 * @param {Array} languages the names of the languages a switcher offers
 * @returns {string} the one the page is shown in, null when it is none of them
 */
export function getCurrentLanguage(languages) {
  const pageLanguage = toLanguageName(eXo.env.portal.siteLanguage || document.documentElement.lang || eXo.env.portal.language);
  return languages.find(language => language === pageLanguage)
    || languages.find(language => language.split('-')[0] === pageLanguage?.split?.('-')?.[0])
    || null;
}

/**
 * @param {string} language the name of a language the site offers
 * @returns {string} the address of the current page in that language: the one the page's head names for it,
 *          else the page's address with the language as its first segment
 */
export function getLanguageUrl(language) {
  const alternate = Array.from(document.querySelectorAll('link[rel="alternate"][hreflang]'))
    .find(link => link.getAttribute('hreflang') === language);
  if (alternate?.href) {
    return `${alternate.href}${window.location.search}${window.location.hash}`;
  }
  const context = eXo.env.portal.context;
  const path = window.location.pathname.substring(context.length);
  const segments = path.split('/').filter(Boolean);
  const names = (eXo.env.portal.siteLanguages || []).map(toLanguageName);
  if (segments.length && (names.includes(toLanguageName(segments[0])) || segments[0] === eXo.env.portal.language)) {
    segments.shift();
  }
  return `${context}/${language}/${segments.join('/')}${window.location.search}${window.location.hash}`;
}

/**
 * Keeps the visitor's choice of a language for this site, in this browser. The page's address then carries the
 * language: the choice is what a later visit without a language in its address is shown in.
 *
 * @param {string} language the name of the chosen language
 * @returns {boolean} true when the choice is kept: the page names where its site keeps it
 */
export function keepChoice(language) {
  const cookieName = eXo.env.portal.siteLocaleCookieName;
  if (!cookieName || !language) {
    return false;
  }
  document.cookie = `${cookieName}=${encodeURIComponent(language)}; path=/; max-age=${CHOICE_MAX_AGE}; SameSite=Lax`;
  return true;
}

/**
 * @returns {string} the name of the site's default language, which a switcher always offers
 */
export function getSiteDefaultLanguage() {
  return toLanguageName(eXo.env.portal.siteDefaultLanguage || eXo.env.portal.defaultLanguage);
}

/**
 * @param {object} settings the stored settings of a switcher
 * @param {object} platformLanguages the platform's languages: the name the platform gives each, by language
 * @returns {object} the settings a drawer edits: every language of the platform as a row, the offered ones first
 *          in their order, the site's default language always offered
 */
export function toEditedSettings(settings, platformLanguages) {
  const siteDefault = getSiteDefaultLanguage();
  const labels = {};
  Object.keys(platformLanguages || {}).forEach(language => labels[toLanguageName(language)] = platformLanguages[language]);
  const known = Object.keys(labels);
  const offered = (settings?.languages || []).map(toLanguageName).filter(language => known.includes(language));
  if (siteDefault && known.includes(siteDefault) && !offered.includes(siteDefault)) {
    offered.unshift(siteDefault);
  }
  const toRow = language => ({
    id: language,
    label: getLanguageLabel(language, labels[language]),
    selected: offered.includes(language),
    locked: language === siteDefault,
  });
  return {
    languages: [...offered, ...known.filter(language => !offered.includes(language))].map(toRow),
    display: DISPLAYS.includes(settings?.display) ? settings.display : DEFAULT_DISPLAY,
    label: LABELS.includes(settings?.label) ? settings.label : DEFAULT_LABEL,
    shape: SHAPES.includes(settings?.shape) ? settings.shape : DEFAULT_SHAPE,
    backgroundColor: settings?.backgroundColor || null,
    selectedColor: settings?.selectedColor || null,
  };
}

/**
 * @param {object} settings the settings a drawer edits
 * @returns {object} the settings to store: the offered languages only, in the order of their rows
 */
export function toStoredSettings(settings) {
  return {
    languages: (settings?.languages || []).filter(language => language.selected).map(language => language.id),
    display: settings?.display || DEFAULT_DISPLAY,
    label: settings?.label || DEFAULT_LABEL,
    shape: settings?.shape || DEFAULT_SHAPE,
    backgroundColor: settings?.backgroundColor || null,
    selectedColor: settings?.selectedColor || null,
  };
}

/**
 * @returns {Promise} the platform's languages: the name the platform gives each, by language
 */
export function getPlatformLanguages() {
  return fetch(`${eXo.env.portal.context}/${eXo.env.portal.rest}/social/translations/configuration`, {
    method: 'GET',
    credentials: 'include',
  }).then(resp => {
    if (resp?.ok) {
      return resp.json();
    } else {
      throw new Error('Error retrieving the platform languages');
    }
  }).then(configuration => configuration?.supportedLanguages || {});
}
