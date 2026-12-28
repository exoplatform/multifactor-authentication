package org.exoplatform.mfa.filter;

import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.container.ExoContainer;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.mfa.api.MfaService;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class MfaFilterTest {

  MockedStatic<PortalContainer> PORTAL_CONTAINER = Mockito.mockStatic(PortalContainer.class);
  MockedStatic<ConversationState> CONVERSATION_STATE = Mockito.mockStatic(ConversationState.class);
  PortalContainer portalContainer = Mockito.mock(PortalContainer.class);
  ConversationState conversationState = Mockito.mock(ConversationState.class);

  @Before
  public void setUp() throws Exception {
    PORTAL_CONTAINER.when(PortalContainer::getInstance).thenReturn(portalContainer);
    CONVERSATION_STATE.when(ConversationState::getCurrent).thenReturn(conversationState);
  }

  @Test
  public void testDoFilter() {
    MfaFilter mfaFilter = new MfaFilter();
    HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);
    HttpServletResponse httpServletResponse = Mockito.mock(HttpServletResponse.class);
    FilterChain chain = Mockito.mock(FilterChain.class);
    MfaService mfaService = Mockito.mock(MfaService.class);
    ConversationState conversationState = Mockito.mock(ConversationState.class);
    HttpSession httpSession = Mockito.mock(HttpSession.class);

    when(httpServletRequest.getRemoteUser()).thenReturn("root");
    when(mfaService.isMfaFeatureActivated()).thenReturn(true);
    Identity identity = new Identity("root");
    when(conversationState.getIdentity()).thenReturn(identity);
    when(ConversationState.getCurrent()).thenReturn(conversationState);
    when(mfaService.currentUserIsInProtectedGroup(identity)).thenReturn(true);
    when(httpServletRequest.getRequestURI()).thenReturn("/portal/dw/protectedUri");
    when(httpServletRequest.getQueryString()).thenReturn("initialUri=/portal/dw/protectedUri");
    when(portalContainer.getComponentInstanceOfType(MfaService.class)).thenReturn(mfaService);
    when(httpServletRequest.getSession()).thenReturn(httpSession);
    try {
      mfaFilter.doFilter(httpServletRequest, httpServletResponse, chain);
      verify(chain,times(0)).doFilter(httpServletRequest, httpServletResponse);
    } catch (IOException | ServletException e) {
      fail();
    }
    when(httpSession.getAttribute("mfaValidated")).thenReturn(Boolean.TRUE);
    when(httpServletRequest.getRequestURI()).thenReturn("/portal/dw/mfa-access?initialUri=/portal/dw/spaces");
    try {
      mfaFilter.doFilter(httpServletRequest, httpServletResponse, chain);
      verify(chain,times(0)).doFilter(httpServletRequest, httpServletResponse);
    } catch (IOException | ServletException e) {
      fail();
    }
  }

  @Test
  public void testKeepsAPathOfThePlatformWithItsQuery() throws Exception {
    assertEquals("/portal/dw/tasks?project=1&name=a%20b", addressAfterTheCode("/portal/dw/tasks?project=1&name=a%20b"));
  }

  @Test
  public void testReturnsHomeWithoutAnAddress() throws Exception {
    assertEquals("/portal", addressAfterTheCode(null));
  }

  @Test
  public void testReturnsHomeForAFullAddress() throws Exception {
    assertEquals("/portal", addressAfterTheCode("https://example.org/portal/dw/home"));
  }

  @Test
  public void testReturnsHomeForAnAddressStartingWithTwoSlashes() throws Exception {
    assertEquals("/portal", addressAfterTheCode("//example.org/portal/dw/home"));
  }

  @Test
  public void testReturnsHomeForAnAddressThatIsNoPath() throws Exception {
    assertEquals("/portal", addressAfterTheCode("mailto:john@example.org"));
  }

  @Test
  public void testReturnsHomeForAnEncodedSlash() throws Exception {
    assertEquals("/portal", addressAfterTheCode("%2F%2Fexample.org"));
    assertEquals("/portal", addressAfterTheCode("/portal/dw%2Fhome"));
  }

  @Test
  public void testReturnsHomeForAnEncodedSlashInAParameter() throws Exception {
    // the server's check refuses it in the parameters too, where the page accepts it
    assertEquals("/portal", addressAfterTheCode("/portal/dw/oeditor?docId=1&backTo=%2Fportal%2Fdw%2Fdocuments"));
  }

  @Test
  public void testReturnsHomeForABackslash() throws Exception {
    assertEquals("/portal", addressAfterTheCode("/portal\\dw\\home"));
  }

  /**
   * Opens the code page with a session that already gave its code.
   *
   * @param initialUri value of the request parameter, as the container gives it
   * @return the address the filter redirects to
   */
  private String addressAfterTheCode(String initialUri) throws IOException, ServletException {
    HttpServletRequest request = mock(HttpServletRequest.class);
    HttpServletResponse response = mock(HttpServletResponse.class);
    HttpSession session = mock(HttpSession.class);
    MfaService mfaService = mock(MfaService.class);
    Identity identity = new Identity("root");
    when(portalContainer.getComponentInstanceOfType(MfaService.class)).thenReturn(mfaService);
    when(conversationState.getIdentity()).thenReturn(identity);
    when(mfaService.isMfaFeatureActivated()).thenReturn(true);
    when(mfaService.currentUserIsInProtectedGroup(identity)).thenReturn(true);
    when(request.getRemoteUser()).thenReturn("root");
    when(request.getSession()).thenReturn(session);
    when(request.getContextPath()).thenReturn("/portal");
    when(request.getRequestURI()).thenReturn("/portal/dw/mfa-access");
    when(request.getParameter("initialUri")).thenReturn(initialUri);
    when(session.getAttribute("mfaValidated")).thenReturn(Boolean.TRUE);

    new MfaFilter().doFilter(request, response, mock(FilterChain.class));

    ArgumentCaptor<String> address = ArgumentCaptor.forClass(String.class);
    verify(response).sendRedirect(address.capture());
    return address.getValue();
  }

  @After
  public void tearDown() throws Exception {
    PORTAL_CONTAINER.close();
    CONVERSATION_STATE.close();
  }
}
