<template>
  <v-app>
    <v-container class="pa-0">
      <div
        align="center"
        justify="center">
        <div v-if="screen === 'askToken' || screen === 'registration'">
          <h class="font-weight-bold titleClass pb-3">{{ $t('mfa.otp.access.title') }}</h>
          <div class="otpAccessBlock lockIcon mt-5">
          </div>
        </div>
        <div v-if="screen === 'registration'">
          <div class="messageClass">1. {{ $t('mfa.otp.registration.step1') }}</div>
          <div class="messageClass">2. {{ $t('mfa.otp.registration.step2') }}</div>
        </div>
        <div id="qrCode"></div>
        <div v-if="screen === 'registration'">
          <div class="messageClass">
            {{ $t('mfa.otp.registration.alternativeStep2') }}<br>
            {{ secret }}
          </div>
          <div class="messageClass">3. {{ $t('mfa.otp.registration.step3') }}</div>
        </div>
        <div v-if="screen === 'askToken'">
          <div class="messageClass">{{ $t('mfa.otp.registration.step3') }}</div>
        </div>
        <div v-if="screen === 'askToken' || screen === 'registration'">
          <form
            id="otpForm"
            @submit.prevent="onSubmit">
            <input
              id="tokenInput"
              v-model="token"
              :placeholder="$t('mfa.otp.access.token.placeholder')"
              class="ignore-vuetify-classes"
              required
              type="text"
              name="token">
            <button class="btn btn-primary">
              {{ $t('mfa.otp.access.button.confirm') }}
            </button>
          </form>
          <div
            v-if="invalidCode"
            id="otpInvalidCode"
            class="text-body error--text mt-2"
            role="alert">
            {{ $t('mfa.otp.access.token.invalid') }}
          </div>
          <div
            class="helpMessageClass mt-5 font-italic"
            v-if="screen === 'askToken'">
            {{ $t('mfa.otp.access.help.line1') }}<br>
            {{ $t('mfa.otp.access.help.line2') }}
            <a
              href="javascript:void(0)"
              class="font-weight-bold"
              @click="askRevocation">
              {{ $t('mfa.otp.access.help.link') }}
            </a>{{ $t('mfa.otp.access.help.line3') }}
          </div>
        </div>
        <div v-if="screen === 'error'">
          <div class="otpAccessBlock lockIcon">
            <i class="uiIconCloseCircled closeCircledIconColor"></i>
          </div>
          <div class="font-italic messageClass">{{ $t('mfa.otp.access.echec') }}</div>
        </div>
      </div>
    </v-container>
  </v-app>
</template>
<script>
// what an address of the platform can't hold, as on the sign-in page: a control character, a backslash,
// %00, %0a, %0d or an encoded backslash
// eslint-disable-next-line no-control-regex -- the control characters the server refuses
const REFUSED_IN_ADDRESS = /[\u0000-\u001F\u007F-\u009F\\]|%(00|0a|0d|5c)/i;
const ENCODED_SLASH = /%2f/i;

export default {
  data() {
    return {
      token: '',
      screen: '',
      secret: '',
      secretSrc: '',
      invalidCode: false,
    };
  },
  mounted() {
    this.$nextTick().then(() => this.$root.$emit('application-loaded'));
  },
  created() {
    window.setTimeout(() => {
      this.checkRegistration();
    }, 1000);
  },
  methods: {
    getQueryParam(paramName) {
      const uri = window.location.search.substring(1);
      const params = new URLSearchParams(uri);
      return params.get(paramName);
    },
    // the rule of the sign-in page: an address of the platform, else its home page. Unlike on that page,
    // an encoded slash is accepted in the parameters of the address, not before them.
    toPlatformAddress(address) {
      const home = eXo.env.portal.context;
      const value = address?.trim();
      if (!value || !value.startsWith('/') || value.startsWith('//') || REFUSED_IN_ADDRESS.test(value)) {
        return home;
      }
      // the parameters start at a "?" that no "#" precedes
      const separator = value.search(/[?#]/);
      if (ENCODED_SLASH.test(value[separator] === '?' ? value.slice(0, separator) : value)) {
        return home;
      }
      const url = new URL(value, window.location.origin);
      const target = `${url.pathname}${url.search}${url.hash}`;
      // the resolved path never starts with "//", whatever the context
      return !target.startsWith('//') && (target === home || target.startsWith(`${home}/`)) ? target : home;
    },
    changeScreen(screen) {
      this.screen = screen;
    },
    checkRegistration() {
      fetch(`${eXo.env.portal.context}/${eXo.env.portal.rest}/otp/checkRegistration`, {
        method: 'GET',
        credentials: 'include',
      }).then(resp => resp && resp.ok && resp.json())
        .then(data => {
          if (data.result && data.result === 'true') {
            this.changeScreen('askToken');
            this.$nextTick().then(() => {
              document.getElementById('tokenInput').focus();
            });
          } else {
            this.startRegistration();
          }
        });
    },
    startRegistration() {
      fetch(`${eXo.env.portal.context}/${eXo.env.portal.rest}/otp/generateSecret`, {
        method: 'GET',
        credentials: 'include',
      }).then(resp => resp && resp.ok && resp.json())
        .then(data => {
          if (data.secret) {
            window.require(['SHARED/qrcode'], () => {
              this.secret=data.secret;
              this.changeScreen('registration');
              new window.QRCode(document.getElementById('qrCode'), {text: data.url});
            });
          } else {
            this.changeScreen('error');
          }
        });
    },
    onSubmit() {
      this.invalidCode = false;
      fetch(`${eXo.env.portal.context}/${eXo.env.portal.rest}/otp/verify?token=${encodeURIComponent(this.token)}`, {
        method: 'GET',
        credentials: 'include',
      }).then(resp => resp && resp.ok && resp.json())
        .then(data => {
          // the result is the text "true" or "false"
          if (data.result === 'true') {
            window.location.href = this.toPlatformAddress(this.getQueryParam('initialUri'));
          } else if (data.result === 'false') {
            this.invalidCode = true;
            this.token = '';
            document.getElementById('tokenInput').focus();
          }
        });
    },
    askRevocation() {
      fetch(`${eXo.env.portal.context}/${eXo.env.portal.rest}/mfa/revocations`, {
        method: 'POST',
        credentials: 'include',
        body: 'OTP'
      }).then(resp => resp && resp.ok && resp.json())
        .then(data => {
          const message = data?.result  === 'true' && this.$t('mfa.otp.access.revocation.success') || this.$t('mfa.otp.access.revocation.warning');
          const type = data?.result  === 'true' && 'success' || 'warning';
          document.dispatchEvent(new CustomEvent('alert-message', {detail: {
              alertType: type,
              alertMessage: message,
            }}));
        })
    },
  },
};
</script>
