/*
 * Copyright (C) 2026 eXo Platform SAS.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License
 * as published by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program. If not, see <gnu.org/licenses>.
 */
package org.exoplatform.mfa.filter;

import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.junit.After;
import org.junit.Test;
import org.mockito.MockedStatic;

import org.exoplatform.commons.api.settings.ExoFeatureService;
import org.exoplatform.commons.api.settings.SettingService;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.ValueParam;
import org.exoplatform.mfa.api.MfaService;
import org.exoplatform.mfa.storage.MfaStorage;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;

public class MfaFilterSettingsReadTest {

  @After
  public void tearDown() {
    ConversationState.setCurrent(null);
  }

  @Test
  public void testNoPageIsServedWhenTheSettingsCannotBeRead() throws Exception {
    SettingService settingService = mock(SettingService.class);
    when(settingService.getOrThrow(any(), any(), any())).thenThrow(new IllegalStateException("The setting could not be read"));
    ExoFeatureService featureService = mock(ExoFeatureService.class);
    when(featureService.isActiveFeature(MfaService.MFA_FEATURE)).thenReturn(true);
    MfaService mfaService = new MfaService(configuration(),
                                           mock(MfaStorage.class),
                                           featureService,
                                           settingService,
                                           mock(ListenerService.class));
    PortalContainer container = mock(PortalContainer.class);
    when(container.getComponentInstanceOfType(MfaService.class)).thenReturn(mfaService);
    HttpServletRequest request = mock(HttpServletRequest.class);
    when(request.getRemoteUser()).thenReturn("john");
    when(request.getRequestURI()).thenReturn("/portal/dw/spaces");
    when(request.getSession()).thenReturn(mock(HttpSession.class));
    HttpServletResponse response = mock(HttpServletResponse.class);
    FilterChain chain = mock(FilterChain.class);
    ConversationState.setCurrent(new ConversationState(new Identity("john")));
    MfaFilter filter = new MfaFilter();

    try (MockedStatic<PortalContainer> portalContainer = mockStatic(PortalContainer.class)) {
      portalContainer.when(PortalContainer::getInstance).thenReturn(container);

      assertThrows(IllegalStateException.class, () -> filter.doFilter(request, response, chain));
      verify(chain, never()).doFilter(any(), any());
    }
  }

  private InitParams configuration() {
    InitParams initParams = new InitParams();
    initParams.addParam(valueParam("protectedGroupNavigations", "/portal/g/:platform:administrators"));
    initParams.addParam(valueParam("protectedGroups", "/platform/administrators"));
    initParams.addParam(valueParam("mfaSystem", "OTP"));
    return initParams;
  }

  private ValueParam valueParam(String name, String value) {
    ValueParam valueParam = new ValueParam();
    valueParam.setName(name);
    valueParam.setValue(value);
    return valueParam;
  }
}
