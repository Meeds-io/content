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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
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

import javax.imageio.ImageIO;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import org.exoplatform.commons.utils.HTMLSanitizer;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.ModelObject;
import org.exoplatform.portal.config.model.TransientApplicationState;
import org.exoplatform.portal.pom.spi.portlet.Portlet;

import io.meeds.content.block.model.ContentBlockSchema;
import io.meeds.content.block.plugin.AccordionBlockTypePlugin;
import io.meeds.content.block.plugin.AnnouncementBarBlockTypePlugin;
import io.meeds.content.block.plugin.ButtonBlockTypePlugin;
import io.meeds.content.block.plugin.CardsGridBlockTypePlugin;
import io.meeds.content.block.plugin.ComparisonTableBlockTypePlugin;
import io.meeds.content.block.plugin.CookieConsentBlockTypePlugin;
import io.meeds.content.block.plugin.FeatureListBlockTypePlugin;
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
import io.meeds.content.image.model.ImageInitData;
import io.meeds.content.image.util.ImagePropertiesUtils;
import io.meeds.layout.model.LayoutModel;
import io.meeds.layout.model.PortletInstancePreference;
import io.meeds.layout.model.SectionTemplateDescriptor;
import io.meeds.layout.model.SectionTemplateDescriptorList;
import io.meeds.layout.util.EntityMapper;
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
 * the module directory the test classes are compiled in. A section is a
 * single row (FlexContainer) or a grid of rows (GridContainer) whose cells fill
 * it exactly; built as the editor's insertion builds it, it keeps every
 * application, and a Block of content keeps its text and shows images the
 * add-on ships.
 */
class SectionTemplateDescriptorsTest {

  private static final Path         WEBAPP            = moduleDirectory().resolve("../content-webapp/src/main").normalize();

  private static final String       ILLUSTRATION_ROOT = "war:/../";

  private static final List<String> BREAKPOINTS       = List.of("md", "lg", "xl");

  private static final String       BLOCK_OF_CONTENT  = "notes/NotePageView";

  private static final String       I18N_TEXT_PREFIX  = "i18n:";

  private static final Pattern      IMAGE_SOURCE      = Pattern.compile("<img[^>]+src=\"/content/([^\"]+)\"");

  private static final List<ContentBlockTypePlugin> BLOCK_TYPES = List.of(new AccordionBlockTypePlugin(),
                                                                          new AnnouncementBarBlockTypePlugin(),
                                                                          new ButtonBlockTypePlugin(),
                                                                          new CardsGridBlockTypePlugin(),
                                                                          new ComparisonTableBlockTypePlugin(),
                                                                          new CookieConsentBlockTypePlugin(),
                                                                          new FeatureListBlockTypePlugin(),
                                                                          new ImageSlideshowBlockTypePlugin(),
                                                                          new ImageWallBlockTypePlugin(),
                                                                          new KeyFiguresBlockTypePlugin(),
                                                                          new LanguageSwitcherBlockTypePlugin(),
                                                                          new ResourceListBlockTypePlugin(),
                                                                          new TabsBlockTypePlugin(),
                                                                          new VideoBlockTypePlugin());

  @Test
  void testTemplatesAreNamedDescribedAndIllustrated() throws IOException {
    Properties labels = getLabels();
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
      String nameId = descriptor.getNameId();
      boolean grid = "GridContainer".equals(section.getTemplate());
      assertTrue(grid || "FlexContainer".equals(section.getTemplate()), nameId);
      assertNotNull(section.getBackgroundColor(), nameId);
      for (String breakpoint : BREAKPOINTS) {
        assertEquals(12, getSpan(section, "grid-cols", breakpoint), nameId);
        // A row of cells, or a grid whose cells cover its rows once
        int rows = grid ? getSpan(section, "grid-rows", breakpoint) : 1;
        assertFillsTheGrid(section, rows, breakpoint, nameId);
        if (!grid) {
          section.getChildren().forEach(cell -> assertEquals(1, getSpan(cell, "grid-cell-rowspan", breakpoint), nameId));
        }
      }
      flatten(section).forEach(model -> {
        assertNull(model.getId(), descriptor.getNameId());
        assertNull(model.getStorageId(), descriptor.getNameId());
      });
    }
  }

  @Test
  void testVideoShowcaseIsATextAboveALargeVideoToSetUp() throws IOException {
    LayoutModel section = getSection(getDescriptors().stream()
                                                     .filter(d -> "videoShowcase".equals(d.getNameId()))
                                                     .findFirst()
                                                     .orElseThrow());
    assertEquals(1, section.getChildren().size());
    List<LayoutModel> applications = section.getChildren().get(0).getChildren();
    assertEquals(List.of("notes/NotePageView", "content/Video"), applications.stream().map(LayoutModel::getContentId).toList());
    // The section's background shows behind its blocks, whatever the colour an editor gives it
    List<Application> built = getApplications(EntityMapper.toModelObject(section));
    assertEquals(2, built.size());
    built.forEach(application -> assertEquals("#FFFFFF00", application.getCssStyle().getBackgroundColor()));

    NotePageData text = JsonUtils.fromJsonString(getContent(applications.get(0)), NotePageData.class);
    // The text is a label, for each language of the platform to have its own
    assertEquals(Map.of("", "i18n:layout.sectionTemplate.videoShowcase.text"), text.getPages());
    String html = getLabels().getProperty("layout.sectionTemplate.videoShowcase.text");
    assertTrue(html.startsWith("<h1 style=\"text-align:center\">Discover the platform</h1>"), html);

    // No video is chosen: the cover makes the block show its player to its editor
    assertEquals(Map.of("cover", Map.of("uploadId", "cover"), "format", "16:9"), getVideoSettings(applications.get(1)));
    assertEquals(Set.of("cover"), getEmbeddedImages(applications.get(1)));
  }

  @Test
  @SuppressWarnings("unchecked")
  void testFaqIsAnIntroBesideQuestionsThatOpen() {
    LayoutModel section = getSection(getDescriptors().stream()
                                                     .filter(d -> "faq".equals(d.getNameId()))
                                                     .findFirst()
                                                     .orElseThrow());
    // The intro and the questions are side by side from the large tablet width, the intro above them below it
    assertTrue(section.getCssClass().contains("d-flex flex-column d-md-grid"));
    List<LayoutModel> cells = section.getChildren();
    assertEquals(2, cells.size());
    for (String breakpoint : BREAKPOINTS) {
      assertEquals(4, getSpan(cells.get(0), "grid-cell-colspan", breakpoint), breakpoint);
      assertEquals(8, getSpan(cells.get(1), "grid-cell-colspan", breakpoint), breakpoint);
    }
    assertEquals(List.of("notes/NotePageView"), cells.get(0).getChildren().stream().map(LayoutModel::getContentId).toList());
    assertEquals(List.of("content/Accordion"), cells.get(1).getChildren().stream().map(LayoutModel::getContentId).toList());
    // The section's background shows behind its blocks, whatever the colour an editor gives it
    List<Application> built = getApplications(EntityMapper.toModelObject(section));
    assertEquals(2, built.size());
    built.forEach(application -> {
      assertNotNull(application.getCssStyle(), "every block carries its own background");
      assertEquals("#FFFFFF00", application.getCssStyle().getBackgroundColor());
    });

    // Every margin is its own, on a scale where 20 is no margin: the intro takes a top margin of 40 so that its title
    // lines up with the questions
    assertEquals(List.of(40, 20, 20, 20), getMargins(cells.get(0).getChildren().get(0)));
    assertEquals(List.of(20, 20, 20, 20), getMargins(cells.get(1).getChildren().get(0)));

    String intro = getText(cells.get(0).getChildren().get(0));
    assertTrue(intro.contains("<h2>Frequently asked questions</h2>"));
    assertTrue(intro.contains("<a href=\"#\">"));

    // Three questions, the first one open, one open at a time, in the theme's colour
    Map<String, Object> accordion = getBlockSettings(cells.get(1).getChildren().get(0),
                                                     new AccordionBlockTypePlugin().getSchema());
    assertEquals(Boolean.TRUE, accordion.get("firstItemOpen"));
    assertEquals(Boolean.TRUE, accordion.get("oneOpenAtATime"));
    assertNull(accordion.get("openItemColor"));
    List<Map<String, Object>> items = (List<Map<String, Object>>) accordion.get("items");
    assertEquals(List.of("Is the platform open source?", "Which languages are supported?", "Is there a mobile app?"),
                 items.stream().map(item -> ((Map<String, String>) item.get("heading")).get("en")).toList());
    items.forEach(item -> assertTrue(((Map<String, String>) item.get("answer")).get("en").startsWith("<p>")));
  }

  @Test
  void testCustomerStoryIsAPhotoBesideAQuoteAndAButton() {
    LayoutModel section = getCustomerStory();
    // The columns are side by side from the large tablet width, stacked below it
    assertTrue(section.getCssClass().contains("d-flex flex-column d-md-grid"));
    assertEquals(2, section.getChildren().size());
    List<LayoutModel> photoCell = section.getChildren().get(0).getChildren();
    List<LayoutModel> quoteCell = section.getChildren().get(1).getChildren();
    assertEquals(List.of("content/Image"), photoCell.stream().map(LayoutModel::getContentId).toList());
    assertEquals(List.of("notes/NotePageView", "content/Button"), quoteCell.stream().map(LayoutModel::getContentId).toList());
    // An application without a background of its own is painted white
    Stream.concat(photoCell.stream(), quoteCell.stream())
          .forEach(application -> assertEquals("#FFFFFF00", application.getBackgroundColor(), application.getContentId()));
    // Every margin is its own, for a page's default ones not to move them apart, on a scale where 20 is no margin.
    // The quote takes back the 24px the Block of content keeps around its text, to start where the photo and the
    // button do
    assertEquals(List.of(20, 20, 20, 20), getMargins(photoCell.get(0)));
    assertEquals(List.of(-4, 20, -4, -4), getMargins(quoteCell.get(0)));
    assertEquals(List.of(20, 20, 20, 20), getMargins(quoteCell.get(1)));
    assertEquals(Map.of("en", "Read the story"),
                 getBlockSettings(quoteCell.get(1), new ButtonBlockTypePlugin().getSchema()).get("label"));
  }

  @Test
  void testCustomerStoryPhotoIsASquareImage() throws Exception {
    // As the Image application reads it at the first render of the section
    ImageInitData photo =
                        ImagePropertiesUtils.parseInitData(getContent(getCustomerStory().getChildren().get(0).getChildren().get(0)));
    assertEquals("square", photo.getFormat());
    assertEquals("Photo or logo of the customer", photo.getAltText());
    var image = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(photo.getImage())));
    assertNotNull(image);
    assertEquals(image.getWidth(), image.getHeight());
  }

  @Test
  void testCustomerStoryQuoteIsShownAsItIsStored() throws Exception {
    LayoutModel quote = getCustomerStory().getChildren().get(1).getChildren().get(0);
    // The content read in every language that has none of its own
    String content = JsonUtils.fromJsonString(getContent(quote), NotePageData.class).getPages().get("");
    String shown = HTMLSanitizer.sanitize(content);
    for (String kept : List.of("font-size:64px;line-height:1",
                               "font-size:22px",
                               "class=\"primary--text\"",
                               "class=\"text-subtitle\"",
                               "<strong>Jane Doe</strong>")) {
      assertTrue(content.contains(kept), kept);
      assertTrue(shown.contains(kept), shown);
    }
  }

  private LayoutModel getCustomerStory() {
    return getSection(getDescriptors().stream()
                                      .filter(d -> "customerStory".equals(d.getNameId()))
                                      .findFirst()
                                      .orElseThrow());
  }

  private List<Integer> getMargins(LayoutModel application) {
    return Arrays.asList(application.getMarginTop(),
                         application.getMarginRight(),
                         application.getMarginBottom(),
                         application.getMarginLeft());
  }

  @Test
  @SuppressWarnings("unchecked")
  void testEveryBlockIsReadByItsApplicationAsShipped() throws Exception {
    assertEquals(ContentBlockCopyService.BLOCK_PORTLET_NAMES.size(), BLOCK_TYPES.size());
    Map<String, String> portletBlockTypes = getPortletBlockTypes();
    Properties labels = getLabels();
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
        } else if (BLOCK_OF_CONTENT.equals(contentId)) {
          String html = getText(JsonUtils.fromJsonString(getContent(application), NotePageData.class).getPages().get(""), labels);
          assertTrue(html != null && !html.isBlank(), message);
          Matcher image = IMAGE_SOURCE.matcher(html);
          while (image.find()) {
            assertTrue(Files.isRegularFile(WEBAPP.resolve("webapp").resolve(image.group(1))), message + " image " + image.group(1));
          }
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
    Properties labels = getLabels();
    assertEquals("Text and Video", labels.getProperty(descriptor.getNames().get("en")));
    assertEquals("A text and a video side by side, with an optional button.",
                 labels.getProperty(descriptor.getDescriptions().get("en")));
    LayoutModel section = getSection(descriptor);
    assertEquals(2, section.getChildren().size());
    section.getChildren().forEach(cell -> assertEquals(6, getSpan(cell, "grid-cell-colspan", "md")));
    List<LayoutModel> videoCell = section.getChildren().get(0).getChildren();
    assertEquals(List.of("content/Video"), videoCell.stream().map(LayoutModel::getContentId).toList());
    // No video is chosen: the cover makes the block show its player to its
    // editor, and the block stays hidden from visitors until a video is set
    assertEquals(Map.of("cover", Map.of("uploadId", "cover"), "format", "16:9"), getVideoSettings(videoCell.get(0)));
    assertEquals(Set.of("cover"), getEmbeddedImages(videoCell.get(0)));
    List<LayoutModel> textCell = section.getChildren().get(1).getChildren();
    assertEquals(List.of("notes/NotePageView", "content/Button"), textCell.stream().map(LayoutModel::getContentId).toList());
    // Every margin is its own, on a scale where 20 is no margin: the text takes back the 24px the Block of content
    // keeps around it, to start where the button does
    assertEquals(List.of(20, 20, 20, -4), getMargins(textCell.get(0)));
    assertEquals(List.of(20, 20, 20, 20), getMargins(textCell.get(1)));
    NotePageData text = JsonUtils.fromJsonString(getContent(textCell.get(0)), NotePageData.class);
    // The texts come from the bundles, in each language that translates them
    assertEquals(Map.of("", "i18n:layout.sectionTemplate.textAndVideo.text"), text.getPages());
    assertTrue(getText(text.getPages().get(""), labels).contains("<h2>See the platform in 2 minutes</h2>"));
    Map<String, Object> button = JsonUtils.fromJsonString(getContent(textCell.get(1)), Map.class);
    Map<String, Object> buttonSettings = (Map<String, Object>) button.get(ContentBlockCopyService.SETTINGS);
    assertEquals(Map.of("en", "i18n:layout.sectionTemplate.textAndVideo.button"), buttonSettings.get("label"));
    assertEquals("Watch more videos", getText("i18n:layout.sectionTemplate.textAndVideo.button", labels));
    assertEquals("outline", buttonSettings.get("style"));
    // A sample link to the top of the page, in the same tab, until its editor sets one
    assertEquals("#", buttonSettings.get("url"));
    assertEquals(Boolean.TRUE, buttonSettings.get("sameTab"));
    // A transparent application shows the section's background, whatever colour the editor gives it
    flatten(section).filter(m -> m.getContentId() != null)
                    .forEach(application -> assertEquals("#FFFFFF00",
                                                         application.getBackgroundColor(),
                                                         application.getContentId()));
  }

  @Test
  void testTextAndImagePutsATextAndAButtonBesideAnImage() throws Exception {
    SectionTemplateDescriptor descriptor = getDescriptors().stream()
                                                           .filter(d -> "textAndImage".equals(d.getNameId()))
                                                           .findFirst()
                                                           .orElseThrow();
    Properties labels = getLabels();
    assertEquals("Text and Image", labels.getProperty(descriptor.getNames().get("en")));
    assertEquals("A text and an image side by side, with an optional button.",
                 labels.getProperty(descriptor.getDescriptions().get("en")));
    LayoutModel section = getSection(descriptor);
    // Side by side from the large tablet width, the text above the image below it
    assertTrue(section.getCssClass().contains("d-flex flex-column d-md-grid"));
    assertEquals(2, section.getChildren().size());
    section.getChildren().forEach(cell -> assertEquals(6, getSpan(cell, "grid-cell-colspan", "md")));
    List<LayoutModel> textCell = section.getChildren().get(0).getChildren();
    List<LayoutModel> imageCell = section.getChildren().get(1).getChildren();
    assertEquals(List.of("notes/NotePageView", "content/Button"), textCell.stream().map(LayoutModel::getContentId).toList());
    assertEquals(List.of("content/Image"), imageCell.stream().map(LayoutModel::getContentId).toList());
    // As in Customer Story: the text takes back the Block of content's 24px to start where the button and the image do
    assertEquals(List.of(-4, 20, -4, -4), getMargins(textCell.get(0)));
    assertEquals(List.of(20, 20, 20, 20), getMargins(textCell.get(1)));
    assertEquals(List.of(20, 20, 20, 20), getMargins(imageCell.get(0)));
    String text = JsonUtils.fromJsonString(getContent(textCell.get(0)), NotePageData.class).getPages().get("");
    assertTrue(text.contains("<p><strong>SOVEREIGNTY</strong></p>"), text);
    assertTrue(text.contains("<h2>Keep control of your data</h2>"), text);
    assertEquals(Map.of("en", "Learn more"),
                 getBlockSettings(textCell.get(1), new ButtonBlockTypePlugin().getSchema()).get("label"));
    // As the Image application reads it at the first render of the section: the picture keeps its own ratio
    ImageInitData image = ImagePropertiesUtils.parseInitData(getContent(imageCell.get(0)));
    assertNotNull(image);
    assertEquals("custom", image.getFormat());
    assertEquals("Picture illustrating the text", image.getAltText());
    assertEquals("image/webp", getImageType(image.getImage()));
    // A transparent application shows the section's background, whatever colour the editor gives it
    flatten(section).filter(m -> m.getContentId() != null)
                    .forEach(application -> assertEquals("#FFFFFF00",
                                                         application.getBackgroundColor(),
                                                         application.getContentId()));
  }

  @Test
  void testEveryTextKeyHasAnEnglishTextThatFitsItsField() throws IOException {
    Properties labels = getLabels();
    Pattern key = Pattern.compile("\\{\"([^\"]*)\":\"" + I18N_TEXT_PREFIX + "([^\"]+)\"\\}");
    for (SectionTemplateDescriptor descriptor : getDescriptors()) {
      for (LayoutModel application : flatten(getSection(descriptor)).filter(m -> m.getContentId() != null).toList()) {
        String content = getContent(application);
        Matcher matcher = key.matcher(content);
        int keys = 0;
        while (matcher.find()) {
          keys++;
          String message = descriptor.getNameId() + ": " + application.getContentId() + " " + matcher.group(2);
          // The import keeps the entry it finds, "en" for a block's text or "" for a page, in English
          assertTrue(List.of("en", "").contains(matcher.group(1)), message);
          assertTrue(labels.containsKey(matcher.group(2)), message);
          if ("content/Button".equals(application.getContentId())) {
            assertTrue(labels.getProperty(matcher.group(2)).length() <= 100, message);
          }
        }
        // Every text key is in the one shape the import translates, an object of its single entry
        assertEquals(content.split(I18N_TEXT_PREFIX, -1).length - 1, keys, descriptor.getNameId() + ": " + application.getContentId());
      }
    }
  }

  @Test
  @SuppressWarnings("unchecked")
  void testFooterIsATextSocialLinksLinkColumnsAndALegalRow() throws IOException {
    LayoutModel section = getSection(getDescriptors().stream()
                                                     .filter(d -> "footer".equals(d.getNameId()))
                                                     .findFirst()
                                                     .orElseThrow());
    // The class whose height follows its content, in platform-ui's skin
    assertTrue(section.getCssClass().endsWith(" layout-footer-section"), section.getCssClass());
    List<LayoutModel> cells = section.getChildren();
    assertEquals(List.of(BLOCK_OF_CONTENT,
                         "content/Links",
                         "content/Links",
                         "content/Links",
                         "content/Links",
                         BLOCK_OF_CONTENT,
                         BLOCK_OF_CONTENT),
                 cells.stream().map(cell -> cell.getChildren().get(0).getContentId()).toList());
    for (int i = 0; i < cells.size(); i++) {
      String cssClass = cells.get(i).getCssClass();
      // Its white texts are read on the section's background
      assertEquals("#FFFFFF00", cells.get(i).getChildren().get(0).getBackgroundColor());
      assertEquals(i > 0 && i < 4, cssClass.contains(" layout-footer-links"), cssClass);
      assertEquals(i > 4, cssClass.contains(" layout-footer-legal"), cssClass);
      assertEquals(i > 5, cssClass.contains(" layout-footer-legal-links"), cssClass);
    }
    for (int i = 1; i < 5; i++) {
      Map<String, Object> data = JsonUtils.fromJsonString(getContent(cells.get(i).getChildren().get(0)), Map.class);
      Map<String, Object> setting = (Map<String, Object>) data.get("linkSetting");
      List<Map<String, Object>> links = (List<Map<String, Object>>) data.get("links");
      boolean social = i == 4;
      assertEquals(social ? "ROW" : "COLUMN", setting.get("type"));
      assertEquals(social, setting.get("showIcon"));
      assertEquals(!social, setting.get("showName"));
      assertEquals(false, setting.get("showDescription"));
      assertEquals(social, ((Map<?, ?>) setting.get("header")).isEmpty());
      assertEquals(3, links.size());
      for (Map<String, Object> link : links) {
        assertFalse(((Map<String, String>) link.get("name")).get("en").isBlank());
        assertEquals("/", link.get("url"));
        if (social) {
          byte[] icon = Base64.getDecoder().decode((String) link.get("imageContent"));
          assertNotNull(ImageIO.read(new ByteArrayInputStream(icon)));
        }
      }
    }
  }

  @Test
  void testSectionsAreBuiltKeepingEveryApplication() {
    for (SectionTemplateDescriptor descriptor : getDescriptors()) {
      LayoutModel section = getSection(descriptor);
      section.resetStorage();
      ModelObject built = EntityMapper.toModelObject(section);
      assertTrue(built instanceof Container, descriptor.getNameId());
      // An application with neither contentId nor storageId is dropped when built
      assertEquals(flatten(section).filter(m -> m.getTemplate() == null).count(),
                   getApplications(built).size(),
                   descriptor.getNameId());
      getApplications(built).stream()
                            .map(a -> (TransientApplicationState) a.getState())
                            .filter(state -> BLOCK_OF_CONTENT.equals(state.getContentId()))
                            .forEach(state -> assertTrue(state.getContentState() instanceof Portlet portlet
                                && portlet.getPreference("data.init") != null, descriptor.getNameId()));
    }
  }

  @Test
  @SuppressWarnings("unchecked")
  void testFeaturesGridIsATitleAboveSixFramedBlocksOfContentOnThreeColumns() throws IOException {
    SectionTemplateDescriptor descriptor = getDescriptors().stream()
                                                           .filter(d -> "featuresGrid".equals(d.getNameId()))
                                                           .findFirst()
                                                           .orElseThrow();
    Properties labels = getLabels();
    assertEquals("Features Grid", labels.getProperty(descriptor.getNames().get("en")));
    LayoutModel section = getSection(descriptor);
    Map<String, Object> grid = JsonUtils.fromJsonString(descriptor.getContent(), Map.class);
    assertEquals("GridContainer", section.getTemplate());
    assertEquals(12, ((Number) grid.get("colsCount")).intValue(), "the page editor lays the cells on a 12-column grid");
    assertTrue(section.getCssClass().contains("flex-column"), "the cells stack on mobile");
    // A fixed section keeps the shape of its grid, 12 columns by its rows, so
    // its rows shrink with its width, and hides what overflows: eight rows keep
    // the title and the items whole from a section of about 1255px, and cut the
    // end of the longer item texts below it
    assertEquals(8, getSpan(section, "grid-rows", "md"), "eight rows: two for the title, three for each row of items");

    List<LayoutModel> cells = section.getChildren();
    List<Map<String, Object>> gridCells = (List<Map<String, Object>>) grid.get("children");
    assertEquals(7, cells.size());
    assertEquals(12, ((Number) gridCells.get(0).get("colsCount")).intValue(), "the title spans the whole width");
    assertEquals(0, ((Number) gridCells.get(0).get("rowIndex")).intValue(), "the title comes first");
    assertNull(cells.get(0).getBorderSize(), "the title has no border");
    assertEquals(2, getSpan(cells.get(0), "grid-cell-rowspan", "md"), "the title takes two rows");
    // On a scale where 20 is no margin, the title takes back the 24px the Block
    // of content keeps around its text, to start where the items' frames do
    assertEquals(List.of(20, 20, 20, -4), getMargins(cells.get(0).getChildren().get(0)));
    String titleHtml = getText(cells.get(0).getChildren().get(0));
    assertFalse(titleHtml.contains("style="), "the title carries no colour of its own");
    assertTrue(titleHtml.contains("<span class=\"secondary--text\">"), "the eyebrow takes the theme's secondary colour");

    int withLink = 0;
    for (int i = 1; i < cells.size(); i++) {
      LayoutModel cell = cells.get(i);
      assertEquals(4, ((Number) gridCells.get(i).get("colsCount")).intValue(), "three columns");
      assertEquals(4, getSpan(cell, "grid-cell-colspan", "md"), "three columns from the medium breakpoint");
      int rowIndex = ((Number) gridCells.get(i).get("rowIndex")).intValue();
      assertTrue(rowIndex == 2 || rowIndex == 5, "two rows of items under the title");
      assertEquals(3, getSpan(cell, "grid-cell-rowspan", "md"), "each item is three rows high");
      assertEquals("1", cell.getBorderSize(), "each item is framed by its cell's border");
      assertNotNull(cell.getBorderColor());
      assertEquals(List.of(BLOCK_OF_CONTENT), cell.getChildren().stream().map(LayoutModel::getContentId).toList());
      String html = getText(cell.getChildren().get(0));
      // The rich text gives an image a 10px margin, as an important rule: the
      // icon drops its left one, as important too, to start where the item's
      // title and text do
      assertTrue(html.contains("<img style=\"margin-left:0 !important\" "), "each item has an icon, flush left");
      assertTrue(HTMLSanitizer.sanitize(html).contains("margin-left:0 !important"), "the icon keeps its margin once shown");
      assertTrue(html.contains("<h3>"), "each item has a title");
      assertFalse(html.matches("(?s).*style=\"[^\"]*color.*"), "an item's texts and link carry no colour of their own");
      if (html.contains("<a ")) {
        assertTrue(html.contains("<a href=\"#\" class=\"text-color\">"), "an item's link takes the section's text colour");
        withLink++;
      }
    }
    Container built = (Container) EntityMapper.toModelObject(section);
    for (int i = 1; i < built.getChildren().size(); i++) {
      Container builtCell = (Container) built.getChildren().get(i);
      assertEquals("1", builtCell.getCssStyle().getBorderSize(), "the cell keeps its border once built");
      assertNotNull(builtCell.getCssStyle().getBorderColor());
    }
    // An application paints the theme's white card unless its own background
    // is set: transparent, the section's dark background shows behind texts
    // that follow the section's light text colour
    for (Application application : getApplications(built)) {
      assertNotNull(application.getCssStyle(), "every application carries its own background");
      assertEquals("#FFFFFF00",
                   application.getCssStyle().getBackgroundColor(),
                   "every application lets the section's background show through");
    }
    assertTrue(withLink > 0 && withLink < 6, "the link is optional: some items have one, some none");
  }

  /**
   * Places the cells in their order as the browser's grid auto-placement does,
   * each one at the first free slot from the last one placed, and checks that
   * none overflows the grid and that they leave no slot free
   */
  private void assertFillsTheGrid(LayoutModel section, int rows, String breakpoint, String nameId) {
    boolean[][] used = new boolean[rows][12];
    int cursor = 0;
    for (LayoutModel cell : section.getChildren()) {
      int colspan = getSpan(cell, "grid-cell-colspan", breakpoint);
      int rowspan = getSpan(cell, "grid-cell-rowspan", breakpoint);
      int slot = cursor;
      while (slot < rows * 12 && !isFree(used, slot / 12, slot % 12, rowspan, colspan)) {
        slot++;
      }
      assertTrue(slot < rows * 12, () -> nameId + ": a cell overflows the " + rows + " rows at " + breakpoint);
      for (int row = slot / 12; row < slot / 12 + rowspan; row++) {
        for (int column = slot % 12; column < slot % 12 + colspan; column++) {
          used[row][column] = true;
        }
      }
      cursor = slot + colspan;
    }
    for (boolean[] row : used) {
      for (boolean slotUsed : row) {
        assertTrue(slotUsed, () -> nameId + ": the cells leave a slot free at " + breakpoint);
      }
    }
  }

  private boolean isFree(boolean[][] used, int row, int column, int rowspan, int colspan) {
    if (row + rowspan > used.length || column + colspan > 12) {
      return false;
    }
    for (int r = row; r < row + rowspan; r++) {
      for (int c = column; c < column + colspan; c++) {
        if (used[r][c]) {
          return false;
        }
      }
    }
    return true;
  }

  private String getText(LayoutModel blockOfContent) {
    assertEquals(BLOCK_OF_CONTENT, blockOfContent.getContentId());
    return JsonUtils.fromJsonString(getContent(blockOfContent), NotePageData.class).getPages().get("");
  }

  private List<Application> getApplications(ModelObject model) {
    List<Application> applications = new ArrayList<>();
    if (model instanceof Application application) {
      applications.add(application);
    } else if (model instanceof Container container && container.getChildren() != null) {
      container.getChildren().forEach(child -> applications.addAll(getApplications(child)));
    }
    return applications;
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

  /**
   * @return the English text of a template text, the bundle's when it names
   *         one of its keys ("i18n:&lt;key&gt;", translated by the import)
   */
  private String getText(String text, Properties labels) {
    if (text != null && text.startsWith(I18N_TEXT_PREFIX)) {
      String key = text.substring(I18N_TEXT_PREFIX.length());
      assertTrue(labels.containsKey(key), key);
      return labels.getProperty(key);
    }
    return text;
  }

  private Properties getLabels() throws IOException {
    Properties labels = new Properties();
    try (Reader reader = Files.newBufferedReader(WEBAPP.resolve("resources/locale/portlet/LayoutEditor_en.properties"),
                                                 StandardCharsets.UTF_8)) {
      labels.load(reader);
    }
    return labels;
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
