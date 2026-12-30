/**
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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
package io.meeds.content.newsletter.rest;

import static io.meeds.social.util.JsonUtils.toJsonString;
import static org.mockito.Mockito.mockStatic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.IdentityRegistry;
import org.exoplatform.services.security.MembershipEntry;
import org.exoplatform.social.rest.api.RestUtils;

import io.meeds.content.AbstractSpringConfigurationTest;
import io.meeds.content.newsletter.constant.CampaignKind;
import io.meeds.content.newsletter.constant.CampaignStatus;
import io.meeds.content.newsletter.constant.NewsletterAudienceType;
import io.meeds.content.newsletter.constant.NewsletterMessages;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.rest.model.NewsletterSaveRestEntity;

import jakarta.servlet.Filter;

/**
 * The newsletters' REST with its service and the test database behind it:
 * each answer's status, and the refusals of a user who is signed out or
 * administers nothing.
 */
public class NewsletterRestTest extends AbstractSpringConfigurationTest { // NOSONAR

  private static final String        REST_PATH            = "/newsletters";

  private static final String        ADMINISTRATOR        = "root";

  private static final String        SIMPLE_USER          = "mary";

  private static final String        TEST_PASSWORD        = "testPassword";

  private static final String        ADMINISTRATORS_GROUP = "*:/platform/administrators";

  private static final String        USERS_GROUP          = "*:/platform/users";

  private static final String        NO_STORE             = "no-store, private";

  private static MockedStatic<RestUtils> restUtils;

  private IdentityRegistry           identityRegistry;

  @Before
  @Override
  public void setUp() {
    super.setUp();
    mockMvc = MockMvcBuilders.webAppContextSetup(context).addFilters(filterChain.getFilters().toArray(new Filter[0])).build();
    identityRegistry = getContainer().getComponentInstanceOfType(IdentityRegistry.class);
    restUtils = mockStatic(RestUtils.class);
  }

  @After
  @Override
  public void tearDown() {
    restUtils.close();
    ConversationState.setCurrent(null);
    super.tearDown();
  }

  @Test
  public void testAnAdministratorCreatesReadsSavesAndDeletesANewsletter() throws Exception {
    signIn(ADMINISTRATOR, ADMINISTRATORS_GROUP, USERS_GROUP);

    mockMvc.perform(post(REST_PATH).content(toJsonString(save("Weekly News", NewsletterAudienceType.ALL_USERS, " John@Example.com ")))
                                   .contentType(MediaType.APPLICATION_JSON)
                                   .with(administrator()))
           .andExpect(status().isOk())
           .andExpect(header().string("Cache-Control", NO_STORE))
           .andExpect(jsonPath("$.name").value("Weekly News"))
           .andExpect(jsonPath("$.address").value("weekly-news"))
           .andExpect(jsonPath("$.audienceType").value("ALL_USERS"))
           .andExpect(jsonPath("$.audience[0].kind").value("ALL_USERS"))
           .andExpect(jsonPath("$.emails[0].address").value("John@Example.com"))
           .andExpect(jsonPath("$.emailsCount").value(1))
           .andExpect(jsonPath("$.status").value("DRAFT"));
    restartTransaction();
    long id = newsletterDAO.findAll().get(0).getId();

    mockMvc.perform(get(REST_PATH).with(administrator()))
           .andExpect(status().isOk())
           .andExpect(header().string("Cache-Control", NO_STORE))
           .andExpect(jsonPath("$.hasMore").value(false))
           .andExpect(jsonPath("$.newsletters[0].id").value(id))
           .andExpect(jsonPath("$.newsletters[0].emailsCount").value(1))
           .andExpect(jsonPath("$.newsletters[0].campaignsCount").value(0));
    mockMvc.perform(get(REST_PATH + "?query=WEEK").with(administrator())).andExpect(jsonPath("$.newsletters[0].id").value(id));
    mockMvc.perform(get(REST_PATH + "?query=nothing").with(administrator())).andExpect(jsonPath("$.newsletters").isEmpty());
    // Its path is one of the newsletters' own: it is never read as a newsletter's id
    mockMvc.perform(get(REST_PATH + "/campaigns?query=week&offset=0&limit=10").with(administrator()))
           .andExpect(status().isOk())
           .andExpect(header().string("Cache-Control", NO_STORE))
           .andExpect(jsonPath("$.campaigns").isEmpty())
           .andExpect(jsonPath("$.hasMore").value(false));
    mockMvc.perform(get(REST_PATH + "?status=SCHEDULED").with(administrator()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.newsletters").isEmpty());
    mockMvc.perform(get(REST_PATH + "/" + id).with(administrator()))
           .andExpect(status().isOk())
           .andExpect(header().string("Cache-Control", NO_STORE))
           .andExpect(jsonPath("$.emailSubject").value("Subject"))
           .andExpect(jsonPath("$.hasDesign").value(false))
           // the test context runs no layout add-on, hence no template pick
           .andExpect(jsonPath("$.defaultTemplateId").isEmpty());

    mockMvc.perform(put(REST_PATH + "/" + id).content(toJsonString(save("Monthly news", NewsletterAudienceType.PUBLIC)))
                                             .contentType(MediaType.APPLICATION_JSON)
                                             .with(administrator()))
           .andExpect(status().isOk())
           .andExpect(header().string("Cache-Control", NO_STORE))
           .andExpect(jsonPath("$.name").value("Monthly news"))
           .andExpect(jsonPath("$.address").value("weekly-news"))
           .andExpect(jsonPath("$.audienceType").value("PUBLIC"))
           .andExpect(jsonPath("$.emails").isEmpty())
           .andExpect(jsonPath("$.campaignsSkipped").value(false));

    mockMvc.perform(delete(REST_PATH + "/" + id).with(administrator()))
           .andExpect(status().isNoContent())
           .andExpect(header().string("Cache-Control", NO_STORE));
    mockMvc.perform(delete(REST_PATH + "/" + id).with(administrator()))
           .andExpect(status().isNotFound())
           .andExpect(header().string("Cache-Control", NO_STORE));
    mockMvc.perform(get(REST_PATH + "/" + id).with(administrator()))
           .andExpect(status().isNotFound())
           .andExpect(header().string("Cache-Control", NO_STORE));
    mockMvc.perform(put(REST_PATH + "/" + id).content(toJsonString(save("Monthly news", NewsletterAudienceType.PUBLIC)))
                                             .contentType(MediaType.APPLICATION_JSON)
                                             .with(administrator()))
           .andExpect(status().isNotFound());
    mockMvc.perform(get(REST_PATH).with(administrator())).andExpect(status().isOk()).andExpect(jsonPath("$.newsletters").isEmpty());
    restartTransaction();
    NewsletterEntity deleted = newsletterDAO.findById(id).orElseThrow();
    assertDeleted(deleted);
  }

  @Test
  public void testAValueThatIsNotAcceptedAnswersItsMessageCode() throws Exception {
    signIn(ADMINISTRATOR, ADMINISTRATORS_GROUP, USERS_GROUP);

    mockMvc.perform(post(REST_PATH).content(toJsonString(save("Weekly News", NewsletterAudienceType.ALL_USERS, "team: john@example.com, mary@example.com;")))
                                   .contentType(MediaType.APPLICATION_JSON)
                                   .with(administrator()))
           .andExpect(status().isBadRequest())
           .andExpect(header().string("Cache-Control", NO_STORE))
           .andExpect(content().string(NewsletterMessages.INVALID_EMAIL_ADDRESS));
    mockMvc.perform(post(REST_PATH).content(toJsonString(save(" ", NewsletterAudienceType.ALL_USERS)))
                                   .contentType(MediaType.APPLICATION_JSON)
                                   .with(administrator()))
           .andExpect(status().isBadRequest())
           .andExpect(content().string(NewsletterMessages.INVALID_NAME));
    mockMvc.perform(post(REST_PATH).content(toJsonString(save("Weekly News", NewsletterAudienceType.GROUPS)))
                                   .contentType(MediaType.APPLICATION_JSON)
                                   .with(administrator()))
           .andExpect(status().isBadRequest())
           .andExpect(content().string(NewsletterMessages.INVALID_AUDIENCE));
    mockMvc.perform(get(REST_PATH + "?status=SENT").with(administrator())).andExpect(status().isBadRequest());
    restartTransaction();
    org.junit.Assert.assertEquals(0, newsletterDAO.count());
  }

  @Test
  public void testAUserWhoAdministersNothingCreatesNothingAndFindsNoNewsletter() throws Exception {
    signIn(ADMINISTRATOR, ADMINISTRATORS_GROUP, USERS_GROUP);
    mockMvc.perform(post(REST_PATH).content(toJsonString(save("Weekly News", NewsletterAudienceType.ALL_USERS)))
                                   .contentType(MediaType.APPLICATION_JSON)
                                   .with(administrator()))
           .andExpect(status().isOk());
    restartTransaction();
    long id = newsletterDAO.findAll().get(0).getId();

    signIn(SIMPLE_USER, USERS_GROUP);
    mockMvc.perform(post(REST_PATH).content(toJsonString(save("Other", NewsletterAudienceType.PUBLIC)))
                                   .contentType(MediaType.APPLICATION_JSON)
                                   .with(simpleUser()))
           .andExpect(status().isForbidden())
           .andExpect(header().string("Cache-Control", NO_STORE));
    mockMvc.perform(get(REST_PATH).with(simpleUser())).andExpect(status().isOk()).andExpect(jsonPath("$.newsletters").isEmpty());
    mockMvc.perform(get(REST_PATH + "/" + id).with(simpleUser())).andExpect(status().isNotFound());
    mockMvc.perform(put(REST_PATH + "/" + id).content(toJsonString(save("Other", NewsletterAudienceType.PUBLIC)))
                                             .contentType(MediaType.APPLICATION_JSON)
                                             .with(simpleUser()))
           .andExpect(status().isNotFound())
           .andExpect(header().string("Cache-Control", NO_STORE));
    mockMvc.perform(delete(REST_PATH + "/" + id).with(simpleUser())).andExpect(status().isNotFound());
    restartTransaction();
    org.junit.Assert.assertFalse(newsletterDAO.findById(id).orElseThrow().isDeleted());
  }

  @Test
  public void testASignedOutRequestIsRefused() throws Exception {
    ConversationState.setCurrent(null);
    mockMvc.perform(get(REST_PATH + "/campaigns")).andExpect(status().isForbidden());
    mockMvc.perform(get(REST_PATH)).andExpect(status().isForbidden());
    mockMvc.perform(get(REST_PATH + "/1")).andExpect(status().isForbidden());
    mockMvc.perform(post(REST_PATH).content(toJsonString(save("Weekly News", NewsletterAudienceType.PUBLIC)))
                                   .contentType(MediaType.APPLICATION_JSON))
           .andExpect(status().isForbidden());
    mockMvc.perform(put(REST_PATH + "/1").content(toJsonString(save("Weekly News", NewsletterAudienceType.PUBLIC)))
                                         .contentType(MediaType.APPLICATION_JSON))
           .andExpect(status().isForbidden());
    mockMvc.perform(delete(REST_PATH + "/1")).andExpect(status().isForbidden());
  }

  @Test
  public void testTheTemplatePickIsNotServedWithoutTheLayoutAddOn() throws Exception {
    mockMvc.perform(put(REST_PATH + "/1/template").content("{\"templateId\":1}").contentType(MediaType.APPLICATION_JSON))
           .andExpect(status().isNotFound());
  }

  /** Asked with the campaigns it has sent, a deletion deletes them; asked alone, it keeps them */
  @Test
  public void testADeletionDeletesTheSentCampaignsOnlyWhenAsked() throws Exception {
    signIn(ADMINISTRATOR, ADMINISTRATORS_GROUP, USERS_GROUP);
    long kept = createWithASentCampaign("Kept news");
    long deleted = createWithASentCampaign("Deleted news");

    mockMvc.perform(delete(REST_PATH + "/" + kept).with(administrator())).andExpect(status().isNoContent());
    mockMvc.perform(delete(REST_PATH + "/" + deleted + "?deleteCampaigns=true").with(administrator())).andExpect(status().isNoContent());
    restartTransaction();

    org.junit.Assert.assertEquals(List.of(kept), newsletterCampaignDAO.findAll().stream().map(NewsletterCampaignEntity::getNewsletterId).toList());
    org.junit.Assert.assertTrue(newsletterDAO.findById(kept).orElseThrow().isDeleted());
    org.junit.Assert.assertTrue(newsletterDAO.findById(deleted).orElseThrow().isDeleted());
  }

  private long createWithASentCampaign(String name) throws Exception {
    mockMvc.perform(post(REST_PATH).content(toJsonString(save(name, NewsletterAudienceType.ALL_USERS)))
                                   .contentType(MediaType.APPLICATION_JSON)
                                   .with(administrator()))
           .andExpect(status().isOk());
    restartTransaction();
    long id = newsletterDAO.findAll().stream().filter(newsletter -> name.equals(newsletter.getName())).findFirst().orElseThrow().getId();
    newsletterCampaignDAO.save(new NewsletterCampaignEntity(null,
                                                            id,
                                                            CampaignKind.CAMPAIGN,
                                                            LocalDate.of(2026, 12, 25),
                                                            1,
                                                            null,
                                                            CampaignStatus.SENT,
                                                            null,
                                                            Instant.parse("2026-12-25T17:00:00Z")));
    restartTransaction();
    return id;
  }

  private void assertDeleted(NewsletterEntity newsletter) {
    org.junit.Assert.assertTrue(newsletter.isDeleted());
    org.junit.Assert.assertEquals("weekly-news", newsletter.getAddress());
  }

  private NewsletterSaveRestEntity save(String name, NewsletterAudienceType audienceType, String... emailAddresses) {
    return new NewsletterSaveRestEntity(name, "Subject", audienceType, List.of(), Arrays.asList(emailAddresses), null);
  }

  private void signIn(String username, String... memberships) {
    Identity identity = new Identity(username, Arrays.stream(memberships).map(MembershipEntry::parse).toList());
    identityRegistry.register(identity);
    ConversationState.setCurrent(new ConversationState(identity));
    restUtils.reset();
    restUtils.when(RestUtils::getCurrentUser).thenReturn(username);
    restUtils.when(RestUtils::getCurrentUserAclIdentity).thenReturn(identity);
  }

  private RequestPostProcessor administrator() {
    return user(ADMINISTRATOR).password(TEST_PASSWORD).authorities(new SimpleGrantedAuthority("administrators"), new SimpleGrantedAuthority("users"));
  }

  private RequestPostProcessor simpleUser() {
    return user(SIMPLE_USER).password(TEST_PASSWORD).authorities(new SimpleGrantedAuthority("users"));
  }

}
