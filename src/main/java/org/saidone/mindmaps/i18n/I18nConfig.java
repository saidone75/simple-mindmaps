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

import jakarta.servlet.http.HttpServletRequest;
import lombok.val;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;
import java.time.Duration;
import java.util.Locale;

@Configuration
public class I18nConfig implements WebMvcConfigurer {
    @Bean
    public org.springframework.context.MessageSource messageSource() {
        val source = new org.springframework.context.support.ResourceBundleMessageSource();
        source.setBasename("messages");
        source.setDefaultEncoding(java.nio.charset.StandardCharsets.UTF_8.name());
        source.setFallbackToSystemLocale(false);
        return source;
    }

    @Bean
    public LocaleResolver localeResolver() {
        val resolver = new CookieLocaleResolver("mindmaps-language") {
            @Override
            protected Locale parseLocaleValue(String value) {
                return supportedLocale(value);
            }
        };
        resolver.setDefaultLocale(Locale.ITALIAN);
        resolver.setDefaultLocaleFunction(I18nConfig::browserLocale);
        resolver.setCookieMaxAge(Duration.ofDays(365));
        resolver.setCookieHttpOnly(true);
        resolver.setCookieSameSite("Lax");
        resolver.setRejectInvalidCookies(false);
        return resolver;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        val interceptor = new LocaleChangeInterceptor() {
            @Override
            protected Locale parseLocaleValue(String value) {
                return supportedLocale(value);
            }
        };
        interceptor.setParamName("lang");
        interceptor.setIgnoreInvalidLocale(true);
        interceptor.setHttpMethods("GET");
        registry.addInterceptor(interceptor);
    }

    private static Locale browserLocale(HttpServletRequest request) {
        val acceptLanguage = request.getHeader("Accept-Language");
        if (acceptLanguage == null || acceptLanguage.isBlank()) return Locale.ITALIAN;
        val locales = request.getLocales();
        while (locales.hasMoreElements()) {
            val language = locales.nextElement().getLanguage();
            if (Messages.isSupported(language)) return Locale.forLanguageTag(language);
        }
        return Locale.ITALIAN;
    }

    private static Locale supportedLocale(String value) {
        if (!Messages.isSupported(value)) throw new IllegalArgumentException("Unsupported language");
        return Locale.forLanguageTag(value);
    }
}
