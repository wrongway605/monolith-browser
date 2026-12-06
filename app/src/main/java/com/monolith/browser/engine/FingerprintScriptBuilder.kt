package com.monolith.browser.engine

import com.monolith.browser.data.BrowserProfile
import com.monolith.browser.data.SecurityLevel
import org.json.JSONArray
import org.json.JSONObject

object FingerprintScriptBuilder {

    fun build(profile: BrowserProfile, securityLevel: SecurityLevel): String {
        if (securityLevel == SecurityLevel.PARANOID) return ""

        val languagesList = profile.acceptLanguage
            .split(",")
            .map { it.substringBefore(";").trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { listOf(profile.primaryLocale) }

        val jsLangs = JSONArray(languagesList).toString()
        val jsLocale = JSONObject.quote(profile.primaryLocale)
        val jsTz = JSONObject.quote(profile.timezoneId)
        val jsPlatform = JSONObject.quote(profile.platform)
        val jsVendor = JSONObject.quote(profile.resolvedUaPreset.webGlVendor)
        val jsRenderer = JSONObject.quote(profile.resolvedUaPreset.webGlRenderer)
        // JS Date.getTimezoneOffset() returns UTC minus local time in minutes
        val jsTzOffset = -profile.utcOffsetMinutes
        val blockWebRtc = securityLevel == SecurityLevel.SAFER
        val seed = (profile.canvasSeed and 0x7FFFFFFFL).toInt()

        return """
            (function() {
              if (window.__monolithInjected) return;
              Object.defineProperty(window, '__monolithInjected', { value: true, configurable: false });

              const SEED = $seed;
              const SPOOF_TZ = $jsTz;
              const SPOOF_TZ_OFFSET = $jsTzOffset;
              const SPOOF_LOCALE = $jsLocale;
              const SPOOF_LANGS = Object.freeze($jsLangs);
              const SPOOF_PLATFORM = $jsPlatform;
              const SPOOF_CORES = ${profile.hardwareConcurrency};
              const SPOOF_MEMORY = ${profile.deviceMemory};
              const SPOOF_LAT = ${profile.latitude};
              const SPOOF_LNG = ${profile.longitude};
              const SPOOF_VENDOR = $jsVendor;
              const SPOOF_RENDERER = $jsRenderer;
              const BLOCK_WEBRTC = $blockWebRtc;

              // Deterministic PRNG (Mulberry32)
              function mulberry32(a) {
                return function() {
                  let t = a += 0x6D2B79F5;
                  t = Math.imul(t ^ (t >>> 15), t | 1);
                  t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
                  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
                };
              }

              // 1. Navigator Overrides
              const navProto = Object.getPrototypeOf(navigator);
              const defineNav = (prop, getter) => {
                try {
                  Object.defineProperty(navProto, prop, { get: getter, configurable: true });
                } catch (_) {}
              };
              defineNav('language', () => SPOOF_LOCALE);
              defineNav('languages', () => SPOOF_LANGS);
              defineNav('platform', () => SPOOF_PLATFORM);
              defineNav('hardwareConcurrency', () => SPOOF_CORES);
              defineNav('deviceMemory', () => SPOOF_MEMORY);
              defineNav('webdriver', () => false);

              // 2. Timezone & Intl Overrides
              const origResolvedOptions = Intl.DateTimeFormat.prototype.resolvedOptions;
              Intl.DateTimeFormat.prototype.resolvedOptions = function() {
                const opts = origResolvedOptions.apply(this, arguments);
                return Object.assign({}, opts, {
                  timeZone: SPOOF_TZ,
                  locale: SPOOF_LOCALE
                });
              };

              Date.prototype.getTimezoneOffset = function() {
                return SPOOF_TZ_OFFSET;
              };

              // 3. Deterministic Canvas Noise
              const applyCanvasNoise = (ctx, width, height) => {
                try {
                  if (!ctx || width <= 0 || height <= 0 || width * height > 2000000) return;
                  const imageData = ctx.getImageData(0, 0, width, height);
                  const data = imageData.data;
                  const rand = mulberry32(SEED ^ (width * 31 + height));
                  const stride = Math.max(4, Math.floor(data.length / 256) * 4);
                  for (let i = 0; i < data.length; i += stride) {
                    const delta = rand() > 0.5 ? 1 : -1;
                    data[i] = Math.min(255, Math.max(0, data[i] + delta));
                  }
                  ctx.putImageData(imageData, 0, 0);
                } catch (_) {}
              };

              const origToDataURL = HTMLCanvasElement.prototype.toDataURL;
              HTMLCanvasElement.prototype.toDataURL = function() {
                const ctx = this.getContext('2d');
                if (ctx) applyCanvasNoise(ctx, this.width, this.height);
                return origToDataURL.apply(this, arguments);
              };

              // 4. WebGL Parameter Spoofing
              const patchWebGL = (proto) => {
                if (!proto || !proto.getParameter) return;
                const origGetParam = proto.getParameter;
                proto.getParameter = function(param) {
                  if (param === 37445) return SPOOF_VENDOR;
                  if (param === 37446) return SPOOF_RENDERER;
                  return origGetParam.apply(this, arguments);
                };
              };
              if (typeof WebGLRenderingContext !== 'undefined') patchWebGL(WebGLRenderingContext.prototype);
              if (typeof WebGL2RenderingContext !== 'undefined') patchWebGL(WebGL2RenderingContext.prototype);

              // 5. Geolocation Spoofing
              if (navigator.geolocation) {
                const spoofPos = () => ({
                  coords: {
                    latitude: SPOOF_LAT,
                    longitude: SPOOF_LNG,
                    accuracy: 24,
                    altitude: null,
                    altitudeAccuracy: null,
                    heading: null,
                    speed: null
                  },
                  timestamp: Date.now()
                });
                navigator.geolocation.getCurrentPosition = function(success) {
                  if (typeof success === 'function') {
                    setTimeout(() => success(spoofPos()), 15);
                  }
                };
                navigator.geolocation.watchPosition = function(success) {
                  if (typeof success === 'function') {
                    setTimeout(() => success(spoofPos()), 15);
                  }
                  return 1;
                };
              }

              // 6. WebRTC Blocking in Safer Mode
              if (BLOCK_WEBRTC) {
                const blockedRtc = function() {
                  throw new DOMException('WebRTC is disabled by Safer security level.', 'SecurityError');
                };
                ['RTCPeerConnection', 'webkitRTCPeerConnection', 'mozRTCPeerConnection'].forEach((key) => {
                  try {
                    Object.defineProperty(window, key, {
                      get: () => blockedRtc,
                      configurable: true
                    });
                  } catch (_) {}
                });
                if (navigator.mediaDevices) {
                  navigator.mediaDevices.getUserMedia = () =>
                    Promise.reject(new DOMException('Media devices blocked.', 'NotAllowedError'));
                }
              }
            })();
        """.trimIndent()
    }
}
