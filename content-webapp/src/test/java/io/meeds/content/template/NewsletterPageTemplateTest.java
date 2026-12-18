/**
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
package io.meeds.content.template;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mockStatic;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import org.exoplatform.container.ExoContainer;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.ModelObject;
import org.exoplatform.portal.config.model.ModelUnmarshaller;
import org.exoplatform.portal.config.model.TransientApplicationState;
import org.exoplatform.portal.pom.data.ApplicationData;
import org.exoplatform.portal.pom.data.ComponentData;
import org.exoplatform.portal.pom.data.ContainerData;

import io.meeds.layout.model.LayoutModel;

/**
 * The default Newsletter page template, read as layout's import reads it. The
 * AI introduction is an app of an add-on this one does not ship with: its
 * section is bound to that add-on's profile, which the stored template keeps
 * and a page made from it applies when it is saved.
 */
class NewsletterPageTemplateTest {

  private static final Path   TEMPLATE        = Path.of("src/main/webapp/WEB-INF/conf/content/portal/template/pages/newsletter/page.xml");

  private static final String AI_INTRODUCTION = "ai-agent/AiIntroduction";

  @Test
  void theTemplateListsItsAppsInTheSpecifiedOrder() throws Exception {
    List<String> apps = sections(template()).stream().map(section -> contentIds(section).get(0)).toList();

    assertEquals(List.of("content/Image", AI_INTRODUCTION, "content/ActivityList", "notes/NotePageView"), apps);
  }

  @Test
  void theAiIntroductionsSectionAloneIsBoundToAProfile() throws Exception {
    List<String> sectionProfiles = sections(template()).stream().map(Container::getProfiles).toList();

    assertEquals(Arrays.asList(null, "ai-agent", null, null), sectionProfiles);
  }

  /**
   * The template is stored as layout's model of it: the section keeps its
   * profile there, so a page made from the stored template still applies it.
   */
  @Test
  void theStoredTemplateKeepsTheSectionsProfile() throws Exception {
    LayoutModel stored = new LayoutModel(template());

    List<String> sectionProfiles = stored.getChildren().get(0).getChildren().stream().map(LayoutModel::getProfiles).toList();

    assertEquals(Arrays.asList(null, "ai-agent", null, null), sectionProfiles);
  }

  @Test
  void aPageSavedWhereTheAiAddOnIsActiveHoldsTheAiIntroduction() throws Exception {
    assertEquals(List.of("content/Image", AI_INTRODUCTION, "content/ActivityList", "notes/NotePageView"),
                 savedApps(template(), Set.of("content", "ai-agent")));
  }

  /**
   * Where the ai add-on is not installed, a page is saved without the
   * section: no window is left naming an app the platform does not have.
   */
  @Test
  void aPageSavedWhereTheAiAddOnIsNotActiveHoldsNoAiIntroduction() throws Exception {
    assertEquals(List.of("content/Image", "content/ActivityList", "notes/NotePageView"),
                 savedApps(template(), Set.of("content", "notes")));
  }

  private static Container template() throws Exception {
    return ModelUnmarshaller.unmarshall(Container.class, Files.readAllBytes(TEMPLATE)).getObject();
  }

  private static List<Container> sections(Container template) {
    Container body = (Container) template.getChildren().get(0);
    return body.getChildren().stream().map(Container.class::cast).toList();
  }

  private static List<String> contentIds(ModelObject model) {
    List<String> contentIds = new ArrayList<>();
    if (model instanceof Application window) {
      contentIds.add(((TransientApplicationState) window.getState()).getContentId());
    } else if (model instanceof Container container && container.getChildren() != null) {
      container.getChildren().forEach(child -> contentIds.addAll(contentIds(child)));
    }
    return contentIds;
  }

  /**
   * The apps of the template once built for storage, as a page's save builds
   * it, on a platform whose active profiles are the given ones.
   */
  private static List<String> savedApps(Container template, Set<String> activeProfiles) {
    List<String> contentIds = new ArrayList<>();
    try (MockedStatic<ExoContainer> container = mockStatic(ExoContainer.class)) {
      container.when(ExoContainer::getProfiles).thenReturn(activeProfiles);
      collect(template.build(), contentIds);
    }
    return contentIds;
  }

  private static void collect(ComponentData data, List<String> contentIds) {
    if (data instanceof ApplicationData window) {
      contentIds.add(((TransientApplicationState) window.getState()).getContentId());
    } else if (data instanceof ContainerData container) {
      container.getChildren().forEach(child -> collect(child, contentIds));
    }
  }

}
