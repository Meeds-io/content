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
package io.meeds.content.newsletter.service;

import org.springframework.stereotype.Component;

import org.exoplatform.commons.exception.ObjectNotFoundException;

import io.meeds.content.newsletter.model.NewsletterMarkedWrite;

/**
 * The module's marker: set on its thread for one newsletter around the writes
 * the module makes to that newsletter's pages, it is what lets those pages be
 * written (the page-rights plugin's write answer), for anyone else and at any
 * other moment refused, administrators included.
 */
@Component
public class NewsletterPageMarker {

  private static final ThreadLocal<Long> MARKED_NEWSLETTER = new ThreadLocal<>();

  /**
   * Runs the write with the marker set for the newsletter, then restores the
   * marker the thread held before, whatever the write's outcome
   *
   * @param  newsletterId            the newsletter whose pages are written
   * @param  write                   the write
   * @return                         what the write returns
   * @throws IllegalAccessException  when the write is refused
   * @throws ObjectNotFoundException when an object the write needs is gone
   */
  public <T> T runMarked(long newsletterId, NewsletterMarkedWrite<T> write) throws IllegalAccessException,
                                                                            ObjectNotFoundException {
    Long previous = MARKED_NEWSLETTER.get();
    MARKED_NEWSLETTER.set(newsletterId);
    try {
      return write.run();
    } finally {
      if (previous == null) {
        MARKED_NEWSLETTER.remove();
      } else {
        MARKED_NEWSLETTER.set(previous);
      }
    }
  }

  /**
   * @param  newsletterId a newsletter
   * @return              whether the thread runs a write of that newsletter's
   *                      pages
   */
  public boolean isMarked(long newsletterId) {
    Long marked = MARKED_NEWSLETTER.get();
    return marked != null && marked == newsletterId;
  }

}
