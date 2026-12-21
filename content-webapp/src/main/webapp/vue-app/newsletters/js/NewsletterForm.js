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
  return {name: '', emailSubject: '', audienceType: null, audience: [], emails: [], emailPending: false};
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
  };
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
