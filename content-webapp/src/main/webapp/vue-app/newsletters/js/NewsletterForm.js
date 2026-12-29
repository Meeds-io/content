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

// The audience types under which groups or spaces are picked
const LISTED_AUDIENCE_TYPES = new Set(['GROUPS', 'SPACES']);

// The schedule the Sending step offers first: the one the stories give as their example
const DEFAULT_SCHEDULE = {frequency: 'WEEKLY', day: 5, time: '18:00', mode: 'AUTOMATIC'};

// The step that holds the field each refused value was typed in
const STEPS_OF_REFUSALS = {
  'newsletter.invalidName': 1,
  'newsletter.invalidEmailSubject': 1,
  'newsletter.addressNotAvailable': 1,
  'newsletter.invalidAudience': 2,
  'newsletter.invalidEmailAddress': 2,
};

/**
 * @returns {object} the form of a newsletter that holds nothing yet
 */
export function emptyForm() {
  return {name: '', emailSubject: '', audienceType: null, audience: [], emails: [], emailPending: false, sending: 'now', schedule: {...DEFAULT_SCHEDULE}};
}

/**
 * Each user reads a stored audience through their own choices: a platform
 * administrator picks spaces under Groups, and a space administrator manages
 * a Groups newsletter only when it holds spaces alone, which is Spaces.
 *
 * @param {object} newsletter a newsletter as the REST answers it, with its email addresses
 * @param {boolean} administrator whether the user is a platform administrator
 * @returns {object} the stepper's form: what a save sends, and whether the email field holds a text
 *          that is not added, which no save sends
 */
export function toForm(newsletter, administrator) {
  let audienceType = newsletter.audienceType;
  if (administrator && audienceType === 'SPACES') {
    audienceType = 'GROUPS';
  } else if (!administrator && audienceType === 'GROUPS' && newsletter.audience.every(row => row.kind === 'SPACE')) {
    audienceType = 'SPACES';
  }
  return {
    name: newsletter.name,
    emailSubject: newsletter.emailSubject,
    audienceType,
    audience: LISTED_AUDIENCE_TYPES.has(newsletter.audienceType) ? newsletter.audience.map(row => ({...row})) : [],
    emails: newsletter.emails.map(email => email.address),
    emailPending: false,
    // A scheduled newsletter opens on its schedule; any other on Send now, with the schedule the step offers first
    sending: newsletter.schedule ? 'schedule' : 'now',
    schedule: {...DEFAULT_SCHEDULE, ...(newsletter.schedule || {})},
  };
}

/**
 * @param {object} newsletter a stored newsletter, as the REST answers it
 * @returns {object} what it tells of its design: the template it was made from, whether it has one,
 *          and the template preselected while it has none
 */
export function toDesign(newsletter) {
  return {
    templateId: newsletter.templateId || null,
    hasDesign: !!newsletter.hasDesign,
    defaultTemplateId: newsletter.defaultTemplateId || null,
    // Whether the newsletter is scheduled as stored, and what the Sending step tells of a schedule
    scheduled: newsletter.status === 'SCHEDULED',
    timeZone: newsletter.timeZone || null,
    noticeMinutes: newsletter.noticeMinutes || null,
  };
}

/**
 * @param {object} form the stepper's form
 * @returns {object} its schedule as the server reads it
 */
export function toSchedule(form) {
  const schedule = form.schedule || {};
  return {frequency: schedule.frequency, day: Number(schedule.day), time: schedule.time, mode: schedule.mode};
}

/**
 * @param {number} day a day of the week, 1 for Monday to 7 for Sunday
 * @param {string} language the reader's language
 * @returns {string} its name
 */
export function weekdayName(day, language) {
  // The first of January 2024 is a Monday
  return new Intl.DateTimeFormat(language, {weekday: 'long', timeZone: 'UTC'}).format(new Date(Date.UTC(2024, 0, Number(day))));
}

/**
 * @param {string} time a time of the day, HH:mm
 * @param {string} language the reader's language
 * @returns {string} that time as the language writes it, in no other time zone than the one it is stored in
 */
export function timeLabel(time, language) {
  const [hours, minutes] = String(time || '').split(':').map(Number);
  if (!Number.isInteger(hours) || !Number.isInteger(minutes)) {
    return '';
  }
  return new Intl.DateTimeFormat(language, {hour: 'numeric', minute: '2-digit', timeZone: 'UTC'}).format(new Date(Date.UTC(2024, 0, 1, hours, minutes)));
}

/**
 * @param {object} schedule a newsletter's schedule
 * @param {string} language the reader's language
 * @param {Function} translate the labels' reader
 * @returns {string} when it is sent, as a row of the list tells it: 'Weekly, Friday at 6:00 PM', 'Monthly, day 31 at 9:00 AM'
 */
export function scheduleLabel(schedule, language, translate) {
  const monthly = schedule.frequency === 'MONTHLY';
  return translate(monthly ? 'newsletters.sending.monthly' : 'newsletters.sending.weekly', {
    0: monthly ? schedule.day : weekdayName(schedule.day, language),
    1: timeLabel(schedule.time, language),
  });
}

/**
 * @param {string} code what a refused template pick answered: a message code, else an HTTP status
 * @returns {string} the label that tells it
 */
export function pickRefusalKey(code) {
  switch (code) {
  case 'newsletter.invalidTemplate':
    return code;
  case '409':
    return 'newsletters.content.conflict';
  case '503':
    return 'newsletters.content.notReady';
  default:
    return 'newsletters.error';
  }
}

/**
 * @param {object} form the stepper's form
 * @returns {object} what a save sends: the groups and spaces picked only under Groups or Spaces
 */
export function toSave(form) {
  const listed = LISTED_AUDIENCE_TYPES.has(form.audienceType);
  return {
    name: form.name.trim(),
    emailSubject: form.emailSubject.trim(),
    audienceType: form.audienceType,
    audience: listed && form.audience.map(row => ({kind: row.kind, reference: row.reference})) || [],
    emailAddresses: form.emails,
  };
}

/**
 * @param {object} form the stepper's form, or its audience type and audience alone
 * @returns {boolean} whether it holds a choice of recipients, with a group or a space when the choice lists some
 */
export function hasAudience(form) {
  return !!form.audienceType && (!LISTED_AUDIENCE_TYPES.has(form.audienceType) || form.audience?.length > 0);
}

/**
 * @param {object} form the stepper's form
 * @returns {boolean} whether its Recipients step can be saved: it holds an audience, and its email
 *          field holds no text that is not added
 */
export function hasRecipients(form) {
  return hasAudience(form) && !form.emailPending;
}

/**
 * @param {string} code the message code of a refused save
 * @returns {number} the step to reopen for it, 0 when the code names no field
 */
export function stepOfRefusal(code) {
  return STEPS_OF_REFUSALS[code] || 0;
}

/**
 * @param {string} code what a refused opening of the page builder answered: an HTTP status
 * @returns {string} the label that tells it
 */
export function openRefusalKey(code) {
  switch (code) {
  case '409':
    return 'newsletters.content.builder.conflict';
  case '403':
    return 'newsletters.content.builder.notAllowed';
  case '503':
    return 'newsletters.content.builder.notReady';
  default:
    return 'newsletters.error';
  }
}

/**
 * @param {string} code what a refused sending answered: a message code, else an HTTP status
 * @returns {string} the label that tells it
 */
export function sendRefusalKey(code) {
  return ['newsletter.send.noDesign', 'newsletter.send.lastEditorNoLongerManages', 'newsletter.send.tryAgain'].includes(code)
    ? code : 'newsletters.error';
}

/**
 * @param {string} code what a refused approval, cancellation or deletion of a campaign answered: a
 *   message code, else an HTTP status
 * @returns {string} the label that tells it
 */
export function campaignRefusalKey(code) {
  return [
    'newsletter.campaign.notWaiting',
    'newsletter.campaign.notSent',
    'newsletter.contentChanged',
    'newsletter.campaign.lastEditorNoLongerManages',
    'newsletter.send.tryAgain',
  ].includes(code) ? code : 'newsletters.error';
}

/**
 * @param {string} text a text a user wrote
 * @returns {string} the text as HTML that shows it as written: for a message a component renders
 *   as HTML
 */
export function escapeHtml(text) {
  const element = document.createElement('div');
  element.textContent = text;
  return element.innerHTML;
}

/**
 * @returns {string} an id that names one click, so that asking twice for it does it once.
 *   crypto.randomUUID exists on a secure address only, which a platform served over http is not
 */
export function newRequestId() {
  return Array.from(window.crypto.getRandomValues(new Uint8Array(16)), byte => byte.toString(16).padStart(2, '0')).join('');
}

/**
 * @param {number} number a number
 * @returns {string} the number as the user's language writes it
 */
export function formatNumber(number) {
  return new Intl.NumberFormat(eXo.env.portal.language.replace('_', '-')).format(number);
}

/**
 * @param {string} date a day, as yyyy-MM-dd
 * @returns {number} its midnight where the user is: read as a date alone, it would be the day
 *   before for a user west of Greenwich
 */
export function toLocalTime(date) {
  const [year, month, day] = date.split('-').map(Number);
  return new Date(year, month - 1, day).getTime();
}

/** The step names a page address carries */
const STEPS = {settings: 1, recipients: 2, content: 3, sending: 4};

/**
 * @param {number} id the newsletter
 * @param {object} opening what the opening of the page builder answered
 * @param {string} from the path of the page the stepper is open on, where a Save returns
 * @returns {string} the address of the page builder on the draft that opening made
 */
export function builderUrl(id, opening, from) {
  const params = new URLSearchParams({
    nodeId: opening.nodeId,
    draftNodeId: opening.draftNodeId,
    mode: 'newsletter',
    newsletterId: id,
    opening: opening.opening,
  });
  if (from) {
    params.set('from', from);
  }
  return `${eXo.env.portal.context}/${eXo.env.portal.portalName}/layout-editor?${params.toString()}`;
}

/**
 * @param {string} path a page address's path
 * @returns {boolean} whether it is a path under this portal's context, any of its sites: a path a
 *   page address may carry and the page builder may go back to, never another web address. Its
 *   form is checked, not that it names a page, and it is taken only as the browser reads it, a
 *   path the browser would rewrite (a dot segment, plain or encoded) refused
 */
export function isPortalPath(path) {
  const context = eXo.env.portal.context;
  if (typeof path !== 'string' || !path.startsWith(`${context}/`) || /[\\:?#\s]|\/\//.test(path)) {
    return false;
  }
  const url = new URL(path, window.location.origin);
  return url.origin === window.location.origin && url.pathname === path;
}

/**
 * @param {number} id the newsletter
 * @param {string} step the name of the step to open
 * @param {string} from the path of the page the stepper was open on, the default site's
 *   Newsletters page when none, or not a page of this portal
 * @returns {string} the address of the Newsletters page with the newsletter's stepper open on that step
 */
export function stepperUrl(id, step, from) {
  const params = new URLSearchParams({newsletterId: id, step});
  const page = isPortalPath(from) ? from : `${eXo.env.portal.context}/${eXo.env.portal.metaPortalName}/newsletters`;
  return `${page}?${params.toString()}`;
}

/**
 * @param {string} search the query of a page address
 * @returns {object} the newsletter and the step it asks to open, null when it names no newsletter
 */
export function stepperOfUrl(search) {
  const params = new URLSearchParams(search);
  const newsletterId = Number(params.get('newsletterId'));
  return Number.isInteger(newsletterId) && newsletterId > 0
    ? {newsletterId, step: STEPS[params.get('step')] || 1}
    : null;
}
