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
package io.meeds.content.sections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.Reader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.io.IOUtils;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.ModelObject;
import org.exoplatform.portal.config.model.TransientApplicationState;
import org.exoplatform.portal.pom.spi.portlet.Portlet;

import io.meeds.layout.model.LayoutModel;
import io.meeds.layout.model.SectionTemplateDescriptor;
import io.meeds.layout.model.SectionTemplateDescriptorList;
import io.meeds.layout.util.EntityMapper;
import io.meeds.layout.util.JsonUtils;

/**
 * Checks the section templates this module ships in
 * {@code section-templates.json}, which layout's
 * {@code SectionTemplateImportService} imports at startup: what the importer
 * and the page editor need from each descriptor, and the Features Grid
 * template's composition (EXO-93543).
 */
class SectionTemplatesDescriptorTest {

  private static final String                    DESCRIPTOR_FILE      = "section-templates.json";

  private static final Path                      WEBAPP               = Path.of("..", "content-webapp", "src", "main");

  private static final Set<String>               EDITOR_CATEGORIES    = Set.of("blank", "default", "custom");

  private static final String                    BLOCK_OF_CONTENT     = "notes/NotePageView";

  private static final String                    DATA_INIT_PREFERENCE = "data.init";

  private static final Pattern                   IMAGE_SOURCE         = Pattern.compile("<img[^>]+src=\"(/content/[^\"]+)\"");

  private static List<SectionTemplateDescriptor> descriptors;

  private static Properties                      labels;

  @BeforeAll
  static void load() throws Exception {
    URL descriptorUrl = SectionTemplatesDescriptorTest.class.getClassLoader().getResource(DESCRIPTOR_FILE);
    assertNotNull(descriptorUrl, DESCRIPTOR_FILE + " must be a resource of content-service, read by layout's class loader");
    try (InputStream inputStream = descriptorUrl.openStream()) {
      descriptors = JsonUtils.fromJsonString(IOUtils.toString(inputStream, StandardCharsets.UTF_8),
                                             SectionTemplateDescriptorList.class)
                             .getDescriptors();
    }
    labels = new Properties();
    try (Reader reader = Files.newBufferedReader(WEBAPP.resolve("resources/locale/portlet/LayoutEditor_en.properties"),
                                                 StandardCharsets.UTF_8)) {
      labels.load(reader);
    }
  }

  @Test
  void everyDescriptorIsImportableAndListedByTheEditor() {
    assertFalse(descriptors.isEmpty());
    Set<String> nameIds = new HashSet<>();
    for (SectionTemplateDescriptor descriptor : descriptors) {
      String nameId = descriptor.getNameId();
      assertTrue(nameId != null && !nameId.isBlank(), "a descriptor has no nameId");
      assertTrue(nameIds.add(nameId), "nameId used twice: " + nameId);
      assertTrue(EDITOR_CATEGORIES.contains(descriptor.getCategory()),
                 nameId + ": the page editor lists the categories " + EDITOR_CATEGORIES + " only");
      assertTrue(descriptor.isSystem(), nameId + " must be a system template");
      assertFalse(descriptor.isDisabled(), nameId + " must not be disabled");
      assertLabel(nameId, descriptor.getNames());
      assertLabel(nameId, descriptor.getDescriptions());
      assertIllustration(nameId, descriptor.getIllustrationPath());
    }
  }

  @Test
  void everyDescriptorContentBuildsASectionWhoseApplicationsAreKept() {
    for (SectionTemplateDescriptor descriptor : descriptors) {
      LayoutModel section = JsonUtils.fromJsonString(descriptor.getContent(), LayoutModel.class);
      assertNotNull(section, descriptor.getNameId() + ": content is not a layout");
      section.resetStorage();
      ModelObject modelObject = EntityMapper.toModelObject(section);
      assertTrue(modelObject instanceof Container, descriptor.getNameId() + ": content must be a section container");
      assertEquals(countApplications(section), applications(modelObject).size(),
                   descriptor.getNameId() + ": an application with neither contentId nor storageId is dropped at insertion");
      for (LayoutModel application : applicationModels(section)) {
        if (BLOCK_OF_CONTENT.equals(application.getContentId())) {
          assertBlockOfContent(descriptor.getNameId(), application);
        }
      }
    }
  }

  @Test
  @SuppressWarnings("unchecked")
  void featuresGridIsATitleAboveSixBorderedBlocksOfContentOnThreeColumns() {
    SectionTemplateDescriptor descriptor = descriptors.stream()
                                                      .filter(d -> "featuresGrid".equals(d.getNameId()))
                                                      .findFirst()
                                                      .orElse(null);
    assertNotNull(descriptor, "featuresGrid must be shipped");
    assertEquals("default", descriptor.getCategory());
    assertEquals("Features Grid", labels.getProperty(descriptor.getNames().get("en")));

    LayoutModel section = JsonUtils.fromJsonString(descriptor.getContent(), LayoutModel.class);
    Map<String, Object> grid = JsonUtils.fromJsonString(descriptor.getContent(), Map.class);
    assertEquals("GridContainer", section.getTemplate());
    assertEquals(12, ((Number) grid.get("colsCount")).intValue(), "the page editor lays the cells on a 12-column grid");
    assertNotNull(section.getBackgroundColor(), "the template comes with a section background");
    assertTrue(section.getCssClass().contains("flex-column"), "the cells stack on mobile");

    List<LayoutModel> cells = section.getChildren();
    List<Map<String, Object>> gridCells = (List<Map<String, Object>>) grid.get("children");
    assertEquals(7, cells.size());
    assertEquals(12, ((Number) gridCells.get(0).get("colsCount")).intValue(), "the title spans the whole width");
    assertEquals(0, ((Number) gridCells.get(0).get("rowIndex")).intValue(), "the title comes first");
    assertEquals(null, cells.get(0).getBorderSize(), "the title has no border");
    String titleHtml = blockHtml(cells.get(0).getChildren().get(0));
    assertFalse(titleHtml.contains("style="), "the title carries no colour of its own");
    assertTrue(titleHtml.contains("<span class=\"secondary--text\">"), "the eyebrow takes the theme's secondary colour");

    int withLink = 0;
    for (int i = 1; i < cells.size(); i++) {
      LayoutModel cell = cells.get(i);
      Map<String, Object> gridCell = gridCells.get(i);
      assertEquals(4, ((Number) gridCell.get("colsCount")).intValue(), "three columns");
      assertTrue(cell.getCssClass().contains("grid-cell-colspan-md-4"), "three columns from the medium breakpoint");
      int rowIndex = ((Number) gridCell.get("rowIndex")).intValue();
      assertTrue(rowIndex == 1 || rowIndex == 2, "two rows under the title");
      assertEquals("1", cell.getBorderSize(), "borders show between the items");
      assertNotNull(cell.getBorderColor());
      assertEquals(1, cell.getChildren().size());
      LayoutModel block = cell.getChildren().get(0);
      assertEquals(BLOCK_OF_CONTENT, block.getContentId());
      String html = blockHtml(block);
      assertTrue(html.contains("<img "), "each item has an icon");
      assertTrue(html.contains("<h3>"), "each item has a title");
      assertFalse(html.contains("style="), "an item's texts and link carry no colour of their own");
      if (html.contains("<a ")) {
        assertTrue(html.contains("<a href=\"#\" class=\"text-color\">"), "an item's link takes the section's text colour");
        withLink++;
      }
    }
    Container builtSection = (Container) EntityMapper.toModelObject(section);
    for (int i = 1; i < builtSection.getChildren().size(); i++) {
      Container builtCell = (Container) builtSection.getChildren().get(i);
      assertEquals("1", builtCell.getCssStyle().getBorderSize(), "the cell keeps its border once built");
      assertNotNull(builtCell.getCssStyle().getBorderColor());
    }
    assertTrue(withLink > 0 && withLink < 6, "the link is optional: some items have one, some none");
  }

  private void assertLabel(String nameId, Map<String, String> labelKeys) {
    assertNotNull(labelKeys, nameId + " has no label");
    String key = labelKeys.get("en");
    assertNotNull(key, nameId + " has no English label key");
    String value = labels.getProperty(key);
    assertTrue(value != null && !value.isBlank(), nameId + ": " + key + " is missing from LayoutEditor_en.properties");
  }

  private void assertIllustration(String nameId, String illustrationPath) {
    assertNotNull(illustrationPath, nameId + " has no preview");
    assertTrue(illustrationPath.startsWith("war:/../"), nameId + ": preview path must point into the webapp");
    Path file = WEBAPP.resolve("webapp").resolve(illustrationPath.substring("war:/../".length()));
    assertTrue(Files.isRegularFile(file), nameId + ": preview not found at " + file);
  }

  private void assertBlockOfContent(String nameId, LayoutModel application) {
    String html = blockHtml(application);
    assertFalse(html.isBlank(), nameId + ": a Block of content ships an empty text");
    Matcher matcher = IMAGE_SOURCE.matcher(html);
    while (matcher.find()) {
      Path image = WEBAPP.resolve("webapp").resolve(matcher.group(1).substring("/content/".length()));
      assertTrue(Files.isRegularFile(image), nameId + ": image not found at " + image);
    }
  }

  @SuppressWarnings("unchecked")
  private String blockHtml(LayoutModel application) {
    String dataInit = application.getPreferences()
                                 .stream()
                                 .filter(p -> DATA_INIT_PREFERENCE.equals(p.getName()))
                                 .map(p -> p.getValue())
                                 .findFirst()
                                 .orElse(null);
    assertNotNull(dataInit, "a Block of content of a template carries its text in data.init");
    Map<String, Object> data = JsonUtils.fromJsonString(dataInit, Map.class);
    Map<String, String> pages = (Map<String, String>) data.get("pages");
    assertNotNull(pages, "data.init holds the text per language under pages");
    String html = pages.get("");
    assertNotNull(html, "data.init holds the default text under the empty language");
    return html;
  }

  private int countApplications(LayoutModel model) {
    return applicationModels(model).size();
  }

  private List<LayoutModel> applicationModels(LayoutModel model) {
    List<LayoutModel> result = new ArrayList<>();
    if (model.getTemplate() == null) {
      result.add(model);
    } else if (model.getChildren() != null) {
      model.getChildren().forEach(child -> result.addAll(applicationModels(child)));
    }
    return result;
  }

  private List<Application> applications(ModelObject modelObject) {
    List<Application> result = new ArrayList<>();
    if (modelObject instanceof Application application) {
      if (application.getState() instanceof TransientApplicationState state) {
        result.add(application);
        if (BLOCK_OF_CONTENT.equals(state.getContentId())) {
          assertTrue(state.getContentState() instanceof Portlet portlet && portlet.getPreference(DATA_INIT_PREFERENCE) != null,
                     "a Block of content keeps its data.init preference once built");
        }
      }
    } else if (modelObject instanceof Container container && container.getChildren() != null) {
      container.getChildren().forEach(child -> result.addAll(applications(child)));
    }
    return result;
  }

}
