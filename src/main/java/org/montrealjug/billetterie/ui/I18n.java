// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

/**
 * The language of the public pages: French or English, one at a time. The texts of the site are in `ui.properties`
 * (French) and `ui_en.properties` (English); the texts of the events and workshops come from the database, in both
 * languages. The language is chosen with `?lang=fr|en` (the switch of the header), kept in the `lang` cookie, else
 * the one of the browser, else French.
 */
@Configuration(proxyBeanMethods = false)
public class I18n implements WebMvcConfigurer {

    public static final Locale FRENCH = Locale.FRENCH;
    public static final Locale ENGLISH = Locale.ENGLISH;
    static final String COOKIE = "lang";

    // the texts, for the pages (JTE templates call the static methods)
    private static MessageSource messages;

    I18n(MessageSource messageSource) {
        I18n.messages = messageSource;
    }

    @Bean
    LocaleResolver localeResolver() {
        var resolver = new CookieLocaleResolver(COOKIE);
        resolver.setCookieMaxAge(Duration.ofDays(365));
        resolver.setCookiePath("/");
        resolver.setDefaultLocaleFunction(I18n::browserLanguage);
        return resolver;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        var interceptor = new LocaleChangeInterceptor();
        interceptor.setParamName("lang");
        // an unknown language is ignored (French stays)
        interceptor.setIgnoreInvalidLocale(true);
        registry.addInterceptor(interceptor);
    }

    // the language of the browser if it is English, else French
    static Locale browserLanguage(HttpServletRequest request) {
        // no language asked: French (the servlet would give the server's language)
        if (request.getHeader("Accept-Language") == null) {
            return FRENCH;
        }
        var locale = request.getLocale();
        return locale != null && ENGLISH.getLanguage().equals(locale.getLanguage()) ? ENGLISH : FRENCH;
    }

    // --- for the pages --------------------------------------------------------------------------------------

    public static boolean isEnglish() {
        return ENGLISH.getLanguage().equals(LocaleContextHolder.getLocale().getLanguage());
    }

    // the language of the page: "fr" or "en"
    public static String lang() {
        return isEnglish() ? "en" : "fr";
    }

    /** The text `key` of `ui.properties` in the language of the page, with its `{0}`… arguments. */
    public static String t(String key, Object... args) {
        return messages.getMessage(key, args, isEnglish() ? ENGLISH : FRENCH);
    }

    /**
     * A text of `ui.properties` with markup (`<strong>`, a link), as html: the arguments (an email address, a link of
     * the app) are escaped, the text itself is ours.
     */
    public static gg.jte.Content html(String key, Object... args) {
        var escaped = java.util.Arrays.stream(args)
            .map(arg -> org.springframework.web.util.HtmlUtils.htmlEscape(String.valueOf(arg)))
            .toArray();
        var text = t(key, escaped);
        return output -> output.writeContent(text);
    }

    /** « samedi 7 novembre 2026 » / « Saturday, November 7, 2026 »: the date of an event, in the language of the page. */
    public static String longDate(java.time.LocalDate date) {
        var pattern = isEnglish() ? "EEEE, MMMM d, yyyy" : "EEEE d MMMM yyyy";
        return java.time.format.DateTimeFormatter.ofPattern(pattern, isEnglish() ? ENGLISH : FRENCH).format(date);
    }

    /** The part of a « French / English » content (see `Utils.bilingual`) in the language of the page. */
    public static String pick(String french, String english) {
        return isEnglish() && english != null && !english.isBlank() ? english : french;
    }
}
