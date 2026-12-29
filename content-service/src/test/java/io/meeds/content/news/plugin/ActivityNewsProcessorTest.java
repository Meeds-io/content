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
package io.meeds.content.news.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.social.common.RealtimeListAccess;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.manager.ActivityManager;

import io.meeds.content.news.model.News;
import io.meeds.content.news.service.NewsService;
import io.meeds.notes.model.NotePageProperties;

@ExtendWith(MockitoExtension.class)
class ActivityNewsProcessorTest {

  private static final String   NEWS_ID = "12";

  @Mock
  private NewsService           newsService;

  @Mock
  private ActivityManager       activityManager;

  @InjectMocks
  private ActivityNewsProcessor activityNewsProcessor;

  @Test
  void attachesACopyWithoutTheArticle() {
    News article = article("<p>Body of the <b>article</b></p>", "The summary");
    ExoSocialActivity activity = activity();
    givenArticle(activity, article);

    activityNewsProcessor.processActivity(activity);

    News attached = attachedNews(activity);
    assertNotSame(article, attached);
    assertNull(attached.getBody(), "A card shows the summary, it needs no text of the article");
    assertNull(attached.getOriginalBody());

    News expected = article("<p>Body of the <b>article</b></p>", "The summary");
    expected.setBody(null);
    expected.setOriginalBody(null);
    expected.setCommentsCount(3);
    expected.setLikesCount(2);
    assertEquals(expected, attached, "Every other field of the news is kept");
    assertEquals(NEWS_ID, activity.getMetadataObjectId());
    assertEquals(article("<p>Body of the <b>article</b></p>", "The summary"),
                 article,
                 "The news given by the service isn't modified");
  }

  @Test
  void attachesTheStartOfTheTextWhenThereIsNoSummary() {
    News article = article("<p>Body of the <b>article</b></p>", null);
    ExoSocialActivity activity = activity();
    givenArticle(activity, article);

    activityNewsProcessor.processActivity(activity);

    assertEquals("Body of the article", attachedNews(activity).getBody());
    assertNull(attachedNews(activity).getOriginalBody());
    assertEquals(article("<p>Body of the <b>article</b></p>", null), article);
  }

  @Test
  void anEmptySummaryIsNoSummary() {
    ExoSocialActivity activity = activity();
    givenArticle(activity, article("<p>Text</p>", ""));

    activityNewsProcessor.processActivity(activity);

    assertEquals("Text", attachedNews(activity).getBody());
  }

  @Test
  void attachesCopiesOfTheTranslationsWithoutTheArticle() {
    News french = article("<p>Corps de l&#39;article</p>", "Le résumé");
    french.setLang("fr");
    News german = article("<p>Der <i>Artikel</i></p>", null);
    german.setLang("de");
    ExoSocialActivity activity = activity();
    givenArticle(activity, article("<p>Body</p>", null));
    when(newsService.getArticleLanguages(NEWS_ID, false)).thenReturn(List.of("fr", "de"));
    when(newsService.getNewsArticleByIdAndLang(NEWS_ID, "fr")).thenReturn(french);
    when(newsService.getNewsArticleByIdAndLang(NEWS_ID, "de")).thenReturn(german);

    activityNewsProcessor.processActivity(activity);

    Map<String, News> translations = translations(activity);
    assertEquals(2, translations.size());
    News attachedFrench = translations.get("news_fr");
    assertNotSame(french, attachedFrench);
    assertNull(attachedFrench.getBody());
    assertNull(attachedFrench.getOriginalBody());
    assertEquals("Le résumé", attachedFrench.getProperties().getSummary());
    News attachedGerman = translations.get("news_de");
    assertNotSame(german, attachedGerman);
    assertEquals("Der Artikel", attachedGerman.getBody());
    assertNull(attachedGerman.getOriginalBody());
    assertEquals("de", attachedGerman.getLang());

    News expectedFrench = article("<p>Corps de l&#39;article</p>", "Le résumé");
    expectedFrench.setLang("fr");
    assertEquals(expectedFrench, french);
    News expectedGerman = article("<p>Der <i>Artikel</i></p>", null);
    expectedGerman.setLang("de");
    assertEquals(expectedGerman, german);
  }

  @Test
  void theStartOfTheTextIsTheTextThePageReads() {
    assertEquals("First paragraph. Second paragraph.",
                 startOfText("<p>First paragraph.</p>\r\n<p>Second paragraph.</p>\r\n"));
    assertEquals("One Two", startOfText("<ul>\n\t<li>One</li>\n\t<li>Two</li>\n</ul>"));
    assertEquals("A B C D", startOfText("<table><tbody><tr><td>A</td><td>B</td></tr><tr><td>C</td><td>D</td></tr></tbody></table>"));
    assertEquals("a b", startOfText("<p>a | b</p>"));
    // A mention is read from the body, which names the user
    assertEquals("Thanks Jane Doe !", startOfText("<p>Thanks <a href=\"/portal/dw/profile/jane\">Jane Doe</a>!</p>"));
    // Leading blank paragraphs are trimmed, as in the page
    assertEquals("Start", startOfText("<p>&nbsp;</p>\n<p>&nbsp;</p>\n<p>Start</p>\n<p>&nbsp;</p>"));
    assertEquals("", startOfText("<p><img src=\"/portal/rest/image.png\" alt=\"an image\"/></p>"));
    assertNull(startOfText(null));
  }

  @Test
  void theStartOfTheTextIsEncodedForTheHtmlReadingOfThePage() {
    assertEquals("Café l&#39;été &amp; &quot;co&quot;",
                 startOfText("<p>Caf&eacute; l&#39;&#233;t&eacute; &amp; &#34;co&#34;</p>"));
    assertEquals("Use &lt;b&gt; for bold", startOfText("<p>Use &lt;b&gt; for bold</p>"));
    assertEquals("&amp;lt;", startOfText("<p>&amp;lt;</p>"));
  }

  @Test
  void theStartOfTheTextIsCutAtAWord() {
    // The first word shifts the others, so that the limit falls inside one
    String text = "x " + IntStream.range(0, 300).mapToObj(i -> "word" + i).collect(Collectors.joining(" "));

    String start = startOfText("<p>" + text + "</p>");

    assertTrue(start.length() <= 500, "At most 500 characters, got " + start.length());
    assertTrue(start.length() > 490, "Cut at the last word which fits, got " + start.length());
    assertTrue(text.startsWith(start + " "), "Cut between two words: " + start.substring(start.length() - 20));
  }

  @Test
  void aWordEndingAtTheLimitIsKept() {
    String exact = "a".repeat(450) + " " + "b".repeat(49);
    assertEquals(exact, startOfText(exact + " c"));
    String over = "a".repeat(450) + " " + "b".repeat(50);
    assertEquals("a".repeat(450), startOfText(over + " c"));
  }

  @Test
  void aTextWithoutASpaceShortlyBeforeTheLimitIsCutAtTheLimit() {
    // The only space follows a short first paragraph
    String japanese = "\u65e5\u672c\u8a9e\u306e\u6587\u7ae0\u3067\u3059\u3002".repeat(70);
    assertEquals(("\u6982\u8981 " + japanese).substring(0, 500),
                 startOfText("<p>\u6982\u8981</p>\n<p>" + japanese + "</p>"));
    assertEquals("See " + "x".repeat(496), startOfText("<p>See " + "x".repeat(600) + " and then the text</p>"));
    // A word ending at the 400th character is too far from the limit
    assertEquals("a".repeat(400) + " " + "b".repeat(99), startOfText("a".repeat(400) + " " + "b".repeat(200)));
    assertEquals("a".repeat(401), startOfText("a".repeat(401) + " " + "b".repeat(200)));
  }

  @Test
  void wordsJoinedByNoBreakSpacesAreCutBetweenTwoOfThem() {
    assertEquals("Intro " + "words\u00a0".repeat(81) + "words",
                 startOfText("<p>Intro</p>\n<p>" + "words&nbsp;".repeat(150) + "end</p>"));
  }

  @Test
  void aWordLongerThanTheLimitIsCut() {
    assertEquals("a".repeat(500), startOfText("<p>" + "a".repeat(600) + "</p>"));
    // A character written on two code units isn't split
    assertEquals("a".repeat(499), startOfText("a".repeat(499) + "\uD83D\uDE00".repeat(10)));
  }

  @Test
  void theTextIsCutBeforeItIsEncoded() {
    // 500 characters of the text, each apostrophe written on five
    String text = "l'" + "a".repeat(497) + "'" + "b".repeat(100);

    assertEquals("l&#39;" + "a".repeat(497) + "&#39;", startOfText("<p>" + text + "</p>"));
  }

  @Test
  void aPostWhichHasItsNewsIsNotProcessedAgain() {
    ExoSocialActivity activity = activity();
    givenArticle(activity, article("<p>Text</p>", null));
    activityNewsProcessor.processActivity(activity);
    News attached = attachedNews(activity);

    activityNewsProcessor.processActivity(activity);

    assertSame(attached, attachedNews(activity));
    verify(newsService, times(1)).getNewsArticleById(NEWS_ID);
    assertEquals("Text", attachedNews(activity).getBody());
  }

  private String startOfText(String body) {
    ExoSocialActivity activity = activity();
    givenArticle(activity, article(body, null));
    activityNewsProcessor.processActivity(activity);
    return attachedNews(activity).getBody();
  }

  @SuppressWarnings("unchecked")
  private void givenArticle(ExoSocialActivity activity, News article) {
    RealtimeListAccess<ExoSocialActivity> comments = mock(RealtimeListAccess.class);
    when(comments.getSize()).thenReturn(3);
    when(newsService.getNewsArticleById(NEWS_ID)).thenReturn(article);
    when(activityManager.getCommentsWithListAccess(activity, true)).thenReturn(comments);
  }

  private ExoSocialActivity activity() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setId("5");
    activity.setType("news");
    // Writable, as the processor records the news as the metadata object of the post
    activity.setTemplateParams(new HashMap<>(Map.of("newsId", NEWS_ID)));
    activity.setLikeIdentityIds(new String[] { "1", "2" });
    return activity;
  }

  private News article(String body, String summary) {
    News news = new News();
    news.setId(NEWS_ID);
    news.setTitle("Title");
    news.setBody(body);
    news.setOriginalBody("<p>@jane</p>" + body);
    news.setLang("en");
    news.setSpaceId("1");
    news.setSpaceMember(true);
    news.setReferred(true);
    news.setViewsCount(7L);
    news.setActivityId("5");
    news.setIllustrationURL("/portal/rest/illustration");
    news.setParameters(Map.of("eventId", "4"));
    news.setCategories(List.of(8L));
    news.setUpdateDate(new Date(0));
    NotePageProperties properties = new NotePageProperties();
    properties.setSummary(summary);
    properties.setHideReaction(true);
    news.setProperties(properties);
    return news;
  }

  private News attachedNews(ExoSocialActivity activity) {
    return (News) activity.getLinkedProcessedEntities().get("news");
  }

  @SuppressWarnings("unchecked")
  private Map<String, News> translations(ExoSocialActivity activity) {
    return (Map<String, News>) activity.getLinkedProcessedEntities().get("newsTranslations");
  }
}
