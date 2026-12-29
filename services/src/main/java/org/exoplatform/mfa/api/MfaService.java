package org.exoplatform.mfa.api;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.exoplatform.commons.api.settings.ExoFeatureService;
import org.exoplatform.commons.api.settings.SettingService;
import org.exoplatform.commons.api.settings.SettingValue;
import org.exoplatform.commons.api.settings.data.Context;
import org.exoplatform.commons.api.settings.data.Scope;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.mfa.storage.MfaStorage;
import org.exoplatform.mfa.storage.dto.RevocationRequest;
import org.exoplatform.services.listener.Event;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.Identity;

public class MfaService {

  public static final String                    MFA_FEATURE               = "mfa";

  private static final String                   MFA_SYSTEM_SETTING        = "mfaSystem";

  private static final String                   MFA_PROTECTED_GROUPS      = "protectedGroups";

  private static final String                   MFA_PROTECTED_NAVIGATIONS = "protectedGroupNavigations";

  private final String                          defaultMfaSystem;

  private ExoFeatureService                     featureService;

  private SettingService                        settingService;

  private final String                          defaultProtectedNavigations;

  private final String                          defaultProtectedGroups;

  private MfaStorage                            mfaStorage;

  private ListenerService                       listenerService;

  private static final Log                      LOG                       = ExoLogger.getLogger(MfaService.class);

  private Map<String, MfaSystemComponentPlugin> mfaSystemServices;

  public MfaService(InitParams initParams,
                    MfaStorage mfaStorage,
                    ExoFeatureService featureService,
                    SettingService settingService,
                    ListenerService listenerService) {
    this.featureService = featureService;
    this.settingService = settingService;
    this.listenerService = listenerService;
    this.mfaStorage = mfaStorage;
    this.mfaSystemServices = new HashMap<>();
    this.defaultProtectedNavigations = initParams.getValueParam(MFA_PROTECTED_NAVIGATIONS).getValue();
    this.defaultProtectedGroups = initParams.getValueParam(MFA_PROTECTED_GROUPS).getValue();
    this.defaultMfaSystem = initParams.getValueParam(MFA_SYSTEM_SETTING).getValue();
  }

  public MfaSystemService getMfaSystemService(String type) {
    return mfaSystemServices.get(type).getMfaSystemService();
  }

  public void addConnector(MfaSystemComponentPlugin mfaSystemComponentPlugin) {
    this.mfaSystemServices.put(mfaSystemComponentPlugin.getMfaSystemService().getType(), mfaSystemComponentPlugin);
  }

  public boolean isProtectedUri(String requestUri) {
    return readList(MFA_PROTECTED_NAVIGATIONS, defaultProtectedNavigations).stream().anyMatch(requestUri::contains);
  }

  public boolean currentUserIsInProtectedGroup(Identity identity) {
    return getProtectedGroups().stream().anyMatch(identity::isMemberOf);
  }

  public String getMfaSystem() {
    String mfaSystem = readSetting(MFA_SYSTEM_SETTING, defaultMfaSystem);
    return mfaSystem.isEmpty() ? defaultMfaSystem : mfaSystem;
  }

  public MfaSystemService getMfaSystemService() {
    return this.mfaSystemServices.get(getMfaSystem()).getMfaSystemService();
  }

  public boolean addRevocationRequest(String username, String mfaType) {
    if (!hasRevocationRequest(username, mfaType)) {
      RevocationRequest revocationRequest = new RevocationRequest();
      revocationRequest.setUser(username);
      revocationRequest.setType(mfaType);
      mfaStorage.createRevocationRequest(revocationRequest);
      try {
        listenerService.broadcast(new Event("mfa.listener.create.revocation.request", null, username));
      } catch (Exception e) {
        LOG.error("Error when broadcasting mfa revocation request event", e);
      }
      return true;
    } else {
      return false;
    }
  }

  public boolean hasRevocationRequest(String username, String mfaType) {
    return mfaStorage.countByUsernameAndType(username, mfaType) > 0;
  }

  public void deleteRevocationRequest(String username, String type) {
    mfaStorage.deleteRevocationRequest(username, type);
  }

  public List<RevocationRequest> getAllRevocationRequests() {
    return mfaStorage.findAll();
  }

  public RevocationRequest getRevocationRequestById(Long id) {
    return mfaStorage.findById(id);
  }

  public void confirmRevocationRequest(Long id) {
    RevocationRequest revocationRequest = mfaStorage.findById(id);
    String type = revocationRequest.getType();
    mfaSystemServices.get(type).getMfaSystemService().removeSecret(revocationRequest.getUser());
    mfaStorage.deleteById(id);
  }

  public void cancelRevocationRequest(Long id) {
    mfaStorage.deleteById(id);
  }

  public List<String> getAvailableMfaSystems() {
    return new ArrayList<>(this.mfaSystemServices.keySet());
  }

  public void saveActiveFeature(String status) {
    featureService.saveActiveFeature(MFA_FEATURE, Boolean.parseBoolean(status));
  }

  public boolean setMfaSystem(String mfaSystem) {
    if (mfaSystemServices.containsKey(mfaSystem)) {
      settingService.set(Context.GLOBAL, Scope.GLOBAL, MFA_SYSTEM_SETTING, new SettingValue<>(mfaSystem));
      return true;
    } else {
      return false;
    }
  }

  public boolean isMfaFeatureActivated() {

    return featureService.isActiveFeature(MFA_FEATURE);
  }

  public void saveProtectedGroups(String groups) {
    settingService.set(Context.GLOBAL, Scope.GLOBAL, MFA_PROTECTED_GROUPS, new SettingValue<>(groups));
  }

  public List<String> getProtectedGroups() {
    return readList(MFA_PROTECTED_GROUPS, defaultProtectedGroups);
  }

  public void saveProtectedNavigations(String navigations) {
    settingService.set(Context.GLOBAL, Scope.GLOBAL, MFA_PROTECTED_NAVIGATIONS, new SettingValue<>(navigations));
  }

  public void deleteProtectedNavigations(String navigation) {
    // Read past the cache, which can be behind the store: the whole list is saved
    SettingValue<?> storedValue = settingService.getFromStore(Context.GLOBAL, Scope.GLOBAL, MFA_PROTECTED_NAVIGATIONS);
    saveProtectedNavigations(splitList(valueOrDefault(storedValue, defaultProtectedNavigations)).stream()
                                                                                                .filter(nav -> !nav.equals(navigation))
                                                                                                .collect(Collectors.joining(",")));
  }

  public List<MfaNavigations> getProtectedNavigations() {
    List<String> protectedNavigations = readList(MFA_PROTECTED_NAVIGATIONS, defaultProtectedNavigations);
    List<MfaNavigations> mfaNavigations = new LinkedList<>();
    for (int i = 0; i < protectedNavigations.size(); i++) {
      MfaNavigations mfaNavigations1 = new MfaNavigations();
      mfaNavigations1.setId(protectedNavigations.get(i));
      mfaNavigations.add(mfaNavigations1);
    }
    return mfaNavigations;
  }

  private List<String> readList(String key, String defaultValue) {
    return splitList(readSetting(key, defaultValue));
  }

  /**
   * Reads the setting at each use through the cache of the settings. A save
   * evicts the value on its server and invalidates it asynchronously on the
   * other ones: a load in flight there can keep the former value until the entry
   * expires. A read that fails raises an exception, so that it is never taken
   * for a setting that isn't stored.
   *
   * @param key the setting key
   * @param defaultValue the value of the configuration, when nothing is stored
   * @return the stored value, even empty, or the default one
   */
  private String readSetting(String key, String defaultValue) {
    return valueOrDefault(settingService.getOrThrow(Context.GLOBAL, Scope.GLOBAL, key), defaultValue);
  }

  private String valueOrDefault(SettingValue<?> settingValue, String defaultValue) {
    return settingValue == null || settingValue.getValue() == null ? defaultValue : settingValue.getValue().toString();
  }

  private List<String> splitList(String value) {
    return Arrays.stream(value.split(",")).filter(s -> !s.isEmpty()).collect(Collectors.toList());
  }
}
