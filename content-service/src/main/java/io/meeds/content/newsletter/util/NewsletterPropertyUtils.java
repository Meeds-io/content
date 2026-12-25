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
package io.meeds.content.newsletter.util;

import org.apache.commons.lang3.StringUtils;
import org.springframework.core.env.Environment;

import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

/**
 * Reads the module's number properties
 */
public final class NewsletterPropertyUtils {

  /** The greatest number a property accepts, unless its reader names another */
  public static final int  MAX_NUMBER = 100000;

  private static final Log LOG        = ExoLogger.getLogger(NewsletterPropertyUtils.class);

  private NewsletterPropertyUtils() {
    // Utility class
  }

  /**
   * @return the property's number, the default one when it is not set or is not
   *         a number from 1 to the greatest accepted: that is reported and never
   *         fails a call
   */
  public static int getNumber(Environment environment, String name, int defaultValue, int max) {
    String value = environment.getProperty(name);
    if (StringUtils.isBlank(value)) {
      return defaultValue;
    }
    try {
      int number = Integer.parseInt(value.trim());
      if (number >= 1 && number <= max) {
        return number;
      }
    } catch (NumberFormatException e) {
      LOG.debug("{} is not a number", name, e);
    }
    LOG.error("{}={} is not a number from 1 to {}, {} is used", name, value, max, defaultValue);
    return defaultValue;
  }

}
