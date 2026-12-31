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
package io.meeds.content.portlet;

import static io.meeds.content.image.plugin.ImageAttachmentPlugin.OBJECT_TYPE;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import javax.portlet.PortletPreferences;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.configuration.ConfigurationManager;
import org.exoplatform.container.configuration.ConfigurationManagerImpl;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.attachment.model.UploadedAttachmentDetail;
import org.exoplatform.upload.UploadResource;

import io.meeds.content.image.service.ImageService;

import jakarta.servlet.ServletContext;

/**
 * The first image of an Image block comes from the platform's own images: the
 * addresses are resolved by the kernel's {@link ConfigurationManagerImpl}.
 */
class ImagePortletFirstImageTest {

  private static final String               SETTING_NAME       = "contributeOverivewPageBanner";

  private static final String               SHIPPED_ADDRESS    = "war:/../images/pages/banner/dashboard-banner.png";

  private static final byte[]               IMAGE              = new byte[] { 1, 2, 3 };

  private static final AttachmentService    ATTACHMENT_SERVICE = mock(AttachmentService.class);

  // the portlet reads the image service once and keeps it
  private static final ImageService         IMAGE_SERVICE      = newImageService();

  @TempDir
  Path                                      folder;

  private MockedStatic<ExoContainerContext> containerContext;

  private ServletContext                    servletContext;

  private final List<String>                removedPreferences = new ArrayList<>();

  private final List<UploadResource>        storedResources    = new ArrayList<>();

  private final List<byte[]>                storedContents     = new ArrayList<>();

  @BeforeEach
  void setUp() throws Exception {
    reset(ATTACHMENT_SERVICE);
    doAnswer(invocation -> {
      UploadResource resource = invocation.<UploadedAttachmentDetail> getArgument(0).getUploadedResource();
      storedResources.add(resource);
      storedContents.add(Files.readAllBytes(new File(resource.getStoreLocation()).toPath()));
      return null;
    }).when(ATTACHMENT_SERVICE).saveAttachment(any(), eq(OBJECT_TYPE), eq(SETTING_NAME), isNull(), anyLong());
    servletContext = mock(ServletContext.class);
    ConfigurationManagerImpl configurationManager = new ConfigurationManagerImpl(servletContext, Set.of());
    // a configuration is loaded, as on a server
    Path configuration = Files.writeString(folder.resolve("configuration.xml"), "<configuration/>");
    configurationManager.addConfiguration(configuration.toUri().toURL());
    containerContext = mockStatic(ExoContainerContext.class);
    containerContext.when(() -> ExoContainerContext.getService(ConfigurationManager.class)).thenReturn(configurationManager);
    containerContext.when(() -> ExoContainerContext.getService(ImageService.class)).thenReturn(IMAGE_SERVICE);
  }

  @AfterEach
  void tearDown() {
    containerContext.close();
  }

  @Test
  void theShippedAddressGivesTheBlockItsImage() throws Exception {
    URL shippedImage = file("dashboard-banner.png").toUri().toURL();
    when(servletContext.getResource("/WEB-INF/../images/pages/banner/dashboard-banner.png")).thenReturn(shippedImage);

    display(SHIPPED_ADDRESS);

    assertImageStored("dashboard-banner.png");
    assertEquals(List.of(ImagePortlet.IMAGE_PATH_PREF), removedPreferences);
  }

  @ParameterizedTest
  @ValueSource(strings = { "jar:/images/first.png", "classpath:images/first.png" })
  void anImagePackedInAnArchiveGivesTheBlockItsImage(String address) throws Exception {
    Path archive = archive("platform.jar", "images/first.png");
    ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
    try (URLClassLoader platform = new URLClassLoader(new URL[] { archive.toUri().toURL() }, classLoader)) {
      Thread.currentThread().setContextClassLoader(platform);
      display(address);
    } finally {
      Thread.currentThread().setContextClassLoader(classLoader);
    }

    assertImageStored("first.png");
    assertEquals(List.of(ImagePortlet.IMAGE_PATH_PREF), removedPreferences);
  }

  @ParameterizedTest
  @ValueSource(strings = { "first.png", "first.jpg", "first.jpeg", "first.gif", "first.webp" })
  void anImageOfADisplayedTypeGivesTheBlockItsImage(String fileName) throws Exception {
    URL image = file(fileName).toUri().toURL();
    when(servletContext.getResource("/WEB-INF/images/" + fileName)).thenReturn(image);

    display("war:/images/" + fileName);

    assertImageStored(fileName);
  }

  @ParameterizedTest
  @ValueSource(strings = { "first.svg", "first.bmp" })
  void anImageOfAnotherTypeGivesNoImage(String fileName) throws Exception {
    URL image = file(fileName).toUri().toURL();
    when(servletContext.getResource("/WEB-INF/images/" + fileName)).thenReturn(image);

    assertNoImage("war:/images/" + fileName);
  }

  @Test
  void anotherKindOfAddressGivesNoImage() throws Exception {
    Path image = file("other.png");
    Path archive = archive("other.zip", "other.png");

    assertNoImage(image.toUri().toString());
    assertNoImage(image.toString());
    assertNoImage("other.png");
    assertNoImage("ar:" + archive + "!/other.png");

    assertEquals(Collections.nCopies(4, ImagePortlet.IMAGE_PATH_PREF), removedPreferences);
  }

  @Test
  void aResourceThatIsNotAnImageGivesNoImage() throws Exception {
    URL text = file("readme.txt").toUri().toURL();
    when(servletContext.getResource("/WEB-INF/../images/readme.txt")).thenReturn(text);

    assertNoImage("war:/../images/readme.txt");
  }

  @Test
  void anImageAddressLeadingToAResourceThatIsNotAnImageGivesNoImage() throws Exception {
    URL notes = file("notes.txt").toUri().toURL();
    when(servletContext.getResource("/WEB-INF/images/first.png")).thenReturn(notes);

    assertNoImage("war:/images/first.png");
  }

  @ParameterizedTest
  @ValueSource(strings = { "war:/../images/pages/banner/missing.png", "classpath:images/missing.png" })
  void anImageThePlatformDoesNotHaveGivesNoImage(String address) {
    assertNoImage(address);
  }

  @Test
  void anAddressTheServerRefusesGivesNoImage() throws Exception {
    // the server can refuse an address
    when(servletContext.getResource("/WEB-INF/images/second.png")).thenThrow(new IllegalArgumentException());

    assertNoImage("war:/images/second.png");
  }

  @Test
  void theFirstImagePreferenceIsProtected() throws Exception {
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    Document descriptor = factory.newDocumentBuilder().parse(new File("src/main/webapp/WEB-INF/portlet.xml"));

    Element imagePortlet = element(descriptor.getElementsByTagName("portlet"), "portlet-name", "Image");
    Element protectedPreferences = element(imagePortlet.getElementsByTagName("init-param"),
                                           "name",
                                           "layout-protected-preferences");

    assertTrue(Arrays.asList(text(protectedPreferences, "value").split(",")).contains(ImagePortlet.IMAGE_PATH_PREF));
  }

  private void assertNoImage(String address) {
    assertDoesNotThrow(() -> display(address));
    verifyNoInteractions(ATTACHMENT_SERVICE);
    assertTrue(removedPreferences.contains(ImagePortlet.IMAGE_PATH_PREF));
  }

  private void assertImageStored(String fileName) {
    assertEquals(1, storedResources.size());
    assertEquals(fileName, storedResources.getFirst().getFileName());
    assertEquals("image/png", storedResources.getFirst().getMimeType());
    assertArrayEquals(IMAGE, storedContents.getFirst());
  }

  /**
   * The first display of a block whose configuration gives it this address
   */
  private void display(String address) {
    PortletPreferences preferences = mock(PortletPreferences.class);
    when(preferences.getValue(ImagePortlet.IMAGE_PATH_PREF, null)).thenReturn(address);
    ImagePortlet portlet = new ImagePortlet() {
      @Override
      protected void savePreference(String name, String value) {
        if (value == null) {
          removedPreferences.add(name);
        }
      }
    };
    portlet.preSettingInit(preferences, SETTING_NAME);
  }

  private Path file(String name) throws Exception {
    return Files.write(folder.resolve(name), IMAGE);
  }

  private Path archive(String name, String entry) throws Exception {
    Path archive = folder.resolve(name);
    try (OutputStream output = Files.newOutputStream(archive); JarOutputStream jar = new JarOutputStream(output)) {
      jar.putNextEntry(new JarEntry(entry));
      jar.write(IMAGE);
      jar.closeEntry();
    }
    return archive;
  }

  private Element element(NodeList elements, String childName, String childValue) {
    for (int i = 0; i < elements.getLength(); i++) {
      Element element = (Element) elements.item(i);
      if (childValue.equals(text(element, childName))) {
        return element;
      }
    }
    throw new IllegalStateException("No element with " + childName + " " + childValue + " in portlet.xml");
  }

  private String text(Element parent, String tagName) {
    NodeList nodes = parent.getElementsByTagName(tagName);
    return nodes.getLength() == 0 ? null : nodes.item(0).getTextContent().trim();
  }

  private static ImageService newImageService() {
    try {
      ImageService imageService = new ImageService();
      Field field = ImageService.class.getDeclaredField("attachmentService");
      field.setAccessible(true); // NOSONAR
      field.set(imageService, ATTACHMENT_SERVICE); // NOSONAR
      return imageService;
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException(e);
    }
  }

}
