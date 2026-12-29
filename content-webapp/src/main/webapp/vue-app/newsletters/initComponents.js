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
import NewslettersApp from './components/NewslettersApp.vue';
import NewsletterItemMenu from './components/NewsletterItemMenu.vue';
import NewsletterCampaignDecision from './components/NewsletterCampaignDecision.vue';
import NewsletterDeletion from './components/NewsletterDeletion.vue';
import NewsletterDeleteDialog from './components/NewsletterDeleteDialog.vue';
import NewsletterTestDialog from './components/NewsletterTestDialog.vue';
import NewsletterFilterDrawer from './components/drawer/NewsletterFilterDrawer.vue';
import NewsletterDrawer from './components/drawer/NewsletterDrawer.vue';
import NewsletterStepper from './components/drawer/NewsletterStepper.vue';
import NewsletterStepHeader from './components/drawer/NewsletterStepHeader.vue';
import NewsletterSettingsStep from './components/drawer/NewsletterSettingsStep.vue';
import NewsletterRecipientsStep from './components/drawer/NewsletterRecipientsStep.vue';
import NewsletterContentStep from './components/drawer/NewsletterContentStep.vue';
import NewsletterSendingStep from './components/drawer/NewsletterSendingStep.vue';
import NewsletterAudiencePicker from './components/drawer/NewsletterAudiencePicker.vue';
import NewsletterEmailsInput from './components/drawer/NewsletterEmailsInput.vue';

const components = {
  'newsletters-app': NewslettersApp,
  'newsletter-item-menu': NewsletterItemMenu,
  'newsletter-campaign-decision': NewsletterCampaignDecision,
  'newsletter-deletion': NewsletterDeletion,
  'newsletter-delete-dialog': NewsletterDeleteDialog,
  'newsletter-test-dialog': NewsletterTestDialog,
  'newsletter-filter-drawer': NewsletterFilterDrawer,
  'newsletter-drawer': NewsletterDrawer,
  'newsletter-stepper': NewsletterStepper,
  'newsletter-step-header': NewsletterStepHeader,
  'newsletter-settings-step': NewsletterSettingsStep,
  'newsletter-recipients-step': NewsletterRecipientsStep,
  'newsletter-content-step': NewsletterContentStep,
  'newsletter-sending-step': NewsletterSendingStep,
  'newsletter-audience-picker': NewsletterAudiencePicker,
  'newsletter-emails-input': NewsletterEmailsInput,
};

for (const key in components) {
  Vue.component(key, components[key]);
}
