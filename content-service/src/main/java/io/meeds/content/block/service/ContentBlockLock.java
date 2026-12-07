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

import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;

/**
 * The lock the saves of one block take on this server, given by
 * {@link ContentBlockImageWriter#lock(String)}
 */
public final class ContentBlockLock {

  private final String                     name;

  private final ReentrantLock              lock = new ReentrantLock();

  private final Consumer<ContentBlockLock> release;

  /** Saves holding or waiting for the lock, changed in the writer's map */
  private int                              users;

  ContentBlockLock(String name, Consumer<ContentBlockLock> release) {
    this.name = name;
    this.release = release;
  }

  /** Releases the lock, which the writer forgets once no save uses it */
  public void unlock() {
    lock.unlock();
    release.accept(this);
  }

  String getName() {
    return name;
  }

  boolean tryLock(long timeout, TimeUnit unit) throws InterruptedException {
    return lock.tryLock(timeout, unit);
  }

  int addUser() {
    return ++users;
  }

  int removeUser() {
    return --users;
  }

}
