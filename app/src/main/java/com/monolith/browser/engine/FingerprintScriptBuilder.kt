package com.monolith.browser.engine

import com.monolith.browser.data.BrowserProfile
import com.monolith.browser.data.SecurityLevel
import org.json.JSONArray
import org.json.JSONObject
import java.util.TimeZone

object FingerprintScriptBuilder {

    fun build(
        profile: BrowserProfile,
        securityLevel: SecurityLevel,
        googleMode: Boolean = false
    ): String {
        if (securityLevel == SecurityLevel.PARANOID || googleMode) return ""

        val identityScript = buildIdentityAndDisplayScript(profile, securityLevel)
        val hardwareScript = buildAntiLinkingHardwareScript(profile)

        return """
            (function() {
              'use strict';
              if (window.__monolithV2Injected) return;

              const spoofedFns = new WeakMap();
              const patchedGlProtos = new WeakSet();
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

                  $identityScript$hardwareScript

                  // 13. Propagate patches into dynamically created & phantom iframes
                  const patchAllFrames = () => {
                    try {
                      for (let i = 0; i < win.length; i++) {
                        if (win[i]) patchWindow(win[i]);
                      }
                    } catch (_) {}
                  };

                  const patchNodeIframes = (node) => {
                    if (node) {
                      try {
                        if (node.tagName === 'IFRAME' && node.contentWindow) {
                          patchWindow(node.contentWindow);
                        } else if (node.querySelectorAll) {
                          const list = node.querySelectorAll('iframe');
                          for (let i = 0; i < list.length; i++) {
                            if (list[i].contentWindow) patchWindow(list[i].contentWindow);
                          }
                        }
                      } catch (_) {}
                    }
                    patchAllFrames();
                  };

                  if (win.Node && win.Node.prototype) {
                    const origAppend = win.Node.prototype.appendChild;
                    win.Node.prototype.appendChild = maskFn(function(child) {
                      const res = origAppend.apply(this, arguments);
                      patchNodeIframes(child);
                      return res;
                    }, 'appendChild');

                    const origInsertBefore = win.Node.prototype.insertBefore;
                    win.Node.prototype.insertBefore = maskFn(function(newNode) {
                      const res = origInsertBefore.apply(this, arguments);
                      patchNodeIframes(newNode);
                      return res;
                    }, 'insertBefore');
                  }

                  if (win.Element && win.Element.prototype) {
                    ['append', 'prepend'].forEach((mName) => {
                      const orig = win.Element.prototype[mName];
                      if (!orig) return;
                      win.Element.prototype[mName] = maskFn(function() {
                        const res = orig.apply(this, arguments);
                        for (let i = 0; i < arguments.length; i++) {
                          patchNodeIframes(arguments[i]);
                        }
                        return res;
                      }, mName);
                    });

                    if (win.Element.prototype.insertAdjacentElement) {
                      const origIAE = win.Element.prototype.insertAdjacentElement;
                      win.Element.prototype.insertAdjacentElement = maskFn(function(pos, el) {
                        const res = origIAE.apply(this, arguments);
                        patchNodeIframes(el);
                        return res;
                      }, 'insertAdjacentElement');
                    }

                    if (win.Element.prototype.insertAdjacentHTML) {
                      const origIAH = win.Element.prototype.insertAdjacentHTML;
                      win.Element.prototype.insertAdjacentHTML = maskFn(function() {
                        const res = origIAH.apply(this, arguments);
                        patchNodeIframes(this);
                        if (this.parentNode) patchNodeIframes(this.parentNode);
                        return res;
                      }, 'insertAdjacentHTML');
                    }

                    const innerHtmlDesc = Object.getOwnPropertyDescriptor(win.Element.prototype, 'innerHTML');
                    if (innerHtmlDesc && innerHtmlDesc.set) {
                      Object.defineProperty(win.Element.prototype, 'innerHTML', {
                        get: innerHtmlDesc.get,
                        set: maskFn(function(html) {
                          innerHtmlDesc.set.call(this, html);
                          patchNodeIframes(this);
                        }, 'set innerHTML'),
                        configurable: true
                      });
                    }
                  }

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
        val jsUa = JSONObject.quote(profile.resolvedUserAgent)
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
              const SPOOF_UA = $jsUa;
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

              // 1. Navigator, Client Hints & WebGPU Neutralization
              const navProto = Object.getPrototypeOf(win.navigator);
              const defineNav = (prop, getter) => {
                try {
                  Object.defineProperty(navProto, prop, {
                    get: maskFn(getter, 'get ' + prop),
                    configurable: true
                  });
                } catch (_) {}
              };
              defineNav('userAgent', () => SPOOF_UA);
              defineNav('appVersion', () => SPOOF_UA.replace(/^Mozilla\//, ''));
              defineNav('language', () => SPOOF_LOCALE);
              defineNav('languages', () => SPOOF_LANGS);
              defineNav('platform', () => SPOOF_PLATFORM);
              defineNav('hardwareConcurrency', () => SPOOF_CORES);
              defineNav('deviceMemory', () => SPOOF_MEMORY);
              defineNav('maxTouchPoints', () => 5);
              defineNav('webdriver', () => false);
              defineNav('gpu', () => undefined);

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

              // 3. Full Timezone, Date & Intl Overrides (UTC-delta DST-aware)
              const OrigDate = win.Date;
              const origGetTzOff = OrigDate.prototype.getTimezoneOffset;
              const origDateParse = OrigDate.parse;
              const OrigDTF = win.Intl.DateTimeFormat;

              const numPartsFmt = new OrigDTF('en-US', {
                timeZone: SPOOF_TZ,
                year: 'numeric',
                month: '2-digit',
                day: '2-digit',
                hour: '2-digit',
                minute: '2-digit',
                second: '2-digit',
                hourCycle: 'h23'
              });
              const longTzFmt = new OrigDTF('en-US', { timeZone: SPOOF_TZ, timeZoneName: 'long' });
              const v8PartsFmt = new OrigDTF('en-US', {
                timeZone: SPOOF_TZ,
                weekday: 'short',
                month: 'short',
                day: '2-digit',
                year: 'numeric',
                hour: '2-digit',
                minute: '2-digit',
                second: '2-digit',
                hourCycle: 'h23'
              });

              const getSpoofOffset = (dateObj) => {
                try {
                  const ts = dateObj.getTime();
                  if (Number.isNaN(ts)) return NaN;
                  const map = {};
                  numPartsFmt.formatToParts(dateObj).forEach((p) => { map[p.type] = p.value; });
                  const hr = map.hour === '24' ? 0 : parseInt(map.hour, 10);
                  const asUtc = OrigDate.UTC(
                    parseInt(map.year, 10),
                    parseInt(map.month, 10) - 1,
                    parseInt(map.day, 10),
                    hr,
                    parseInt(map.minute, 10),
                    parseInt(map.second, 10)
                  );
                  const realSec = Math.floor(ts / 1000) * 1000;
                  return Math.round((realSec - asUtc) / 60000);
                } catch (_) {
                  return SPOOF_TZ_OFFSET;
                }
              };

              const getSpoofWallDate = (dateObj) => {
                const ts = dateObj.getTime();
                if (Number.isNaN(ts)) return null;
                const off = getSpoofOffset(dateObj);
                return new OrigDate(ts - off * 60000);
              };

              const isLocalDateString = (str) => {
                if (typeof str !== 'string') return false;
                const s = str.trim();
                if (!s) return false;
                if (/^\d{4}-\d{2}-\d{2}$/.test(s)) return false;
                if (/(Z|GMT|UTC|[+-]\d{2}:?\d{2})\s*$/i.test(s)) return false;
                return true;
              };

              const shiftToSpoofTz = (d) => {
                const ts = d.getTime();
                if (Number.isNaN(ts)) return d;
                const realOff = origGetTzOff.call(d);
                const spoofOff = getSpoofOffset(d);
                if (Number.isNaN(spoofOff)) return d;
                const shifted = new OrigDate(ts + (spoofOff - realOff) * 60000);
                const spoofOff2 = getSpoofOffset(shifted);
                if (!Number.isNaN(spoofOff2) && spoofOff2 !== spoofOff) {
                  return new OrigDate(ts + (spoofOff2 - realOff) * 60000);
                }
                return shifted;
              };

              const formatV8Date = (dateObj) => {
                const map = {};
                v8PartsFmt.formatToParts(dateObj).forEach((p) => { map[p.type] = p.value; });
                const hr = map.hour === '24' ? '00' : map.hour;
                const tzPart = longTzFmt.formatToParts(dateObj).find((p) => p.type === 'timeZoneName');
                const tzLong = tzPart ? tzPart.value : SPOOF_TZ;
                const offMin = -getSpoofOffset(dateObj);
                const sign = offMin >= 0 ? '+' : '-';
                const absMin = Math.abs(offMin);
                const hh = String(Math.floor(absMin / 60)).padStart(2, '0');
                const mm = String(absMin % 60).padStart(2, '0');
                return {
                  dateStr: map.weekday + ' ' + map.month + ' ' + map.day + ' ' + map.year,
                  timeStr: hr + ':' + map.minute + ':' + map.second + ' GMT' + sign + hh + mm + ' (' + tzLong + ')'
                };
              };

              const patchIntlCtor = (name, forceTz) => {
                const Orig = win.Intl && win.Intl[name];
                if (!Orig) return;
                const fixArgs = (args) => {
                  const next = Array.from(args);
                  if (next[0] === undefined) next[0] = SPOOF_LOCALE;
                  if (forceTz) {
                    const opts = next[1];
                    if (!opts || opts.timeZone === undefined) {
                      next[1] = Object.assign({}, opts || {}, { timeZone: SPOOF_TZ });
                    }
                  }
                  return next;
                };
                const wrapped = new Proxy(Orig, {
                  construct(target, args, newTarget) {
                    const nt = newTarget === wrapped ? target : newTarget;
                    return Reflect.construct(target, fixArgs(args), nt);
                  },
                  apply(target, thisArg, args) {
                    return Reflect.apply(target, thisArg, fixArgs(args));
                  }
                });
                spoofedFns.set(wrapped, 'function ' + name + '() { [native code] }');
                win.Intl[name] = wrapped;
              };

              patchIntlCtor('DateTimeFormat', true);
              patchIntlCtor('NumberFormat', false);
              patchIntlCtor('RelativeTimeFormat', false);
              patchIntlCtor('ListFormat', false);
              patchIntlCtor('PluralRules', false);
              patchIntlCtor('DisplayNames', false);
              patchIntlCtor('Collator', false);

              const origNumToLocale = win.Number.prototype.toLocaleString;
              if (origNumToLocale) {
                win.Number.prototype.toLocaleString = maskFn(function(locales, options) {
                  return origNumToLocale.call(this, locales === undefined ? SPOOF_LOCALE : locales, options);
                }, 'toLocaleString');
              }

              OrigDate.prototype.getTimezoneOffset = maskFn(function() {
                return getSpoofOffset(this);
              }, 'getTimezoneOffset');

              const localGetters = {
                getFullYear: (w) => w.getUTCFullYear(),
                getYear: (w) => w.getUTCFullYear() - 1900,
                getMonth: (w) => w.getUTCMonth(),
                getDate: (w) => w.getUTCDate(),
                getDay: (w) => w.getUTCDay(),
                getHours: (w) => w.getUTCHours(),
                getMinutes: (w) => w.getUTCMinutes(),
                getSeconds: (w) => w.getUTCSeconds(),
                getMilliseconds: (w) => w.getUTCMilliseconds()
              };
              Object.keys(localGetters).forEach((fnName) => {
                const fn = localGetters[fnName];
                OrigDate.prototype[fnName] = maskFn(function() {
                  const w = getSpoofWallDate(this);
                  if (!w) return NaN;
                  return fn(w);
                }, fnName);
              });

              const localSetters = {
                setFullYear: (w, a) => w.setUTCFullYear.apply(w, a),
                setYear: (w, a) => {
                  const yr = a[0];
                  const full = (typeof yr === 'number' && yr >= 0 && yr <= 99) ? yr + 1900 : yr;
                  return w.setUTCFullYear(full);
                },
                setMonth: (w, a) => w.setUTCMonth.apply(w, a),
                setDate: (w, a) => w.setUTCDate.apply(w, a),
                setHours: (w, a) => w.setUTCHours.apply(w, a),
                setMinutes: (w, a) => w.setUTCMinutes.apply(w, a),
                setSeconds: (w, a) => w.setUTCSeconds.apply(w, a),
                setMilliseconds: (w, a) => w.setUTCMilliseconds.apply(w, a)
              };
              Object.keys(localSetters).forEach((fnName) => {
                const setter = localSetters[fnName];
                OrigDate.prototype[fnName] = maskFn(function() {
                  const w = getSpoofWallDate(this);
                  if (!w) return NaN;
                  setter(w, Array.from(arguments));
                  const off = getSpoofOffset(new OrigDate(w.getTime()));
                  const nextTs = w.getTime() + (Number.isNaN(off) ? 0 : off * 60000);
                  this.setTime(nextTs);
                  return nextTs;
                }, fnName);
              });

              OrigDate.prototype.toString = maskFn(function() {
                if (Number.isNaN(this.getTime())) return 'Invalid Date';
                const p = formatV8Date(this);
                return p.dateStr + ' ' + p.timeStr;
              }, 'toString');

              OrigDate.prototype.toDateString = maskFn(function() {
                if (Number.isNaN(this.getTime())) return 'Invalid Date';
                return formatV8Date(this).dateStr;
              }, 'toDateString');

              OrigDate.prototype.toTimeString = maskFn(function() {
                if (Number.isNaN(this.getTime())) return 'Invalid Date';
                return formatV8Date(this).timeStr;
              }, 'toTimeString');

              ['toLocaleString', 'toLocaleDateString', 'toLocaleTimeString'].forEach((mName) => {
                const orig = OrigDate.prototype[mName];
                if (!orig) return;
                OrigDate.prototype[mName] = maskFn(function(locales, options) {
                  const nextLoc = locales === undefined ? SPOOF_LOCALE : locales;
                  const nextOpts = (options && options.timeZone !== undefined)
                    ? options
                    : Object.assign({}, options || {}, { timeZone: SPOOF_TZ });
                  return orig.call(this, nextLoc, nextOpts);
                }, mName);
              });

              OrigDate.parse = maskFn(function(str) {
                if (isLocalDateString(str)) {
                  return shiftToSpoofTz(new OrigDate(str)).getTime();
                }
                return origDateParse.apply(OrigDate, arguments);
              }, 'parse');

              const PatchedDate = new Proxy(OrigDate, {
                construct(target, args, newTarget) {
                  const nt = newTarget === PatchedDate ? target : newTarget;
                  if (args.length >= 2) {
                    return shiftToSpoofTz(Reflect.construct(target, args, nt));
                  }
                  if (args.length === 1 && isLocalDateString(args[0])) {
                    return shiftToSpoofTz(Reflect.construct(target, args, nt));
                  }
                  return Reflect.construct(target, args, nt);
                },
                apply() {
                  return new OrigDate().toString();
                }
              });
              spoofedFns.set(PatchedDate, 'function Date() { [native code] }');
              win.Date = PatchedDate;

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

              // 6. WebGL Vendor & Renderer Matching Device Preset (Proto + getContext)
              const patchWebGL = (proto) => {
                if (!proto || !proto.getParameter || patchedGlProtos.has(proto)) return;
                patchedGlProtos.add(proto);
                const origGetParam = proto.getParameter;
                proto.getParameter = maskFn(function(param) {
                  if (param === 37445) return SPOOF_VENDOR;
                  if (param === 37446) return SPOOF_RENDERER;
                  return origGetParam.apply(this, arguments);
                }, 'getParameter');
              };
              if (typeof win.WebGLRenderingContext !== 'undefined') patchWebGL(win.WebGLRenderingContext.prototype);
              if (typeof win.WebGL2RenderingContext !== 'undefined') patchWebGL(win.WebGL2RenderingContext.prototype);

              const patchGetContext = (proto) => {
                if (!proto || !proto.getContext) return;
                const origGetContext = proto.getContext;
                proto.getContext = maskFn(function(type) {
                  const ctx = origGetContext.apply(this, arguments);
                  if (ctx && typeof type === 'string' && type.toLowerCase().includes('webgl')) {
                    patchWebGL(Object.getPrototypeOf(ctx));
                  }
                  return ctx;
                }, 'getContext');
              };
              if (win.HTMLCanvasElement && win.HTMLCanvasElement.prototype) {
                patchGetContext(win.HTMLCanvasElement.prototype);
              }
              if (typeof win.OffscreenCanvas !== 'undefined' && win.OffscreenCanvas.prototype) {
                patchGetContext(win.OffscreenCanvas.prototype);
              }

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

              // 14. Block ServiceWorker registration & Spoof Web Workers
              if (win.navigator.serviceWorker && win.navigator.serviceWorker.register) {
                win.navigator.serviceWorker.register = maskFn(
                  () => Promise.reject(new win.DOMException('ServiceWorker disabled.', 'SecurityError')),
                  'register'
                );
              }

              if (typeof win.Worker === 'function') {
                const OrigWorker = win.Worker;
                const workerPreamble = [
                  '(function(){',
                  'try{',
                  'const TZ=' + JSON.stringify(SPOOF_TZ) + ';',
                  'const LOC=' + JSON.stringify(SPOOF_LOCALE) + ';',
                  'const LANGS=Object.freeze(' + JSON.stringify(SPOOF_LANGS) + ');',
                  'const OFF=' + SPOOF_TZ_OFFSET + ';',
                  'const UA=' + JSON.stringify(SPOOF_UA) + ';',
                  'const PLAT=' + JSON.stringify(SPOOF_PLATFORM) + ';',
                  'const CORES=' + SPOOF_CORES + ';',
                  'const MEM=' + SPOOF_MEMORY + ';',
                  'const MODEL=' + JSON.stringify(SPOOF_MODEL) + ';',
                  'const PVER=' + JSON.stringify(SPOOF_PLATFORM_VER) + ';',
                  'const CMAJ=' + JSON.stringify(CHROME_MAJOR) + ';',
                  'const CFULL=' + JSON.stringify(CHROME_FULL) + ';',
                  'const VEND=' + JSON.stringify(SPOOF_VENDOR) + ';',
                  'const REND=' + JSON.stringify(SPOOF_RENDERER) + ';',
                  'const np=Object.getPrototypeOf(self.navigator);',
                  'const dn=(k,v)=>{try{Object.defineProperty(np,k,{get:()=>v,configurable:true});}catch(_){}};',
                  'dn("userAgent",UA);dn("appVersion",UA.replace(/^Mozilla\\//,""));',
                  'dn("platform",PLAT);dn("language",LOC);dn("languages",LANGS);',
                  'dn("hardwareConcurrency",CORES);dn("deviceMemory",MEM);dn("gpu",undefined);',
                  'const ub=Object.freeze([{brand:"Google Chrome",version:CMAJ},{brand:"Chromium",version:CMAJ},{brand:"Not_A Brand",version:"24"}]);',
                  'const ufb=Object.freeze([{brand:"Google Chrome",version:CFULL},{brand:"Chromium",version:CFULL},{brand:"Not_A Brand",version:"24.0.0.0"}]);',
                  'dn("userAgentData",{brands:ub,mobile:true,platform:"Android",getHighEntropyValues:()=>Promise.resolve({brands:ub,mobile:true,platform:"Android",platformVersion:PVER,model:MODEL,architecture:"",bitness:"",uaFullVersion:CFULL,fullVersionList:ufb,wow64:false}),toJSON:()=>({brands:ub,mobile:true,platform:"Android"})});',
                  'const OD=self.Date;const ogto=OD.prototype.getTimezoneOffset;const odp=OD.parse;const ODTF=self.Intl.DateTimeFormat;',
                  'const nf=new ODTF("en-US",{timeZone:TZ,year:"numeric",month:"2-digit",day:"2-digit",hour:"2-digit",minute:"2-digit",second:"2-digit",hourCycle:"h23"});',
                  'const gso=(d)=>{try{const ts=d.getTime();if(Number.isNaN(ts))return NaN;const m={};nf.formatToParts(d).forEach(p=>{m[p.type]=p.value;});const h=m.hour==="24"?0:parseInt(m.hour,10);const au=OD.UTC(parseInt(m.year,10),parseInt(m.month,10)-1,parseInt(m.day,10),h,parseInt(m.minute,10),parseInt(m.second,10));return Math.round((Math.floor(ts/1000)*1000-au)/60000);}catch(_){return OFF;}};',
                  'const gsw=(d)=>{const ts=d.getTime();if(Number.isNaN(ts))return null;return new OD(ts-gso(d)*60000);};',
                  'const ild=(s)=>{if(typeof s!=="string")return false;const t=s.trim();if(!t||/^\\d{4}-\\d{2}-\\d{2}$/.test(t)||/(Z|GMT|UTC|[+-]\\d{2}:?\\d{2})\\s*$/i.test(t))return false;return true;};',
                  'const sh=(d)=>{const ts=d.getTime();if(Number.isNaN(ts))return d;const ro=ogto.call(d),so=gso(d);if(Number.isNaN(so))return d;const d2=new OD(ts+(so-ro)*60000);const so2=gso(d2);return(!Number.isNaN(so2)&&so2!==so)?new OD(ts+(so2-ro)*60000):d2;};',
                  'OD.prototype.getTimezoneOffset=function(){return gso(this);};',
                  'const lg={getFullYear:w=>w.getUTCFullYear(),getYear:w=>w.getUTCFullYear()-1900,getMonth:w=>w.getUTCMonth(),getDate:w=>w.getUTCDate(),getDay:w=>w.getUTCDay(),getHours:w=>w.getUTCHours(),getMinutes:w=>w.getUTCMinutes(),getSeconds:w=>w.getUTCSeconds(),getMilliseconds:w=>w.getUTCMilliseconds()};',
                  'Object.keys(lg).forEach(k=>{OD.prototype[k]=function(){const w=gsw(this);return w?lg[k](w):NaN;};});',
                  'const ls={setFullYear:(w,a)=>w.setUTCFullYear.apply(w,a),setYear:(w,a)=>w.setUTCFullYear((typeof a[0]==="number"&&a[0]>=0&&a[0]<=99)?a[0]+1900:a[0]),setMonth:(w,a)=>w.setUTCMonth.apply(w,a),setDate:(w,a)=>w.setUTCDate.apply(w,a),setHours:(w,a)=>w.setUTCHours.apply(w,a),setMinutes:(w,a)=>w.setUTCMinutes.apply(w,a),setSeconds:(w,a)=>w.setUTCSeconds.apply(w,a),setMilliseconds:(w,a)=>w.setUTCMilliseconds.apply(w,a)};',
                  'Object.keys(ls).forEach(k=>{OD.prototype[k]=function(){const w=gsw(this);if(!w)return NaN;ls[k](w,Array.from(arguments));const off=gso(new OD(w.getTime()));const nt=w.getTime()+(Number.isNaN(off)?0:off*60000);this.setTime(nt);return nt;};});',
                  'OD.parse=function(s){return ild(s)?sh(new OD(s)).getTime():odp.apply(OD,arguments);};',
                  'self.Date=new Proxy(OD,{construct(t,a,nt){const target=nt===self.Date?t:nt;if(a.length>=2||(a.length===1&&ild(a[0])))return sh(Reflect.construct(t,a,target));return Reflect.construct(t,a,target);}});',
                  'const pi=(n,ft)=>{const O=self.Intl&&self.Intl[n];if(!O)return;const fa=(a)=>{const x=Array.from(a);if(x[0]===undefined)x[0]=LOC;if(ft&&(!x[1]||x[1].timeZone===undefined))x[1]=Object.assign({},x[1]||{},{timeZone:TZ});return x;};self.Intl[n]=new Proxy(O,{construct(t,a){return Reflect.construct(t,fa(a),t);},apply(t,th,a){return Reflect.apply(t,th,fa(a));}});};',
                  'pi("DateTimeFormat",true);pi("NumberFormat",false);pi("RelativeTimeFormat",false);pi("ListFormat",false);pi("PluralRules",false);pi("DisplayNames",false);pi("Collator",false);',
                  'const onl=self.Number.prototype.toLocaleString;if(onl){self.Number.prototype.toLocaleString=function(l,o){return onl.call(this,l===undefined?LOC:l,o);};}',
                  'const pw=(p)=>{if(!p||!p.getParameter)return;const o=p.getParameter;p.getParameter=function(x){if(x===37445)return VEND;if(x===37446)return REND;return o.apply(this,arguments);};};',
                  'if(typeof WebGLRenderingContext!=="undefined")pw(WebGLRenderingContext.prototype);',
                  'if(typeof WebGL2RenderingContext!=="undefined")pw(WebGL2RenderingContext.prototype);',
                  '}catch(_){}',
                  '})();\n'
                ].join('\n');

                const PatchedWorker = new Proxy(OrigWorker, {
                  construct(target, args) {
                    const scriptUrl = args[0];
                    const opts = args[1];
                    const absUrl = new win.URL(String(scriptUrl), win.location.href).href;
                    const loader = (opts && opts.type === 'module')
                      ? ('import ' + JSON.stringify(absUrl) + ';')
                      : ('importScripts(' + JSON.stringify(absUrl) + ');');
                    const blob = new win.Blob([workerPreamble + loader], { type: 'application/javascript' });
                    const blobUrl = win.URL.createObjectURL(blob);
                    return new target(blobUrl, opts);
                  }
                });
                spoofedFns.set(PatchedWorker, 'function Worker() { [native code] }');
                win.Worker = PatchedWorker;
              }
        """.trimIndent()
    }
}
