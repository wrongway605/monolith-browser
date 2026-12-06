package com.monolith.browser.engine

import com.monolith.browser.data.BrowserProfile
import com.monolith.browser.data.SecurityLevel
import org.json.JSONArray
import org.json.JSONObject
import java.util.TimeZone

object FingerprintScriptBuilder {

    fun build(profile: BrowserProfile, securityLevel: SecurityLevel): String {
        if (securityLevel == SecurityLevel.PARANOID) return ""

        val identityScript = buildIdentityAndDisplayScript(profile, securityLevel)
        val hardwareScript = buildAntiLinkingHardwareScript(profile)

        return """
            (function() {
              'use strict';
              if (window.__monolithV2Injected) return;

              const spoofedFns = new WeakMap();
              const maskFn = (fn, name) => {
                spoofedFns.set(fn, 'function ' + name + '() { [native code] }');
                return fn;
              };

              const patchWindow = (win) => {
                if (!win) return;
                try {
                  if (win.__monolithV2Injected) return;
                  Object.defineProperty(win, '__monolithV2Injected', {
                    value: true,
                    configurable: false,
                    enumerable: false
                  });
                } catch (_) {
                  return;
                }

                try {
                  // 0. Mask Function.prototype.toString() as [native code]
                  const nativeToString = win.Function.prototype.toString;
                  const patchedToString = new Proxy(nativeToString, {
                    apply(target, thisArg, args) {
                      if (spoofedFns.has(thisArg)) {
                        return spoofedFns.get(thisArg);
                      }
                      return Reflect.apply(target, thisArg, args);
                    }
                  });
                  spoofedFns.set(patchedToString, 'function toString() { [native code] }');
                  win.Function.prototype.toString = patchedToString;

                  $identityScript
                  $hardwareScript

                  // 13. Propagate patches into dynamically created iframes
                  if (win.HTMLIFrameElement && win.HTMLIFrameElement.prototype) {
                    const cwDesc = Object.getOwnPropertyDescriptor(win.HTMLIFrameElement.prototype, 'contentWindow');
                    if (cwDesc && cwDesc.get) {
                      Object.defineProperty(win.HTMLIFrameElement.prototype, 'contentWindow', {
                        get: maskFn(function() {
                          const cw = cwDesc.get.call(this);
                          if (cw) patchWindow(cw);
                          return cw;
                        }, 'get contentWindow'),
                        configurable: true
                      });
                    }
                    const cdDesc = Object.getOwnPropertyDescriptor(win.HTMLIFrameElement.prototype, 'contentDocument');
                    if (cdDesc && cdDesc.get) {
                      Object.defineProperty(win.HTMLIFrameElement.prototype, 'contentDocument', {
                        get: maskFn(function() {
                          const cd = cdDesc.get.call(this);
                          if (cd && cd.defaultView) patchWindow(cd.defaultView);
                          return cd;
                        }, 'get contentDocument'),
                        configurable: true
                      });
                    }
                  }
                } catch (_) {}
              };

              patchWindow(window);
            })();
        """.trimIndent()
    }

    private fun buildIdentityAndDisplayScript(
        profile: BrowserProfile,
        securityLevel: SecurityLevel
    ): String {
        val device = profile.resolvedDevicePreset
        val languagesList = profile.acceptLanguage
            .split(",")
            .map { it.substringBefore(";").trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { listOf(profile.primaryLocale) }

        val jsLangs = JSONArray(languagesList).toString()
        val jsLocale = JSONObject.quote(profile.primaryLocale)
        val jsTz = JSONObject.quote(profile.timezoneId)
        val jsPlatform = JSONObject.quote(profile.platform)
        val jsModel = JSONObject.quote(device.model)
        val jsPlatformVer = JSONObject.quote(device.platformVersion)
        val jsChromeMajor = JSONObject.quote(device.chromeMajorVersion)
        val jsChromeFull = JSONObject.quote(device.chromeFullVersion)

        val liveOffsetMinutes = TimeZone.getTimeZone(profile.timezoneId)
            .getOffset(System.currentTimeMillis()) / 60000
        val jsTzOffset = -liveOffsetMinutes

        val seed = (profile.canvasSeed and 0x7FFFFFFFL).toInt()
        val blockMediaCapture = securityLevel == SecurityLevel.SAFER

        return """
              const SEED = $seed;
              const SPOOF_TZ = $jsTz;
              const SPOOF_TZ_OFFSET = $jsTzOffset;
              const SPOOF_LOCALE = $jsLocale;
              const SPOOF_LANGS = Object.freeze($jsLangs);
              const SPOOF_PLATFORM = $jsPlatform;
              const SPOOF_MODEL = $jsModel;
              const SPOOF_PLATFORM_VER = $jsPlatformVer;
              const CHROME_MAJOR = $jsChromeMajor;
              const CHROME_FULL = $jsChromeFull;
              const SPOOF_CORES = ${profile.hardwareConcurrency};
              const SPOOF_MEMORY = ${profile.deviceMemory};
              const SPOOF_W = ${profile.screenWidth};
              const SPOOF_H = ${profile.screenHeight};
              const SPOOF_DPR = ${profile.devicePixelRatio};
              const SPOOF_LAT = ${profile.latitude};
              const SPOOF_LNG = ${profile.longitude};
              const BLOCK_MEDIA_CAPTURE = $blockMediaCapture;

              function mulberry32(a) {
                return function() {
                  let t = a += 0x6D2B79F5;
                  t = Math.imul(t ^ (t >>> 15), t | 1);
                  t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
                  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
                };
              }

              // 1. Navigator & Client Hints (navigator.userAgentData)
              const navProto = Object.getPrototypeOf(win.navigator);
              const defineNav = (prop, getter) => {
                try {
                  Object.defineProperty(navProto, prop, {
                    get: maskFn(getter, 'get ' + prop),
                    configurable: true
                  });
                } catch (_) {}
              };
              defineNav('language', () => SPOOF_LOCALE);
              defineNav('languages', () => SPOOF_LANGS);
              defineNav('platform', () => SPOOF_PLATFORM);
              defineNav('hardwareConcurrency', () => SPOOF_CORES);
              defineNav('deviceMemory', () => SPOOF_MEMORY);
              defineNav('maxTouchPoints', () => 5);
              defineNav('webdriver', () => false);

              const uaBrands = Object.freeze([
                { brand: 'Google Chrome', version: CHROME_MAJOR },
                { brand: 'Chromium', version: CHROME_MAJOR },
                { brand: 'Not_A Brand', version: '24' }
              ]);
              const uaFullBrands = Object.freeze([
                { brand: 'Google Chrome', version: CHROME_FULL },
                { brand: 'Chromium', version: CHROME_FULL },
                { brand: 'Not_A Brand', version: '24.0.0.0' }
              ]);
              const uaDataObj = {
                brands: uaBrands,
                mobile: true,
                platform: 'Android',
                getHighEntropyValues: maskFn(function() {
                  return Promise.resolve({
                    brands: uaBrands,
                    mobile: true,
                    platform: 'Android',
                    platformVersion: SPOOF_PLATFORM_VER,
                    model: SPOOF_MODEL,
                    architecture: '',
                    bitness: '',
                    uaFullVersion: CHROME_FULL,
                    fullVersionList: uaFullBrands,
                    wow64: false
                  });
                }, 'getHighEntropyValues'),
                toJSON: maskFn(function() {
                  return { brands: uaBrands, mobile: true, platform: 'Android' };
                }, 'toJSON')
              };
              defineNav('userAgentData', () => uaDataObj);

              // 2. Coherent Mobile Screen & Pixel Ratio
              const screenProto = Object.getPrototypeOf(win.screen);
              const defineScreen = (prop, val) => {
                try {
                  Object.defineProperty(screenProto, prop, {
                    get: maskFn(() => val, 'get ' + prop),
                    configurable: true
                  });
                } catch (_) {}
              };
              defineScreen('width', SPOOF_W);
              defineScreen('height', SPOOF_H);
              defineScreen('availWidth', SPOOF_W);
              defineScreen('availHeight', SPOOF_H);
              try {
                Object.defineProperty(win, 'devicePixelRatio', {
                  get: maskFn(() => SPOOF_DPR, 'get devicePixelRatio'),
                  configurable: true
                });
              } catch (_) {}

              // 3. Timezone & Intl Overrides
              const origResolvedOptions = win.Intl.DateTimeFormat.prototype.resolvedOptions;
              win.Intl.DateTimeFormat.prototype.resolvedOptions = maskFn(function() {
                const opts = origResolvedOptions.apply(this, arguments);
                return Object.assign({}, opts, { timeZone: SPOOF_TZ, locale: SPOOF_LOCALE });
              }, 'resolvedOptions');
              win.Date.prototype.getTimezoneOffset = maskFn(function() {
                return SPOOF_TZ_OFFSET;
              }, 'getTimezoneOffset');

              // 4. Strict WebRTC Block Across ALL Security Levels
              const blockedRtc = maskFn(function() {
                throw new win.DOMException('WebRTC is blocked by Monolith Anti-Linking.', 'SecurityError');
              }, 'RTCPeerConnection');
              ['RTCPeerConnection', 'webkitRTCPeerConnection', 'mozRTCPeerConnection', 'RTCDataChannel'].forEach((key) => {
                try {
                  Object.defineProperty(win, key, {
                    get: maskFn(() => blockedRtc, 'get ' + key),
                    configurable: true
                  });
                } catch (_) {}
              });
        """.trimIndent()
    }
        private fun buildAntiLinkingHardwareScript(profile: BrowserProfile): String {
        val device = profile.resolvedDevicePreset
        val jsVendor = JSONObject.quote(device.webGlVendor)
        val jsRenderer = JSONObject.quote(device.webGlRenderer)

        return """
              const SPOOF_VENDOR = $jsVendor;
              const SPOOF_RENDERER = $jsRenderer;
              const BATTERY_LEVEL = ${profile.batteryLevel};
              const BATTERY_CHARGING = ${profile.batteryCharging};

              // 5. Deterministic Canvas Noise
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
              const origToDataURL = win.HTMLCanvasElement.prototype.toDataURL;
              win.HTMLCanvasElement.prototype.toDataURL = maskFn(function() {
                const ctx = this.getContext('2d');
                if (ctx) applyCanvasNoise(ctx, this.width, this.height);
                return origToDataURL.apply(this, arguments);
              }, 'toDataURL');

              // 6. WebGL Vendor & Renderer Matching Device Preset
              const patchWebGL = (proto) => {
                if (!proto || !proto.getParameter) return;
                const origGetParam = proto.getParameter;
                proto.getParameter = maskFn(function(param) {
                  if (param === 37445) return SPOOF_VENDOR;
                  if (param === 37446) return SPOOF_RENDERER;
                  return origGetParam.apply(this, arguments);
                }, 'getParameter');
              };
              if (typeof win.WebGLRenderingContext !== 'undefined') patchWebGL(win.WebGLRenderingContext.prototype);
              if (typeof win.WebGL2RenderingContext !== 'undefined') patchWebGL(win.WebGL2RenderingContext.prototype);

              // 7. AudioContext Deterministic Micro-Noise
              const noisedBuffers = new WeakSet();
              if (typeof win.AudioBuffer !== 'undefined' && win.AudioBuffer.prototype.getChannelData) {
                const origGetChannelData = win.AudioBuffer.prototype.getChannelData;
                win.AudioBuffer.prototype.getChannelData = maskFn(function(channel) {
                  const data = origGetChannelData.apply(this, arguments);
                  if (data && !noisedBuffers.has(this)) {
                    noisedBuffers.add(this);
                    const rand = mulberry32(SEED ^ (channel * 131 + data.length));
                    const step = Math.max(1, Math.floor(data.length / 128));
                    for (let i = 0; i < data.length; i += step) {
                      data[i] = data[i] + ((rand() - 0.5) * 2e-7);
                    }
                  }
                  return data;
                }, 'getChannelData');
              }
              if (typeof win.AnalyserNode !== 'undefined' && win.AnalyserNode.prototype.getFloatFrequencyData) {
                const origFreqData = win.AnalyserNode.prototype.getFloatFrequencyData;
                win.AnalyserNode.prototype.getFloatFrequencyData = maskFn(function(array) {
                  origFreqData.apply(this, arguments);
                  if (array && array.length > 0) {
                    const rand = mulberry32(SEED ^ array.length);
                    const step = Math.max(1, Math.floor(array.length / 64));
                    for (let i = 0; i < array.length; i += step) {
                      array[i] = array[i] + ((rand() - 0.5) * 0.0002);
                    }
                  }
                }, 'getFloatFrequencyData');
              }

              // 8. ClientRects Sub-Pixel Deterministic Jitter (+/- 0.0001)
              const rectRand = mulberry32(SEED ^ 0x51F15E);
              const jitterX = (rectRand() - 0.5) * 0.0002;
              const jitterY = (rectRand() - 0.5) * 0.0002;
              const jitterW = (rectRand() - 0.5) * 0.0002;
              const jitterH = (rectRand() - 0.5) * 0.0002;

              const applyRectJitter = (r) => {
                if (!r) return r;
                const nx = r.x + jitterX;
                const ny = r.y + jitterY;
                const nw = r.width > 0 ? r.width + jitterW : r.width;
                const nh = r.height > 0 ? r.height + jitterH : r.height;
                if (typeof win.DOMRect === 'function') {
                  return new win.DOMRect(nx, ny, nw, nh);
                }
                return {
                  x: nx, y: ny, width: nw, height: nh,
                  top: ny, left: nx, right: nx + nw, bottom: ny + nh,
                  toJSON: function() { return this; }
                };
              };

              const origGetBCR = win.Element.prototype.getBoundingClientRect;
              win.Element.prototype.getBoundingClientRect = maskFn(function() {
                return applyRectJitter(origGetBCR.apply(this, arguments));
              }, 'getBoundingClientRect');

              const origGetCR = win.Element.prototype.getClientRects;
              win.Element.prototype.getClientRects = maskFn(function() {
                const list = origGetCR.apply(this, arguments);
                const out = [];
                for (let i = 0; i < list.length; i++) {
                  out.push(applyRectJitter(list[i]));
                }
                out.item = function(idx) { return out[idx] || null; };
                return out;
              }, 'getClientRects');

              // 9. Sensor Neutralization (DeviceMotion & DeviceOrientation)
              const blockedSensorEvents = new Set(['devicemotion', 'deviceorientation', 'deviceorientationabsolute']);
              const origAddEventListener = win.EventTarget.prototype.addEventListener;
              win.EventTarget.prototype.addEventListener = maskFn(function(type, listener, options) {
                if (typeof type === 'string' && blockedSensorEvents.has(type.toLowerCase())) {
                  return;
                }
                return origAddEventListener.apply(this, arguments);
              }, 'addEventListener');
              ['ondevicemotion', 'ondeviceorientation', 'ondeviceorientationabsolute'].forEach((prop) => {
                try {
                  Object.defineProperty(win, prop, {
                    get: maskFn(() => null, 'get ' + prop),
                    set: maskFn(() => {}, 'set ' + prop),
                    configurable: true
                  });
                } catch (_) {}
              });

              // 10. Battery API Spoofing
              const fakeBattery = {
                charging: BATTERY_CHARGING,
                chargingTime: BATTERY_CHARGING ? 2400 : Infinity,
                dischargingTime: BATTERY_CHARGING ? Infinity : 19200,
                level: BATTERY_LEVEL,
                onchargingchange: null,
                onchargingtimechange: null,
                ondischargingtimechange: null,
                onlevelchange: null,
                addEventListener: maskFn(function() {}, 'addEventListener'),
                removeEventListener: maskFn(function() {}, 'removeEventListener')
              };
              const spoofGetBattery = maskFn(() => Promise.resolve(fakeBattery), 'getBattery');
              defineNav('getBattery', () => spoofGetBattery);

              // 11. MediaDevices Enumeration Spoofing
              const groupHex = (SEED >>> 0).toString(16).padStart(8, '0');
              const fakeDevices = Object.freeze([
                { deviceId: '', kind: 'audioinput', label: '', groupId: 'grp_' + groupHex + '_a1', toJSON: function() { return this; } },
                { deviceId: '', kind: 'videoinput', label: '', groupId: 'grp_' + groupHex + '_v1', toJSON: function() { return this; } },
                { deviceId: '', kind: 'audiooutput', label: '', groupId: 'grp_' + groupHex + '_o1', toJSON: function() { return this; } }
              ]);
              if (win.navigator.mediaDevices) {
                win.navigator.mediaDevices.enumerateDevices = maskFn(
                  () => Promise.resolve(fakeDevices),
                  'enumerateDevices'
                );
                if (BLOCK_MEDIA_CAPTURE) {
                  win.navigator.mediaDevices.getUserMedia = maskFn(
                    () => Promise.reject(new win.DOMException('Media capture blocked.', 'NotAllowedError')),
                    'getUserMedia'
                  );
                }
              }

              // 12. Geolocation Spoofing
              if (win.navigator.geolocation) {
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
                win.navigator.geolocation.getCurrentPosition = maskFn(function(success) {
                  if (typeof success === 'function') setTimeout(() => success(spoofPos()), 15);
                }, 'getCurrentPosition');
                win.navigator.geolocation.watchPosition = maskFn(function(success) {
                  if (typeof success === 'function') setTimeout(() => success(spoofPos()), 15);
                  return 1;
                }, 'watchPosition');
              }
        """.trimIndent()
    }
}
