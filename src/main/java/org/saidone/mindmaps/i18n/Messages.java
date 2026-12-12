/*
 * Alice's Simple Mind Maps
 * Copyright (C) 2026 Miss Alice & Saidone
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.saidone.mindmaps.i18n;

import lombok.val;
import org.springframework.context.i18n.LocaleContextHolder;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;

public final class Messages {
    private static final Set<String> SUPPORTED_LANGUAGES = Set.of("it", "en", "la", "el", "ar");
    private static final ResourceBundle.Control CONTROL = ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_DEFAULT);
    private Messages() {}

    public static String text(String key, Object... arguments) {
        val locale = locale();
        val pattern = ResourceBundle.getBundle("messages", locale, CONTROL).getString(key);
        return arguments.length == 0 ? pattern : String.format(locale, pattern, arguments);
    }

    public static Locale locale() {
        if (LocaleContextHolder.getLocaleContext() == null) return Locale.ITALIAN;
        val language = LocaleContextHolder.getLocale().getLanguage();
        return isSupported(language) ? Locale.forLanguageTag(language) : Locale.ITALIAN;
    }

    static boolean isSupported(String language) {
        return language != null && SUPPORTED_LANGUAGES.contains(language);
    }

    public static Map<String, String> clientMessages() {
        val bundle = ResourceBundle.getBundle("messages", locale(), CONTROL);
        val result = new LinkedHashMap<String, String>();
        bundle.keySet().stream().filter(key -> key.startsWith("js.")).sorted()
                .forEach(key -> result.put(key, bundle.getString(key)));
        return result;
    }
}
