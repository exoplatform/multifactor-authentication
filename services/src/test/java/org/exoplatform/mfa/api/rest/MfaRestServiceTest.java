package org.exoplatform.mfa.api.rest;

import org.exoplatform.commons.api.settings.ExoFeatureService;
import org.exoplatform.mfa.api.MfaService;
import org.exoplatform.mfa.api.MfaSystemComponentPlugin;
import org.exoplatform.mfa.api.MfaSystemService;
import org.exoplatform.mfa.api.otp.OtpService;
import org.exoplatform.mfa.rest.mfa.MfaRestService;
import org.exoplatform.mfa.rest.otp.OtpRestService;
import org.exoplatform.mfa.storage.dto.RevocationRequest;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.idm.UserDAOImpl;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;

import javax.ws.rs.core.Response;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;


import static org.mockito.Mockito.doNothing;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class MfaRestServiceTest {

  MfaRestService mfaRestService;

  HttpServletRequest request;

  @Mock
  MfaService mfaService;

  @Before
  public void setUp() {
    mfaService=mock(MfaService.class);
    mfaRestService = new MfaRestService(mfaService);
    request = mock(HttpServletRequest.class);
  }
  private void startSessionAs(String username) {
    Identity identity = new Identity(username);
    ConversationState state = new ConversationState(identity);
    ConversationState.setCurrent(state);
  }

  @Test
  public void testAddNonExistingRevocationRequest() {
    String user = "john";
    String mfaSystem = "otp";
    startSessionAs(user);
    when(mfaService.addRevocationRequest(user, mfaSystem)).thenReturn(true);
    Response response = mfaRestService.addRevocationRequest(mfaSystem);
    assertEquals(200,response.getStatus());
    assertEquals("{\"result\":\"true\"}",response.getEntity().toString());
    verify(mfaService,times(1)).addRevocationRequest(user, mfaSystem);
  }

  @Test
  public void testAddExistingRevocationRequest() {
    String user = "john";
    String mfaSystem = "otp";
    startSessionAs(user);
    when(mfaService.addRevocationRequest(user, mfaSystem)).thenReturn(false);
    Response response = mfaRestService.addRevocationRequest(mfaSystem);
    assertEquals(200,response.getStatus());
    assertEquals("{\"result\":\"false\"}",response.getEntity().toString());

    verify(mfaService,times(1)).addRevocationRequest(user, mfaSystem);
  }

  @Test
  public void testGetRevocationRequest() {
    String user = "root";
    startSessionAs(user);

    List<RevocationRequest> revocationRequests = new ArrayList<>();
    revocationRequests.add(new RevocationRequest(0L,"john","otp"));
    revocationRequests.add(new RevocationRequest(1L,"mary","otp"));
    when(mfaService.getAllRevocationRequests()).thenReturn(revocationRequests);

    Response response = mfaRestService.getRevocationRequests();
    assertEquals(200,response.getStatus());
    assertEquals(
        "{\"requests\":["
                     + "{\"type\":\"otp\",\"id\":0,\"username\":\"john\"}," + "{\"type\":\"otp\",\"id\":1,\"username\":\"mary\"}"
            + "]}",response.getEntity().toString());

  }


  @Test
  public void testCancelRevocationRequest() {
    String user = "root";
    startSessionAs(user);
    RevocationRequest revocationRequest =new RevocationRequest(0L,"john","otp");
    when(mfaService.getRevocationRequestById(0l)).thenReturn(revocationRequest);
    doNothing().when(mfaService).cancelRevocationRequest(0L);
    Response response = mfaRestService.updateRevocationRequests(request, "0","cancel");
    assertEquals(200,response.getStatus());
    verify(mfaService,times(1)).cancelRevocationRequest(0L);
  }

  @Test
  public void testConfirmRevocationRequest() {
    String user = "root";
    startSessionAs(user);
    RevocationRequest revocationRequest =new RevocationRequest(0L,"john","otp");
    when(mfaService.getRevocationRequestById(0l)).thenReturn(revocationRequest);
    doNothing().when(mfaService).confirmRevocationRequest(0L);
    Response response = mfaRestService.updateRevocationRequests(request, "0","confirm");
    assertEquals(200,response.getStatus());
    verify(mfaService,times(1)).confirmRevocationRequest(0L);
  }

  @Test
  public void testUpdateNonExistingRevocationRequest() {
    String user = "root";
    startSessionAs(user);
    when(mfaService.getRevocationRequestById(0l)).thenReturn(null);
    doNothing().when(mfaService).confirmRevocationRequest(0L);
    Response response = mfaRestService.updateRevocationRequests(request, "0","confirm");
    assertEquals(400,response.getStatus());
    verify(mfaService,times(0)).confirmRevocationRequest(0L);
    verify(mfaService,times(0)).cancelRevocationRequest(0L);
  }

  @Test
  public void testUpdateNonValidStatusRevocationRequest() {
    String user = "root";
    startSessionAs(user);
    RevocationRequest revocationRequest =new RevocationRequest(0L,"john","otp");
    when(mfaService.getRevocationRequestById(0l)).thenReturn(revocationRequest);
    doNothing().when(mfaService).confirmRevocationRequest(0L);
    Response response = mfaRestService.updateRevocationRequests(request, "0","nonValidStatus");
    assertEquals(400,response.getStatus());
    verify(mfaService,times(0)).confirmRevocationRequest(0L);
    verify(mfaService,times(0)).cancelRevocationRequest(0L);
  }
  
  @Test
  public void testChangeMfaFeatureActivation() {
    Response response = mfaRestService.changeMfaFeatureActivation(request, "true");

    assertEquals(200 ,response.getStatus());
    verify(mfaService,times(1)).saveActiveFeature("true");
  }

  @Test
  public void testChangeMfaSystemWithExistingOne() {
    when(mfaService.setMfaSystem("oidc")).thenReturn(true);
    Response response = mfaRestService.changeMfaSystem(request, "oidc");
    assertEquals(200 ,response.getStatus());
    verify(mfaService,times(1)).setMfaSystem("oidc");
  }
  @Test
  public void testChangeMfaSystemWithNonExistingOne() {
    when(mfaService.setMfaSystem("oidc")).thenReturn(false);
    Response response = mfaRestService.changeMfaSystem(request, "oidc");
    assertEquals(400 ,response.getStatus());
    verify(mfaService,times(1)).setMfaSystem("oidc");
  }

  @Test
  public void testGetProtectedGroups() {
    Response response = mfaRestService.getProtectedGroups();

    assertEquals(200 ,response.getStatus());
    verify(mfaService,times(1)).getProtectedGroups();
  }

  @Test
  public void testSaveProtectedGroups() {
    Response response = mfaRestService.saveProtectedGroups(request, "/platform/users, /platform/rewarding");

    assertEquals(200 ,response.getStatus());
    verify(mfaService,times(1)).saveProtectedGroups("/platform/users, /platform/rewarding");
  }

  @Test
  public void testGetMfaSystems() {
    Response response = mfaRestService.getAvalailableMfaSystems();

    assertEquals(200 ,response.getStatus());
    verify(mfaService,times(1)).getAvailableMfaSystems();
  }

  @Test
  public void testGetProtectedNavigations() {
    Response response = mfaRestService.getProtectedNavigations();

    assertEquals(200 ,response.getStatus());
    verify(mfaService,times(1)).getProtectedNavigations();
  }

  @Test
  public void testDeleteNavigation() {
    Response response = mfaRestService.deleteNavigation(request, "UsersManegement");

    assertEquals(200 ,response.getStatus());
    verify(mfaService,times(1)).deleteProtectedNavigations("UsersManegement");
  }

  @Test
  public void testSaveProtectedNavigations() {
    Response response = mfaRestService.saveProtectedNavigations(request, "UsersManegement, GroupsManegement");

    assertEquals(200 ,response.getStatus());
    verify(mfaService,times(1)).saveProtectedNavigations("UsersManegement, GroupsManegement");
  }

  @Test
  public void testChangesAreRefusedWithoutASession() {
    assertEveryChangeIsRefused();
  }

  @Test
  public void testChangesAreRefusedBeforeTheCodeIsGiven() {
    openSession(null);
    assertEveryChangeIsRefused();
  }

  @Test
  public void testChangesAreRefusedAfterAWrongCode() {
    openSession(Boolean.FALSE);
    assertEveryChangeIsRefused();
  }

  @Test
  public void testChangesAreDoneAfterTheCode() {
    when(mfaService.isMfaFeatureActivated()).thenReturn(true);
    openSession(Boolean.TRUE);
    assertEveryChangeIsDone();
  }

  @Test
  public void testChangesAreDoneWhileTheFeatureIsOff() {
    assertEveryChangeIsDone();
  }

  @Test
  public void testReadsAndTheUsersOwnRequestNeedNoCode() {
    startSessionAs("john");
    when(mfaService.isMfaFeatureActivated()).thenReturn(true);
    when(mfaService.getMfaSystemService()).thenReturn(mock(MfaSystemService.class));

    assertEquals(200, mfaRestService.getMfaSystem(request).getStatus());
    assertEquals(200, mfaRestService.getAvalailableMfaSystems().getStatus());
    assertEquals(200, mfaRestService.getRevocationRequests().getStatus());
    assertEquals(200, mfaRestService.getProtectedGroups().getStatus());
    assertEquals(200, mfaRestService.getProtectedNavigations().getStatus());
    assertEquals(200, mfaRestService.addRevocationRequest("otp").getStatus());
    verify(mfaService).addRevocationRequest("john", "otp");
  }

  /** Each call that changes a setting or answers a revocation request */
  private Map<String, Function<HttpServletRequest, Response>> changes() {
    Map<String, Function<HttpServletRequest, Response>> changes = new LinkedHashMap<>();
    changes.put("activation", r -> mfaRestService.changeMfaFeatureActivation(r, "false"));
    changes.put("system", r -> mfaRestService.changeMfaSystem(r, "OTP"));
    changes.put("protected groups", r -> mfaRestService.saveProtectedGroups(r, "/platform/users"));
    changes.put("protected pages", r -> mfaRestService.saveProtectedNavigations(r, "/portal/dw/tasks"));
    changes.put("protected page removal", r -> mfaRestService.deleteNavigation(r, "/portal/dw/tasks"));
    changes.put("revocation confirmation", r -> mfaRestService.updateRevocationRequests(r, "0", "confirm"));
    changes.put("revocation refusal", r -> mfaRestService.updateRevocationRequests(r, "0", "cancel"));
    return changes;
  }

  private void openSession(Boolean mfaValidated) {
    HttpSession session = mock(HttpSession.class);
    when(session.getAttribute("mfaValidated")).thenReturn(mfaValidated);
    when(request.getSession(false)).thenReturn(session);
  }

  private void assertEveryChangeIsRefused() {
    when(mfaService.isMfaFeatureActivated()).thenReturn(true);

    changes().forEach((name, change) -> {
      Response response = change.apply(request);
      assertEquals(name, 403, response.getStatus());
      assertEquals(name, "MFA_CODE_REQUIRED", response.getEntity());
    });
    // nothing is read nor written: the service is only asked whether the feature is on
    verify(mfaService, times(changes().size())).isMfaFeatureActivated();
    verifyNoMoreInteractions(mfaService);
    verify(request, never()).getSession();
  }

  private void assertEveryChangeIsDone() {
    when(mfaService.setMfaSystem("OTP")).thenReturn(true);
    when(mfaService.getRevocationRequestById(0L)).thenReturn(new RevocationRequest(0L, "john", "otp"));

    changes().forEach((name, change) -> assertEquals(name, 200, change.apply(request).getStatus()));

    verify(mfaService).saveActiveFeature("false");
    verify(mfaService).setMfaSystem("OTP");
    verify(mfaService).saveProtectedGroups("/platform/users");
    verify(mfaService).saveProtectedNavigations("/portal/dw/tasks");
    verify(mfaService).deleteProtectedNavigations("/portal/dw/tasks");
    verify(mfaService).confirmRevocationRequest(0L);
    verify(mfaService).cancelRevocationRequest(0L);
  }
}
