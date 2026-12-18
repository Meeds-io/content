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
package io.meeds.content.activitylist.service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;

import io.meeds.content.activitylist.model.ActivityListCandidate;
import io.meeds.content.activitylist.model.ActivityListCandidatePage;

/**
 * One source of an Activity List's candidates, newest first, read a page at a
 * time when the list needs its next candidate: its first page always, every
 * further page out of the pages the whole list may still read
 */
class ActivityListCandidateCursor {

  private final IntFunction<ActivityListCandidatePage> pageLoader;

  private final Deque<ActivityListCandidate>           buffer = new ArrayDeque<>();

  private int                                          nextPage;

  private boolean                                      exhausted;

  private boolean                                      stopped;

  ActivityListCandidateCursor(IntFunction<ActivityListCandidatePage> pageLoader) {
    this.pageLoader = pageLoader;
  }

  /**
   * @param  pageBudget the further pages the list may still read, taken from
   *                      when this source reads one
   * @return            this source's newest candidate not taken yet, null
   *                    when it holds no more or the list may read no more
   */
  ActivityListCandidate peek(AtomicInteger pageBudget) {
    while (buffer.isEmpty() && !exhausted && !stopped) {
      if (nextPage > 0 && pageBudget.getAndUpdate(pages -> Math.max(pages - 1, 0)) <= 0) {
        stopped = true;
        break;
      }
      ActivityListCandidatePage page = pageLoader.apply(nextPage++);
      buffer.addAll(page.candidates());
      exhausted = page.last();
    }
    return buffer.peekFirst();
  }

  void take() {
    buffer.pollFirst();
  }

  /**
   * @return true when this source stopped at the list's bound with more to
   *         read
   */
  boolean isCut() {
    return stopped;
  }

}
