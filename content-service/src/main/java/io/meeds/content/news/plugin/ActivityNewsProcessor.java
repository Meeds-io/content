/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.jsoup.parser.Parser;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.web.util.HtmlUtils;

import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.ValueParam;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.common.RealtimeListAccess;
import org.exoplatform.social.core.BaseActivityProcessorPlugin;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.manager.ActivityManager;

import io.meeds.content.news.model.News;
import io.meeds.content.news.service.NewsService;
import io.meeds.content.news.utils.NewsUtils;

import jakarta.annotation.PostConstruct;

@Component
public class ActivityNewsProcessor extends BaseActivityProcessorPlugin {

  private static final Log     LOG                     = ExoLogger.getLogger(ActivityNewsProcessor.class);

  private static final String  ACTIVITY_PROCESSOR_NAME = "ActivityNewsProcessor";

  private static final int     processorPriority       = 30;

  private static final int     TEXT_START_MAX_LENGTH   = 500;

  /** A cut between two words is taken only when it keeps more than this */
  private static final int     WORD_CUT_MIN_LENGTH     = 400;

  private static final Pattern HTML_TAG                = Pattern.compile("<[^>]+>");

  private static final Pattern SPACES                  = Pattern.compile("[\\r\\n\\t| ]+");

  /** What the page trims from a text: white space, non breaking one included */
  private static final String  BLANK_CHARS             =
                                           " \u000B\f\u00A0\u1680\u2000\u2001\u2002\u2003\u2004\u2005\u2006\u2007\u2008\u2009\u200A\u2028\u2029\u202F\u205F\u3000\uFEFF";

  @Autowired
  private NewsService         newsService;

  @Autowired
  private ActivityManager     activityManager;

  public ActivityNewsProcessor() {
    super(getInitParams());
  }

  @PostConstruct
  public void init() {
    activityManager.addProcessorPlugin(this);
  }

  @Override
  public String getName() {
    return ACTIVITY_PROCESSOR_NAME;
  }

  @Override
  public void processActivity(ExoSocialActivity activity) {
    if (activity.isComment() || activity.getType() == null || !activity.getTemplateParams().containsKey("newsId")) {
      return;
    }
    if (activity.getLinkedProcessedEntities() == null) {
      activity.setLinkedProcessedEntities(new HashMap<>());
    }
    News news = (News) activity.getLinkedProcessedEntities().get("news");
    if (news == null) {
      try {
        if (!NumberUtils.isParsable(activity.getTemplateParams().get("newsId"))) {
          return;
        }
        News article = newsService.getNewsArticleById(activity.getTemplateParams().get("newsId"));

        if (article != null) {
          news = toStreamNews(article);
          RealtimeListAccess<ExoSocialActivity> listAccess = activityManager.getCommentsWithListAccess(activity, true);
          news.setCommentsCount(listAccess.getSize());
          news.setLikesCount(activity.getLikeIdentityIds() == null ? 0 : activity.getLikeIdentityIds().length);

          activity.setMetadataObjectId(news.getId());
          activity.setMetadataObjectType(NewsUtils.NEWS_METADATA_OBJECT_TYPE);
        } else {
          return;
        }
      } catch (Exception e) {
        LOG.warn("Error retrieving news with id {}", activity.getTemplateParams().get("newsId"), e);
      }
      activity.getLinkedProcessedEntities().put("news", news);
      try {
        String newsId = news.getId();
        List<String> articleLanguages = newsService.getArticleLanguages(newsId, false);
        if (!CollectionUtils.isEmpty(articleLanguages)) {
          Map<String, News> newsTranslations = new HashMap<>();
          articleLanguages.stream().forEach(articleLanguage -> {
            News articleTranslation = newsService.getNewsArticleByIdAndLang(newsId, articleLanguage);
            if (articleTranslation != null) {
              newsTranslations.put("news_" + articleLanguage, toStreamNews(articleTranslation));
            }
          });
          activity.getLinkedProcessedEntities().put("newsTranslations", newsTranslations);
        }
      } catch (Exception exception) {
        LOG.error("Error when adding the news translation to the activity linked processed entities", exception);
      }
    }
  }

  /**
   * A post carries a copy of its news without the article, which is read by its
   * own request. The body holds the start of the article's text, shown by the
   * card of the post, only when there is no summary to show instead.
   *
   * @param article the news given by the service, not modified
   * @return the news to attach to the post
   */
  private News toStreamNews(News article) {
    News news = new News();
    BeanUtils.copyProperties(article, news);
    news.setOriginalBody(null);
    boolean hasSummary = article.getProperties() != null && StringUtils.isNotEmpty(article.getProperties().getSummary());
    news.setBody(hasSummary ? null : getStartOfText(article.getBody()));
    return news;
  }

  /*
   * The text the page reads in an HTML body (htmlToText), cut at the limit, or
   * between two words shortly before it, and encoded again since the page reads
   * the result as HTML
   */
  private String getStartOfText(String html) {
    if (html == null) {
      return null;
    }
    String text = Parser.unescapeEntities(HTML_TAG.matcher(html).replaceAll(" "), false);
    text = StringUtils.strip(SPACES.matcher(text).replaceAll(" "), BLANK_CHARS);
    if (text.length() > TEXT_START_MAX_LENGTH) {
      int end = Math.max(text.lastIndexOf(' ', TEXT_START_MAX_LENGTH), text.lastIndexOf('\u00A0', TEXT_START_MAX_LENGTH));
      if (end <= WORD_CUT_MIN_LENGTH) {
        end = Character.isHighSurrogate(text.charAt(TEXT_START_MAX_LENGTH - 1)) ? TEXT_START_MAX_LENGTH - 1
                                                                                : TEXT_START_MAX_LENGTH;
      }
      text = text.substring(0, end);
    }
    return HtmlUtils.htmlEscape(text, StandardCharsets.UTF_8.name());
  }

  private static InitParams getInitParams() {
    InitParams initParams = new InitParams();
    ValueParam param = new ValueParam();
    param.setName("priority");
    param.setValue(String.valueOf(processorPriority));
    initParams.addParameter(param);
    return initParams;
  }
}
