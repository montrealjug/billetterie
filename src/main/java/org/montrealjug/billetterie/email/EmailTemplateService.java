// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.email;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.montrealjug.billetterie.email.EmailModel.EmailType;
import org.montrealjug.billetterie.entity.EmailTemplate;
import org.montrealjug.billetterie.repository.EmailTemplateRepository;
import org.springframework.context.support.ResourceBundleMessageSource;

/**
 * The editable texts of each email type.
 * Defaults come from `messages.properties` (`<type>` for the subject, `<type>.heading` and `<type>.body`),
 * an admin can override them (stored in the `email_template` table) and reset them to the defaults.
 */
public class EmailTemplateService {

    // a batch of emails (reminders...) reads the texts once; short enough to see other instances' changes
    private static final Duration CACHE_DURATION = Duration.ofSeconds(30);

    private final ResourceBundleMessageSource messageSource;
    // null when there is no database (email module tested alone): only the defaults are available
    private final EmailTemplateRepository repository;
    private final Map<EmailType, CachedTemplate> cache = new ConcurrentHashMap<>();

    private record CachedTemplate(Optional<EmailTemplate> template, Instant loadTime) {}

    public EmailTemplateService(ResourceBundleMessageSource messageSource, EmailTemplateRepository repository) {
        this.messageSource = messageSource;
        this.repository = repository;
    }

    public EmailTexts defaults(EmailType type) {
        return defaults(messageSource, type);
    }

    static EmailTexts defaults(ResourceBundleMessageSource messageSource, EmailType type) {
        return new EmailTexts(
            messageSource.getMessage(type.subjectKey(), null, Locale.CANADA_FRENCH),
            messageSource.getMessage(type.subjectKey() + ".heading", null, "", Locale.CANADA_FRENCH),
            messageSource.getMessage(type.subjectKey() + ".body", null, "", Locale.CANADA_FRENCH)
        );
    }

    // the texts used when sending: the admin's ones if any, the defaults otherwise
    public EmailTexts effective(EmailType type) {
        var defaults = defaults(type);
        return customization(type)
            .map(custom ->
                new EmailTexts(
                    custom.getSubject() == null || custom.getSubject().isBlank()
                        ? defaults.subject()
                        : custom.getSubject(),
                    custom.getHeading() == null ? defaults.heading() : custom.getHeading(),
                    custom.getBody() == null || custom.getBody().isBlank() ? defaults.body() : custom.getBody()
                )
            )
            .orElse(defaults);
    }

    public Optional<EmailTemplate> customization(EmailType type) {
        if (repository == null) {
            return Optional.empty();
        }
        var cached = cache.get(type);
        if (cached == null || cached.loadTime().plus(CACHE_DURATION).isBefore(Instant.now())) {
            cached = new CachedTemplate(repository.findById(type.name()), Instant.now());
            cache.put(type, cached);
        }
        return cached.template();
    }

    public boolean isCustomized(EmailType type) {
        return customization(type).isPresent();
    }

    public void save(EmailType type, EmailTexts texts) {
        if (repository == null) {
            throw new IllegalStateException("No database to save the email texts");
        }
        cache.remove(type);
        var template = repository.findById(type.name()).orElseGet(EmailTemplate::new);
        template.setType(type.name());
        template.setSubject(texts.subject().strip());
        template.setHeading(texts.heading().strip());
        template.setBody(texts.body());
        template.setUpdateTime(Instant.now());
        repository.save(template);
    }

    public void reset(EmailType type) {
        cache.remove(type);
        if (repository != null) {
            repository.deleteById(type.name());
        }
    }
}
