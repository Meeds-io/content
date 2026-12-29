<!--
This file is part of the Meeds project (https://meeds.io/).

Copyright (C) 2026 Meeds Association contact@meeds.io

This program is free software; you can redistribute it and/or
modify it under the terms of the GNU Lesser General Public
License as published by the Free Software Foundation; either
version 3 of the License, or (at your option) any later version.
This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
Lesser General Public License for more details.

You should have received a copy of the GNU Lesser General Public License
along with this program; if not, write to the Free Software Foundation,
Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
-->
<template>
  <exo-drawer
    id="newsletterDrawer"
    ref="drawer"
    v-model="drawer"
    :loading="loading"
    allow-expand
    right
    @closed="reset">
    <template #title>
      {{ adding && $t('newsletters.drawer.add') || $t('newsletters.drawer.edit') }}
    </template>
    <template #content>
      <newsletter-stepper
        v-if="drawer && !loading"
        ref="stepper"
        :step.sync="step"
        :form="form"
        :design="design"
        :errors="errors"
        :saving="saving"
        :settings-valid="settingsValid"
        :created="!!newsletterId"
        :replace-asked="replaceAsked"
        :replace-asked-by-builder="openAfterPick"
        :take-over-asked="takeOverAsked"
        :locked-by="lockedBy"
        @change="form = {...form, ...$event}"
        @continue-content="continueContent"
        @replace="pick($event, true, openAfterPick)"
        @open-builder="openBuilder(false, $event)"
        @take-over="openBuilder(true)"
        @send-test="sendTest"
        @next="next" />
      <newsletter-test-dialog ref="testDialog" :newsletter-id="newsletterId" />
      <exo-confirm-dialog
        ref="sendDialog"
        :title="$t('newsletters.send.title')"
        :message="sendMessage"
        :ok-label="$t('newsletters.send.confirm')"
        :cancel-label="$t('newsletters.button.cancel')"
        content-class="newsletterSendDialog"
        @dialog-opened="returnFocusToSend"
        @ok="sendNow" />
    </template>
    <template #footer>
      <div class="d-flex">
        <v-spacer />
        <v-btn
          id="newsletterCancelButton"
          :disabled="saving"
          class="btn me-2"
          @click="$refs.drawer.close()">
          {{ $t('newsletters.button.cancel') }}
        </v-btn>
        <v-btn
          id="newsletterSendingButton"
          :disabled="saving || step !== 4 || !newsletterId || !design.hasDesign"
          class="btn btn-primary"
          @click="scheduling ? askToSchedule() : askToSend()">
          {{ scheduling ? $t('newsletters.button.schedule') : $t('newsletters.button.send') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
import {emptyForm, escapeHtml, formatNumber, newRequestId, toForm, toDesign, toSave, toSchedule, scheduleLabel, hasRecipients, stepOfRefusal, pickRefusalKey, openRefusalKey, sendRefusalKey, builderUrl} from '../../js/NewsletterForm.js';

export default {
  data: () => ({
    drawer: false,
    loading: false,
    saving: false,
    adding: false,
    uses: 0,
    step: 0,
    newsletterId: null,
    campaignsSkipped: false,
    form: {},
    design: {},
    replaceAsked: 0,
    takeOverAsked: 0,
    lockedBy: null,
    // The opening of the lock the take-over question is about: a confirmation takes over that one alone
    lockedOpening: null,
    // Whether the replace confirmation was asked by "Open the page builder", which opens once replaced
    openAfterPick: false,
    // Set once the page goes to the builder: nothing unlocks the stepper any more
    leaving: false,
    errors: {},
    // How many recipients the confirmation tells
    recipientsCount: 0,
    // What the newsletter's Activity Lists would list that the confirmation warns of, if anything
    contentWarning: null,
    // Names the sending asked for: confirmed again after an answer that was lost, it sends no second campaign
    sendRequestId: null,
    // What that sending was asked to send, as this stepper holds it: changed since, another one is asked for
    sendAsked: null,
  }),
  computed: {
    settingsValid() {
      return !!this.form.name?.trim() && !!this.form.emailSubject?.trim();
    },
    recipientsValid() {
      return hasRecipients(this.form);
    },
    // The button of the last step follows the Sending step's choice
    scheduling() {
      return this.form.sending === 'schedule';
    },
    // The dialog renders its message as HTML: the name is text. The newsletter is sent whatever its Activity
    // Lists list: the confirmation warns of it. Sent now, a scheduled newsletter is no longer scheduled: the
    // confirmation says so
    sendMessage() {
      const name = escapeHtml(this.form.name?.trim() || '');
      let message;
      if (this.form.audienceType === 'PUBLIC' && !this.recipientsCount) {
        message = this.$t('newsletters.send.publish', {0: name});
      } else if (this.recipientsCount === 1) {
        message = this.$t('newsletters.send.messageOne', {0: name});
      } else {
        message = this.$t('newsletters.send.message', {0: name, 1: formatNumber(this.recipientsCount)});
      }
      const warningKey = this.contentWarning && `newsletters.send.warning.${this.contentWarning}`;
      const warning = warningKey && this.$te(warningKey) ? this.$t(warningKey, {0: name}) : null;
      const scheduleEnds = this.design.scheduled ? this.$t('newsletters.send.scheduleEnds') : null;
      return [message, warning, scheduleEnds].filter(Boolean).join(' ');
    },
  },
  created() {
    // By newsletter id: settled once every save of that newsletter sent so far is answered, whichever
    // use of the drawer sent it
    this.saves = {};
  },
  methods: {
    // The read waits for the saves of that newsletter still running: closed during a save and opened
    // again on the same newsletter, the drawer never shows it as it was before that save
    open(newsletterId, step) {
      this.reset();
      const use = this.uses;
      this.newsletterId = newsletterId || null;
      this.adding = !newsletterId;
      this.$refs.drawer.open();
      this.step = 1;
      if (newsletterId) {
        this.loading = true;
        (this.saves[newsletterId] || Promise.resolve()).then(() => this.$newsletterService.getNewsletter(newsletterId))
          .then(newsletter => this.during(use, () => {
            this.show(newsletter);
            // The step a page address asked for, as on the way back from the page builder
            this.step = step || 1;
          }))
          .catch(() => this.during(use, () => {
            this.alert(this.$t('newsletters.error'), 'error');
            this.$refs.drawer.close();
          }))
          .finally(() => this.during(use, () => this.loading = false));
      }
    },
    // Opening the drawer and closing it each start a new use of it
    reset() {
      this.uses++;
      this.form = emptyForm();
      this.design = {};
      this.errors = {};
      this.loading = false;
      this.saving = false;
      this.leaving = false;
      this.openAfterPick = false;
      this.adding = false;
      this.recipientsCount = 0;
      this.contentWarning = null;
      this.sendRequestId = null;
      this.sendAsked = null;
      this.newsletterId = null;
      this.campaignsSkipped = false;
      this.step = 0;
    },
    // A step's Continue saves the newsletter, then opens the next step. Settings' Continue only opens
    // Recipients while the Recipients step cannot be saved: on a new newsletter, when the choice
    // lacks its groups or spaces, or when the email field holds a text that is not added: the
    // Recipients step's Continue adds it, or tells that it is no address
    next(step) {
      if (step === 1 && (!this.newsletterId || !this.recipientsValid)) {
        this.step = 2;
        this.focusOpenStep();
        return Promise.resolve();
      }
      return this.save().then(saved => {
        if (saved) {
          this.step = step + 1;
          this.focusOpenStep();
        }
      });
    },
    // A save disables the button that asked for it, and a step that closes makes its content inert:
    // the focus would fall back to the page behind the drawer. Once the answer is applied, the header
    // of the open step takes it, after the render that opens that step
    focusOpenStep() {
      this.$nextTick(() => this.$refs.stepper?.focusOpenStep());
    },
    // Runs what an answer changes only in the use of the drawer that asked for it: closed, or opened
    // on another newsletter, the drawer holds another form, which that answer must not write to
    during(use, change) {
      return use === this.uses && change();
    },
    // Resolves to whether the stepper now shows the newsletter as it was stored. Nothing is typed or
    // opened while it runs: the stepper is given `saving`, which disables its fields and its headers
    save(schedule) {
      if (!this.settingsValid || !this.recipientsValid || this.saving) {
        return Promise.resolve(false);
      }
      const use = this.uses;
      this.saving = true;
      this.errors = {};
      const id = this.newsletterId;
      const save = this.$newsletterService.saveNewsletter(id, schedule ? {...toSave(this.form), schedule} : toSave(this.form));
      if (id) {
        const answered = save.then(() => null, () => null);
        this.saves[id] = (this.saves[id] || Promise.resolve()).then(() => answered);
      }
      return save
        .then(newsletter => {
          if (schedule) {
            this.alert(this.$t('newsletters.schedule.done', {
              0: newsletter.name,
              1: scheduleLabel(newsletter.schedule || schedule, eXo.env.portal.language, (key, params) => this.$t(key, params)),
            }), 'success');
          } else {
            // Saved, but who answers for its campaigns' content, the last person who saved the design or else its
            // creator, no longer manages the newsletter
            this.alert(this.$t(newsletter.campaignsSkipped ? 'newsletters.saved.campaignsSkipped' : 'newsletters.saved'),
              newsletter.campaignsSkipped ? 'warning' : 'success');
          }
          this.$emit('saved');
          return this.during(use, () => {
            this.newsletterId = newsletter.id;
            // The Sending step's choice is no part of a save: the stepper keeps it as it holds it, where
            // the answer tells the schedule as stored
            const {sending, schedule} = this.form;
            this.show(newsletter);
            this.form = {...this.form, sending, schedule};
            this.campaignsSkipped = !!newsletter.campaignsSkipped;
            return true;
          });
        })
        .catch(error => {
          if (use === this.uses) {
            this.showRefusal(error.message);
            this.focusOpenStep();
          } else {
            this.alert(this.$t('newsletters.error'), 'error');
          }
          return false;
        })
        .finally(() => this.during(use, () => this.saving = false));
    },
    // The Content step's Continue saves the newsletter, as every step's Continue does: a Settings or
    // Recipients step left by its header with a field to complete is opened instead. Then, on what that
    // save answered of the design: nothing to pick with no template selected, or with the design's own;
    // a design made from another template is replaced only once the step confirmed it; else the design
    // is made from the template
    continueContent(templateId) {
      this.openAfterPick = false;
      if (!this.settingsValid || !this.recipientsValid) {
        this.step = this.settingsValid ? 2 : 1;
        this.focusOpenStep();
        return Promise.resolve(false);
      }
      const use = this.uses;
      return this.save().then(saved => {
        if (!saved || use !== this.uses) {
          return false;
        } else if (!templateId || (this.design.hasDesign && templateId === this.design.templateId)) {
          this.step = 4;
          this.focusOpenStep();
          return true;
        } else if (this.design.hasDesign) {
          this.replaceAsked++;
          return false;
        }
        return this.pick(templateId, false);
      });
    },
    // Makes the newsletter's design from a template, then opens the next step, or, with `thenOpen`, the
    // page builder on that design, the stepper staying on Content. It locks the stepper as
    // a save does, and a read of that newsletter waits for it. A design the newsletter already has is
    // replaced only with `replace`, which the confirmation gives: refused without it, the newsletter
    // is read again, and when it shows a design this drawer did not know the step asks to confirm,
    // unless that design was made from the selected template, which leaves nothing to replace
    pick(templateId, replace, thenOpen) {
      if (!this.newsletterId || this.saving) {
        return Promise.resolve(false);
      }
      const use = this.uses;
      const id = this.newsletterId;
      this.saving = true;
      const skipped = this.campaignsSkipped;
      const pick = this.$newsletterService.pickTemplate(id, templateId, replace);
      const answered = pick.then(() => null, () => null);
      this.saves[id] = (this.saves[id] || Promise.resolve()).then(() => answered);
      return pick
        .then(newsletter => {
          // Picking a template is no save of the design in the page builder: what the last save warned of still holds
          this.alert(this.$t(skipped ? 'newsletters.content.picked.campaignsSkipped' : 'newsletters.content.picked'), skipped ? 'warning' : 'success');
          if (thenOpen && use === this.uses) {
            // Picked for the page builder, which opens on that design: the stepper stays on Content
            this.design = toDesign(newsletter);
            this.saving = false;
            return this.openDesign(use, false);
          }
          return this.during(use, () => {
            this.design = toDesign(newsletter);
            this.step = 4;
            this.focusOpenStep();
            return true;
          });
        })
        .catch(error => {
          if (error.message !== '409' || replace) {
            this.alert(this.$t(pickRefusalKey(error.message)), 'error');
            this.during(use, () => this.focusOpenStep());
            return false;
          }
          return this.$newsletterService.getNewsletter(id)
            .then(newsletter => {
              const design = toDesign(newsletter);
              if (design.hasDesign && use === this.uses) {
                this.design = design;
                if (design.templateId === templateId && thenOpen) {
                  // Made meanwhile from the selected template: nothing to replace, the builder opens on it
                  this.saving = false;
                  return this.openDesign(use, false);
                } else if (design.templateId === templateId) {
                  // Made meanwhile from the selected template: nothing to replace, as at Continue
                  this.step = 4;
                  this.focusOpenStep();
                } else {
                  this.openAfterPick = !!thenOpen;
                  this.replaceAsked++;
                }
              } else {
                this.alert(this.$t(pickRefusalKey(error.message)), 'error');
                this.during(use, () => this.focusOpenStep());
              }
              return false;
            })
            .catch(() => {
              this.alert(this.$t('newsletters.error'), 'error');
              this.during(use, () => this.focusOpenStep());
              return false;
            });
        })
        .finally(() => this.during(use, () => {
          if (!this.leaving) {
            this.saving = false;
          }
        }));
    },
    // Opens the page builder on the newsletter's design, in place of the stepper: the newsletter is saved
    // first, as every step's Continue saves it, then the opening takes the design lock and makes the
    // manager's draft, and the page goes to the builder on that draft. While another manager edits the
    // design, the step asks to confirm taking over; the opening is then sent again with the opening of the
    // lock the question named, and a lock that changed hands since is asked about again.
    // The template selected in the Content step is applied first, as its Continue applies it: the design
    // is made from it, or replaced once the step confirmed it, but the stepper stays on Content.
    // The stepper stays locked once the page leaves
    openBuilder(takeOver, templateId) {
      this.openAfterPick = false;
      if (!this.settingsValid || !this.recipientsValid) {
        this.step = this.settingsValid ? 2 : 1;
        this.focusOpenStep();
        return Promise.resolve(false);
      }
      const use = this.uses;
      return this.save().then(saved => {
        if (!saved || use !== this.uses) {
          return false;
        } else if (templateId && !(this.design.hasDesign && templateId === this.design.templateId)) {
          if (this.design.hasDesign) {
            this.openAfterPick = true;
            this.replaceAsked++;
            return false;
          }
          return this.pick(templateId, false, true);
        }
        return this.openDesign(use, takeOver);
      });
    },
    // A test shows the newsletter as stored: what the stepper holds is saved first, as every step's
    // Continue saves it
    sendTest() {
      if (!this.settingsValid || !this.recipientsValid) {
        this.step = this.settingsValid ? 2 : 1;
        this.focusOpenStep();
        return Promise.resolve(false);
      }
      const use = this.uses;
      return this.save().then(saved => {
        if (saved && use === this.uses) {
          this.$refs.testDialog.open();
        }
        return saved;
      });
    },
    // What is sent is the newsletter as stored: what the stepper holds is saved first, then its recipients
    // are counted for the confirmation
    askToSend() {
      if (!this.settingsValid || !this.recipientsValid) {
        this.step = this.settingsValid ? 2 : 1;
        this.focusOpenStep();
        return Promise.resolve(false);
      }
      const use = this.uses;
      return this.save().then(saved => saved && use === this.uses && this.confirmSending(use));
    },
    // A schedule sends the newsletter as stored at each occurrence: what the stepper holds and its schedule
    // are saved by one request, which stores both or neither. Scheduled, the stepper closes and its
    // newsletter is listed with the scheduled ones. Refused, the stepper stays, with the reason
    askToSchedule() {
      if (!this.settingsValid || !this.recipientsValid) {
        this.step = this.settingsValid ? 2 : 1;
        this.focusOpenStep();
        return Promise.resolve(false);
      }
      const use = this.uses;
      return this.save(toSchedule(this.form)).then(saved => {
        if (saved) {
          this.$emit('scheduled');
          this.during(use, () => this.$refs.drawer.close());
        }
        return saved;
      });
    },
    confirmSending(use) {
      this.saving = true;
      return this.$newsletterService.countRecipients(this.newsletterId)
        .then(recipients => this.during(use, () => {
          this.recipientsCount = recipients.count;
          this.contentWarning = recipients.warning || null;
          this.saving = false;
          this.$refs.sendDialog.open();
          return true;
        }))
        .catch(() => {
          this.alert(this.$t('newsletters.error'), 'error');
          this.during(use, () => {
            this.saving = false;
            this.focusOpenStep();
          });
          return false;
        });
    },
    // Closed without sending, the dialog gives the focus back to the button that asked, disabled meanwhile
    returnFocusToSend() {
      this.$refs.sendDialog.returnFocusTo(document.querySelector('#newsletterSendingButton'));
    },
    // Queues the campaign, then closes the stepper. Refused, the stepper stays, with the reason. With no
    // answer, the campaign may be queued: the next confirmation sends the same request again, unless this
    // stepper changed the newsletter meanwhile
    sendNow() {
      const use = this.uses;
      const name = this.form.name.trim();
      this.saving = true;
      const asked = JSON.stringify([toSave(this.form), this.design]);
      if (asked !== this.sendAsked) {
        this.sendAsked = asked;
        this.sendRequestId = newRequestId();
      }
      return this.$newsletterService.sendNow(this.newsletterId, this.sendRequestId)
        .then(() => {
          this.alert(this.$t('newsletters.send.started', {0: name}), 'success');
          this.$emit('sent');
          this.during(use, () => this.$refs.drawer.close());
          return true;
        })
        .catch(error => {
          this.alert(this.$t(sendRefusalKey(error.message)), 'error');
          this.during(use, () => {
            this.saving = false;
            this.focusOpenStep();
          });
          return false;
        });
    },
    // Takes the design lock and makes the manager's draft, then goes to the builder on it
    openDesign(use, takeOver) {
      const id = this.newsletterId;
      this.saving = true;
      return this.$newsletterService.openDesign(id, takeOver ? this.lockedOpening : null)
        .then(opening => {
          // The stepper stays locked once the page leaves
          this.leaving = true;
          window.location.assign(builderUrl(id, opening, window.location.pathname));
          return true;
        })
        .catch(error => {
          this.during(use, () => {
            this.saving = false;
            if (error.locked) {
              this.lockedBy = error.lockedBy || null;
              this.lockedOpening = error.lockedOpening || null;
              this.takeOverAsked++;
            } else {
              this.alert(this.$t(openRefusalKey(error.message)), 'error');
              this.focusOpenStep();
            }
          });
          return false;
        });
    },
    show(newsletter) {
      this.form = toForm(newsletter, this.$root.isAdministrator);
      this.design = toDesign(newsletter);
    },
    showRefusal(code) {
      const step = stepOfRefusal(code);
      if (step) {
        this.errors = {[code]: this.$t(code)};
        this.step = step;
      } else if (code?.startsWith('newsletter.')) {
        this.alert(this.$t(code), 'error');
      } else {
        this.alert(this.$t('newsletters.error'), 'error');
      }
    },
    alert(message, type) {
      document.dispatchEvent(new CustomEvent('alert-message', {detail: {alertType: type, alertMessage: message}}));
    },
  },
};
</script>
