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
package io.meeds.content.block.service;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.apache.commons.io.IOUtils;
import org.springframework.stereotype.Service;

import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.content.block.model.ConsentEmbeddedContent;
import io.meeds.social.util.JsonUtils;

import jakarta.annotation.PostConstruct;
import lombok.Getter;

/**
 * The embedded contents a cookie consent can cover, read once from the
 * consent-embedded-contents.json file of each addon that has one
 */
@Service
public class ConsentEmbeddedContentService {

  public static final String           FILE_NAME        = "consent-embedded-contents.json";

  private static final Log             LOG              = ExoLogger.getLogger(ConsentEmbeddedContentService.class);

  @Getter
  private List<ConsentEmbeddedContent> embeddedContents = List.of();

  @PostConstruct
  public void init() {
    List<ConsentEmbeddedContent> contents = new ArrayList<>();
    try {
      for (URL url : Collections.list(getClass().getClassLoader().getResources(FILE_NAME))) {
        contents.addAll(read(url));
      }
    } catch (IOException e) {
      LOG.warn("The files {} can't be listed", FILE_NAME, e);
    }
    embeddedContents = List.copyOf(contents);
  }

  private List<ConsentEmbeddedContent> read(URL url) {
    try (InputStream inputStream = url.openStream()) {
      return List.of(JsonUtils.fromJsonString(IOUtils.toString(inputStream, StandardCharsets.UTF_8),
                                              ConsentEmbeddedContent[].class));
    } catch (Exception e) {
      LOG.warn("The embedded contents of {} can't be read, a cookie consent won't cover them", url, e);
      return List.of();
    }
  }

}
