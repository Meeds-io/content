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
package io.meeds.content.section;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import io.meeds.content.block.model.ContentBlockSchema;
import io.meeds.content.block.plugin.VideoBlockTypePlugin;
import io.meeds.content.block.service.ContentBlockCopyService;
import io.meeds.content.block.util.ContentBlockSettingsUtils;
import io.meeds.layout.model.LayoutModel;
import io.meeds.layout.model.PortletInstancePreference;
import io.meeds.layout.model.SectionTemplateDescriptor;
import io.meeds.layout.model.SectionTemplateDescriptorList;
import io.meeds.layout.util.JsonUtils;
import io.meeds.notes.model.NotePageData;

/**
 * The section templates the add-on ships. A mistake checked here shows on a
 * running platform only: a label not found leaves its key as the name, an
 * image not found interrupts the import of its template, a grid class not
 * found reads as 1, and a block refuses its content at its first render.
 */
class SectionTemplateDescriptorsTest {

  private static final Path         WEBAPP            = Path.of("..", "content-webapp", "src", "main");

  private static final String       ILLUSTRATION_ROOT = "war:/../";

  private static final List<String> BREAKPOINTS       = List.of("md", "lg", "xl");

  @Test
  void testTemplatesAreNamedDescribedAndIllustrated() throws IOException {
    Properties labels = new Properties();
    try (Reader reader = Files.newBufferedReader(WEBAPP.resolve("resources/locale/portlet/LayoutEditor_en.properties"),
                                                 StandardCharsets.UTF_8)) {
      labels.load(reader);
    }
    Set<String> nameIds = new HashSet<>();
    for (SectionTemplateDescriptor descriptor : getDescriptors()) {
      String nameId = descriptor.getNameId();
      assertTrue(nameIds.add(nameId), nameId);
      assertTrue(labels.containsKey(descriptor.getNames().get("en")), nameId);
      assertTrue(labels.containsKey(descriptor.getDescriptions().get("en")), nameId);
      assertTrue(descriptor.getIllustrationPath().startsWith(ILLUSTRATION_ROOT), nameId);
      assertTrue(Files.isRegularFile(WEBAPP.resolve("webapp")
                                           .resolve(descriptor.getIllustrationPath().substring(ILLUSTRATION_ROOT.length()))),
                 nameId);
      assertEquals("default", descriptor.getCategory(), nameId);
      assertTrue(descriptor.isSystem(), nameId);
      assertFalse(descriptor.isDisabled(), nameId);
    }
  }

  @Test
  void testSectionsAreReadByTheEditorAndHoldNoStoredId() {
    for (SectionTemplateDescriptor descriptor : getDescriptors()) {
      LayoutModel section = getSection(descriptor);
      assertEquals("FlexContainer", section.getTemplate());
      assertNotNull(section.getBackgroundColor(), descriptor.getNameId());
      for (String breakpoint : BREAKPOINTS) {
        assertEquals(12, getSpan(section, "grid-cols", breakpoint));
        assertEquals(12, section.getChildren().stream().mapToInt(c -> getSpan(c, "grid-cell-colspan", breakpoint)).sum());
        section.getChildren().forEach(cell -> assertEquals(1, getSpan(cell, "grid-cell-rowspan", breakpoint)));
      }
      flatten(section).forEach(model -> {
        assertNull(model.getId(), descriptor.getNameId());
        assertNull(model.getStorageId(), descriptor.getNameId());
      });
    }
  }

  @Test
  void testVideoShowcaseIsATextAboveALargeVideoToSetUp() {
    LayoutModel section = getSection(getDescriptors().stream()
                                                     .filter(d -> "videoShowcase".equals(d.getNameId()))
                                                     .findFirst()
                                                     .orElseThrow());
    assertEquals(1, section.getChildren().size());
    List<LayoutModel> applications = section.getChildren().get(0).getChildren();
    assertEquals(List.of("notes/NotePageView", "content/Video"), applications.stream().map(LayoutModel::getContentId).toList());

    NotePageData text = JsonUtils.fromJsonString(getContent(applications.get(0)), NotePageData.class);
    assertEquals(Set.of(""), text.getPages().keySet());
    assertTrue(text.getPages().get("").contains("Discover the platform"));

    // The video is the editor's to choose: the template holds its format only
    assertEquals(Map.of("source", "url", "format", "16:9"), getVideoSettings(applications.get(1)));
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> getVideoSettings(LayoutModel application) {
    ContentBlockSchema schema = new VideoBlockTypePlugin().getSchema();
    Map<String, Object> content = JsonUtils.fromJsonString(getContent(application), Map.class);
    assertEquals(VideoBlockTypePlugin.TYPE, content.get(ContentBlockCopyService.TYPE));
    return ContentBlockSettingsUtils.validate(schema, (Map<String, Object>) content.get(ContentBlockCopyService.SETTINGS));
  }

  private String getContent(LayoutModel application) {
    List<PortletInstancePreference> preferences = application.getPreferences();
    assertEquals(1, preferences.size());
    assertEquals("data.init", preferences.get(0).getName());
    return preferences.get(0).getValue();
  }

  private int getSpan(LayoutModel container, String prefix, String breakpoint) {
    Matcher matcher = Pattern.compile("(?:^| )" + prefix + "-" + breakpoint + "-(\\d+)(?= |$)").matcher(container.getCssClass());
    assertTrue(matcher.find(), () -> prefix + "-" + breakpoint + " in " + container.getCssClass());
    return Integer.parseInt(matcher.group(1));
  }

  private Stream<LayoutModel> flatten(LayoutModel model) {
    return Stream.concat(Stream.of(model),
                         model.getChildren() == null ? Stream.empty() : model.getChildren().stream().flatMap(this::flatten));
  }

  private LayoutModel getSection(SectionTemplateDescriptor descriptor) {
    return JsonUtils.fromJsonString(descriptor.getContent(), LayoutModel.class);
  }

  private List<SectionTemplateDescriptor> getDescriptors() {
    try (InputStream inputStream = getClass().getClassLoader().getResourceAsStream("section-templates.json")) {
      assertNotNull(inputStream);
      List<SectionTemplateDescriptor> descriptors =
                                                  JsonUtils.fromJsonString(new String(inputStream.readAllBytes(),
                                                                                      StandardCharsets.UTF_8),
                                                                           SectionTemplateDescriptorList.class)
                                                           .getDescriptors();
      assertFalse(descriptors.isEmpty());
      return descriptors;
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

}
