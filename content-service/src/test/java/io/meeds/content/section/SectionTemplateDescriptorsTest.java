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
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import io.meeds.content.block.model.ContentBlockSchema;
import io.meeds.content.block.plugin.AccordionBlockTypePlugin;
import io.meeds.content.block.plugin.ButtonBlockTypePlugin;
import io.meeds.content.block.plugin.CardsGridBlockTypePlugin;
import io.meeds.content.block.plugin.ComparisonTableBlockTypePlugin;
import io.meeds.content.block.plugin.ContentBlockTypePlugin;
import io.meeds.content.block.plugin.ImageSlideshowBlockTypePlugin;
import io.meeds.content.block.plugin.ImageWallBlockTypePlugin;
import io.meeds.content.block.plugin.KeyFiguresBlockTypePlugin;
import io.meeds.content.block.plugin.LanguageSwitcherBlockTypePlugin;
import io.meeds.content.block.plugin.ResourceListBlockTypePlugin;
import io.meeds.content.block.plugin.TabsBlockTypePlugin;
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
 * Each block is read as ContentBlockCopyService#importBlock reads it: its type
 * matched with the one its portlet declares, its settings validated by that
 * type's schema, each image they name present among the embedded files (the
 * embedded bytes themselves are not read here). content-webapp is found from
 * the module directory the test classes are compiled in.
 */
class SectionTemplateDescriptorsTest {

  private static final Path         WEBAPP            = moduleDirectory().resolve("../content-webapp/src/main").normalize();

  private static final String       ILLUSTRATION_ROOT = "war:/../";

  private static final List<String> BREAKPOINTS       = List.of("md", "lg", "xl");

  private static final List<ContentBlockTypePlugin> BLOCK_TYPES = List.of(new AccordionBlockTypePlugin(),
                                                                          new ButtonBlockTypePlugin(),
                                                                          new CardsGridBlockTypePlugin(),
                                                                          new ComparisonTableBlockTypePlugin(),
                                                                          new ImageSlideshowBlockTypePlugin(),
                                                                          new ImageWallBlockTypePlugin(),
                                                                          new KeyFiguresBlockTypePlugin(),
                                                                          new LanguageSwitcherBlockTypePlugin(),
                                                                          new ResourceListBlockTypePlugin(),
                                                                          new TabsBlockTypePlugin(),
                                                                          new VideoBlockTypePlugin());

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
      assertTrue(labels.containsKey("sectionTemplates.label.category." + descriptor.getCategory()), nameId);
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

  @Test
  @SuppressWarnings("unchecked")
  void testEveryBlockIsReadByItsApplicationAsShipped() throws Exception {
    assertEquals(ContentBlockCopyService.BLOCK_PORTLET_NAMES.size(), BLOCK_TYPES.size());
    Map<String, String> portletBlockTypes = getPortletBlockTypes();
    for (SectionTemplateDescriptor descriptor : getDescriptors()) {
      for (LayoutModel application : flatten(getSection(descriptor)).filter(m -> m.getContentId() != null).toList()) {
        String contentId = application.getContentId();
        String portletName = contentId.substring(contentId.indexOf('/') + 1);
        String message = descriptor.getNameId() + ": " + contentId;
        if (contentId.startsWith("content/") && ContentBlockCopyService.BLOCK_PORTLET_NAMES.contains(portletName)) {
          Map<String, Object> block = JsonUtils.fromJsonString(getContent(application), Map.class);
          assertEquals(portletBlockTypes.get(portletName), block.get(ContentBlockCopyService.TYPE), message);
          ContentBlockTypePlugin blockType = BLOCK_TYPES.stream()
                                                        .filter(t -> t.getType().equals(block.get(ContentBlockCopyService.TYPE)))
                                                        .findFirst()
                                                        .orElseThrow(() -> new AssertionError(message));
          assertTrue(block.get(ContentBlockCopyService.SETTINGS) instanceof Map, message);
          Map<String, Object> settings = (Map<String, Object>) block.get(ContentBlockCopyService.SETTINGS);
          assertEquals(settings, ContentBlockSettingsUtils.validate(blockType.getSchema(), settings), message);
          Map<?, ?> files = block.get(ContentBlockCopyService.FILES) instanceof Map<?, ?> embedded ? embedded : Map.of();
          Set<Object> imageIds = new HashSet<>();
          for (Map<String, Object> image : ContentBlockSettingsUtils.getImages(blockType.getSchema(), settings)) {
            Object id = image.get(ContentBlockSettingsUtils.IMAGE_UPLOAD_ID);
            assertTrue(id != null && files.get(id) instanceof Map, message + " image " + id);
            imageIds.add(id);
          }
          if (VideoBlockTypePlugin.TYPE.equals(blockType.getType())) {
            // A template keeps no uploaded video: the files of a Video are its images, its cover
            assertEquals(imageIds, files.keySet(), message);
            assertFalse("upload".equals(settings.get("source")), message);
          }
        } else if ("notes/NotePageView".equals(contentId)) {
          assertNotNull(JsonUtils.fromJsonString(getContent(application), NotePageData.class).getPages().get(""), message);
        }
      }
    }
  }

  @Test
  @SuppressWarnings("unchecked")
  void testTextAndVideoPutsAVideoToSetUpBesideAText() throws IOException {
    SectionTemplateDescriptor descriptor = getDescriptors().stream()
                                                           .filter(d -> "textAndVideo".equals(d.getNameId()))
                                                           .findFirst()
                                                           .orElseThrow();
    Properties labels = new Properties();
    try (Reader reader = Files.newBufferedReader(WEBAPP.resolve("resources/locale/portlet/LayoutEditor_en.properties"),
                                                 StandardCharsets.UTF_8)) {
      labels.load(reader);
    }
    assertEquals("Text and Video", labels.getProperty(descriptor.getNames().get("en")));
    assertEquals("A text and a video side by side, with an optional button.",
                 labels.getProperty(descriptor.getDescriptions().get("en")));
    LayoutModel section = getSection(descriptor);
    assertEquals(2, section.getChildren().size());
    section.getChildren().forEach(cell -> assertEquals(6, getSpan(cell, "grid-cell-colspan", "md")));
    List<LayoutModel> videoCell = section.getChildren().get(0).getChildren();
    assertEquals(List.of("content/Video"), videoCell.stream().map(LayoutModel::getContentId).toList());
    // The video is the editor's to choose
    assertEquals(Map.of(), getVideoSettings(videoCell.get(0)));
    List<LayoutModel> textCell = section.getChildren().get(1).getChildren();
    assertEquals(List.of("notes/NotePageView", "content/Button"), textCell.stream().map(LayoutModel::getContentId).toList());
    NotePageData text = JsonUtils.fromJsonString(getContent(textCell.get(0)), NotePageData.class);
    assertTrue(text.getPages().get("").contains("<h2>See the platform in 2 minutes</h2>"));
    Map<String, Object> button = JsonUtils.fromJsonString(getContent(textCell.get(1)), Map.class);
    Map<String, Object> buttonSettings = (Map<String, Object>) button.get(ContentBlockCopyService.SETTINGS);
    assertEquals(Map.of("en", "Watch more videos"), buttonSettings.get("label"));
    assertEquals("outline", buttonSettings.get("style"));
    assertFalse(buttonSettings.containsKey("url"), "The Button links nowhere until its editor sets a link");
  }

  /**
   * The Hero templates: a title, a text and a button, alone over a background
   * image or beside an image, a video or an image slideshow. Their section
   * carries the class the skin keys the Hero rules on.
   */
  @Test
  void testHeroTemplatesAreATextAndAButtonWithTheirMedia() {
    Map<String, String> medias = Map.of("heroImage", "content/Image", "heroVideo", "content/Video", "heroSlideshow",
                                        "content/ImageSlideshow");
    for (String nameId : List.of("heroBackgroundImage", "heroImage", "heroVideo", "heroSlideshow")) {
      LayoutModel section = getSection(getDescriptors().stream()
                                                       .filter(d -> nameId.equals(d.getNameId()))
                                                       .findFirst()
                                                       .orElseThrow());
      assertTrue(List.of(section.getCssClass().split(" ")).contains("layout-hero-section"), nameId);

      List<LayoutModel> cells = section.getChildren();
      List<LayoutModel> applications = cells.get(0).getChildren();
      assertEquals(List.of("notes/NotePageView", "content/Button"),
                   applications.stream().map(LayoutModel::getContentId).toList(),
                   nameId);
      NotePageData text = JsonUtils.fromJsonString(getContent(applications.get(0)), NotePageData.class);
      assertTrue(text.getPages().get("").contains("<h1"), nameId);
      Map<String, Object> button = getBlockSettings(applications.get(1), new ButtonBlockTypePlugin().getSchema());
      assertEquals(Map.of("en", "Learn more"), button.get("label"), nameId);

      if (medias.containsKey(nameId)) {
        assertEquals(2, cells.size(), nameId);
        assertEquals(List.of(medias.get(nameId)),
                     cells.get(1).getChildren().stream().map(LayoutModel::getContentId).toList(),
                     nameId);
        assertNull(section.getBackgroundImage(), nameId);
      } else {
        // The background image is embedded: the import stores it as a file
        assertEquals(1, cells.size(), nameId);
        assertEquals("image/webp", getImageType(section.getBackgroundImage()), nameId);
        assertEquals("center", button.get("alignment"), nameId);
      }
    }
  }

  @Test
  void testHeroMediasStartWithTheImagesTheyEmbed() {
    assertEquals("image/webp", getImageType(getContent(getHeroMedia("heroImage"))));

    // No video is chosen: the cover makes the block show its player to its editor
    LayoutModel video = getHeroMedia("heroVideo");
    assertEquals(Map.of("cover", Map.of("uploadId", "cover"), "format", "16:9"), getVideoSettings(video));
    assertEquals(Set.of("cover"), getEmbeddedImages(video));

    LayoutModel slideshow = getHeroMedia("heroSlideshow");
    Map<String, Object> settings = getBlockSettings(slideshow, new ImageSlideshowBlockTypePlugin().getSchema());
    assertEquals(3, ((List<?>) settings.get("images")).size());
    assertEquals(Set.of("image-0", "image-1", "image-2"), getEmbeddedImages(slideshow));
  }

  private LayoutModel getHeroMedia(String nameId) {
    return getSection(getDescriptors().stream()
                                      .filter(d -> nameId.equals(d.getNameId()))
                                      .findFirst()
                                      .orElseThrow()).getChildren().get(1).getChildren().get(0);
  }

  /**
   * @return the upload ids of the images a block embeds, each one named by
   *         its settings and holding an image of the type it declares
   */
  @SuppressWarnings("unchecked")
  private Set<String> getEmbeddedImages(LayoutModel application) {
    Map<String, Object> content = JsonUtils.fromJsonString(getContent(application), Map.class);
    Map<String, Map<String, Object>> files = (Map<String, Map<String, Object>>) content.get(ContentBlockCopyService.FILES);
    files.forEach((uploadId, file) -> assertEquals(file.get(ContentBlockCopyService.FILE_TYPE),
                                                   getImageType((String) file.get(ContentBlockCopyService.FILE_DATA)),
                                                   uploadId));
    assertEquals(files.keySet(), new HashSet<>(getUploadIds(content.get(ContentBlockCopyService.SETTINGS), new ArrayList<>())));
    return files.keySet();
  }

  private List<String> getUploadIds(Object settings, List<String> uploadIds) {
    if (settings instanceof Map<?, ?> map) {
      map.forEach((key, value) -> {
        if ("uploadId".equals(key) && value instanceof String uploadId) {
          uploadIds.add(uploadId);
        } else {
          getUploadIds(value, uploadIds);
        }
      });
    } else if (settings instanceof List<?> list) {
      list.forEach(value -> getUploadIds(value, uploadIds));
    }
    return uploadIds;
  }

  /**
   * @return the type of a Base64 image, read from its first bytes
   */
  private String getImageType(String base64) {
    assertNotNull(base64);
    byte[] image = Base64.getDecoder().decode(base64);
    String signature = new String(image, 0, Math.min(image.length, 12), StandardCharsets.ISO_8859_1);
    assertTrue(signature.startsWith("RIFF") && signature.endsWith("WEBP"), signature);
    return "image/webp";
  }

  private Map<String, Object> getVideoSettings(LayoutModel application) {
    return getBlockSettings(application, new VideoBlockTypePlugin().getSchema());
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> getBlockSettings(LayoutModel application, ContentBlockSchema schema) {
    Map<String, Object> content = JsonUtils.fromJsonString(getContent(application), Map.class);
    assertEquals(schema.type(), content.get(ContentBlockCopyService.TYPE));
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

  private Map<String, String> getPortletBlockTypes() throws Exception {
    Map<String, String> portletBlockTypes = new HashMap<>();
    NodeList portlets = DocumentBuilderFactory.newInstance()
                                              .newDocumentBuilder()
                                              .parse(WEBAPP.resolve("webapp/WEB-INF/portlet.xml").toFile())
                                              .getElementsByTagName("portlet");
    for (int i = 0; i < portlets.getLength(); i++) {
      Element portlet = (Element) portlets.item(i);
      NodeList initParams = portlet.getElementsByTagName("init-param");
      for (int j = 0; j < initParams.getLength(); j++) {
        Element initParam = (Element) initParams.item(j);
        if ("block-type".equals(initParam.getElementsByTagName("name").item(0).getTextContent().trim())) {
          portletBlockTypes.put(portlet.getElementsByTagName("portlet-name").item(0).getTextContent().trim(),
                                initParam.getElementsByTagName("value").item(0).getTextContent().trim());
        }
      }
    }
    return portletBlockTypes;
  }

  /**
   * @return the content-service directory, two levels above the
   *         target/test-classes directory this class is loaded from, whatever
   *         the directory the test runs in
   */
  private static Path moduleDirectory() {
    try {
      return Path.of(SectionTemplateDescriptorsTest.class.getProtectionDomain().getCodeSource().getLocation().toURI())
                 .resolve("../..");
    } catch (URISyntaxException e) {
      throw new IllegalStateException(e);
    }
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
