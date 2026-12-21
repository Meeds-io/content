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

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Rows from any offset, which a page number cannot express: the query reads
 * from {@link #getOffset()}, never the rows before it.
 */
public final class OffsetPageRequest implements Pageable {

  private final long offset;

  private final int  size;

  private final Sort sort;

  /**
   * @param offset how many rows to skip, 0 or more
   * @param size   how many rows to read, 1 or more
   * @param sort   their order
   */
  public OffsetPageRequest(long offset, int size, Sort sort) {
    if (offset < 0 || size < 1) {
      throw new IllegalArgumentException("Offset " + offset + " or size " + size + " out of range");
    }
    this.offset = offset;
    this.size = size;
    this.sort = sort;
  }

  @Override
  public int getPageNumber() {
    return (int) (offset / size);
  }

  @Override
  public int getPageSize() {
    return size;
  }

  @Override
  public long getOffset() {
    return offset;
  }

  @Override
  public Sort getSort() {
    return sort;
  }

  @Override
  public Pageable next() {
    return new OffsetPageRequest(offset + size, size, sort);
  }

  @Override
  public Pageable previousOrFirst() {
    return new OffsetPageRequest(Math.max(offset - size, 0), size, sort);
  }

  @Override
  public Pageable first() {
    return new OffsetPageRequest(0, size, sort);
  }

  @Override
  public Pageable withPage(int pageNumber) {
    return new OffsetPageRequest((long) pageNumber * size, size, sort);
  }

  @Override
  public boolean hasPrevious() {
    return offset > 0;
  }

}
