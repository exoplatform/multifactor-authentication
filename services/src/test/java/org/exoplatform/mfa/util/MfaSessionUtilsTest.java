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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;

import org.junit.Test;

import jakarta.servlet.http.HttpSession;

public class MfaSessionUtilsTest {

  @Test
  public void testNoCodeWithoutASessionOrAnAcceptedOne() {
    assertFalse(MfaSessionUtils.isCodeGiven(null));
    assertFalse(MfaSessionUtils.isCodeGiven(session(null, null)));
    assertFalse(MfaSessionUtils.isCodeGiven(session(Boolean.FALSE, null)));
  }

  @Test
  public void testAGivenCodeCountsUntilItsExpiration() {
    assertTrue(MfaSessionUtils.isCodeGiven(session(Boolean.TRUE, null)));
    assertTrue(MfaSessionUtils.isCodeGiven(session(Boolean.TRUE, Instant.now().plusSeconds(60))));
    assertFalse(MfaSessionUtils.isCodeGiven(session(Boolean.TRUE, Instant.now().minusSeconds(60))));
  }

  private HttpSession session(Boolean mfaValidated, Instant expiration) {
    HttpSession session = mock(HttpSession.class);
    when(session.getAttribute("mfaValidated")).thenReturn(mfaValidated);
    when(session.getAttribute("mfaExpiration")).thenReturn(expiration);
    return session;
  }
}
