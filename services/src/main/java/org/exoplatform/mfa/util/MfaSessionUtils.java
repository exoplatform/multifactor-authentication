/*
 * This file is part of the Meeds project (https://meeds.io/).
 * Copyright (C) 2026 Meeds Association
 * contact@meeds.io
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
package org.exoplatform.mfa.util;

import java.time.Instant;

import jakarta.servlet.http.HttpSession;

/**
 * What a web session says about the second factor.
 */
public class MfaSessionUtils {

  private MfaSessionUtils() {
    // static methods only
  }

  /**
   * Whether the session gave its code, and the code still counts.
   *
   * @param session the web session, null when the request has none
   * @return true when the session holds mfaValidated and its expiration, if any, is not passed
   */
  public static boolean isCodeGiven(HttpSession session) {
    if (session == null || !Boolean.TRUE.equals(session.getAttribute("mfaValidated"))) {
      return false;
    }
    Instant expiration = (Instant) session.getAttribute("mfaExpiration");
    return expiration == null || !expiration.isBefore(Instant.now());
  }
}
