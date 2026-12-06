package com.monolith.browser.engine

import java.util.TimeZone

object AntiDetectScriptBuilder {

    /**
     * Генерирует JS для document-start инъекции (WebViewCompat.addDocumentStartJavaScript).
     * timezoneId — например, "Europe/Berlin", "America/New_York", "UTC".
     */
    fun build(
        timezoneId: String,
        locale: String,
        userAgent: String,
        hardwareConcurrency: Int,
        deviceMemory: Int
    ): String {
        val tz = TimeZone.getTimeZone(timezoneId)
        // В JS getTimezoneOffset() имеет обратный знак: для UTC+3 это -180
        val jsOffsetMinutes = -(tz.getOffset(System.currentTimeMillis()) / 60000)

        return """
            (function() {
                'use strict';

                // 1. Маскировка Function.prototype.toString под [native code]
                const nativeToString = Function.prototype.toString;
                const spoofedFunctions = new WeakMap();

                const maskFunction = (fn, nativeName) => {
                    spoofedFunctions.set(fn, 'function ' + nativeName + '() { [native code] }');
                    return fn;
                };

                Function.prototype.toString = new Proxy(nativeToString, {
                    apply(target, thisArg, args) {
                        if (spoofedFunctions.has(thisArg)) {
                            return spoofedFunctions.get(thisArg);
                        }
                        return Reflect.apply(target, thisArg, args);
                    }
                });
                spoofedFunctions.set(Function.prototype.toString, 'function toString() { [native code] }');

                // 2. Функция применения подмен к любому окну (главному и iframe)
                const applySpoofs = (win) => {
                    if (!win || win.__monolithPatched) return;
                    try {
                        Object.defineProperty(win, '__monolithPatched', { value: true, enumerable: false });

                        // Подмена часового пояса (Date.prototype.getTimezoneOffset)
                        const origGetTimezoneOffset = win.Date.prototype.getTimezoneOffset;
                        win.Date.prototype.getTimezoneOffset = maskFunction(function() {
                            return $jsOffsetMinutes;
                        }, 'getTimezoneOffset');

                        // Подмена Intl.DateTimeFormat().resolvedOptions().timeZone
                        const origResolvedOptions = win.Intl.DateTimeFormat.prototype.resolvedOptions;
                        win.Intl.DateTimeFormat.prototype.resolvedOptions = maskFunction(function() {
                            const res = origResolvedOptions.apply(this, arguments);
                            res.timeZone = "$timezoneId";
                            res.locale = "$locale";
                            return res;
                        }, 'resolvedOptions');

                        // Подмена свойств navigator
                        const defineNav = (prop, value) => {
                            try {
                                Object.defineProperty(win.navigator, prop, {
                                    get: maskFunction(() => value, 'get ' + prop),
                                    configurable: true
                                });
                            } catch (_) {}
                        };

                        defineNav('userAgent', "$userAgent");
                        defineNav('language', "$locale");
                        defineNav('languages', Object.freeze(["$locale", "${locale.substringBefore("-")}"]));
                        defineNav('hardwareConcurrency', $hardwareConcurrency);
                        defineNav('deviceMemory', $deviceMemory);
                        defineNav('webdriver', false);

                        // Полная блокировка WebRTC
                        ['RTCPeerConnection', 'webkitRTCPeerConnection', 'mozRTCPeerConnection'].forEach(api => {
                            if (win[api]) {
                                Object.defineProperty(win, api, { value: undefined, configurable: false });
                            }
                        });
                    } catch (_) {}
                };

                // Применяем к текущему окну
                applySpoofs(window);

                // 3. Перехват создания iframe, чтобы закрыть утечку чистого navigator
                const origContentWindow = Object.getOwnPropertyDescriptor(HTMLIFrameElement.prototype, 'contentWindow');
                if (origContentWindow && origContentWindow.get) {
                    Object.defineProperty(HTMLIFrameElement.prototype, 'contentWindow', {
                        get: maskFunction(function() {
                            const win = origContentWindow.get.call(this);
                            applySpoofs(win);
                            return win;
                        }, 'get contentWindow'),
                        configurable: true
                    });
                }
            })();
        """.trimIndent()
    }
}
