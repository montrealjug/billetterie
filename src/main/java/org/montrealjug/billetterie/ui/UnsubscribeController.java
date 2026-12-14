// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import java.time.Instant;
import org.montrealjug.billetterie.repository.BookerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * The link at the bottom of the emails to the parents: they stop receiving the announcements of the next events
 * (the « contact all bookers » emails and the reminders to register a child). The emails about the registrations of
 * their children (confirmation, last reminder, waiting list...) are still sent. They can subscribe again.
 */
@Controller
public class UnsubscribeController {

    private static final Logger LOGGER = LoggerFactory.getLogger(UnsubscribeController.class);

    enum UnsubscribeState {
        CONFIRM,
        UNSUBSCRIBED,
        RESUBSCRIBED,
        NOT_FOUND,
    }

    private final BookerRepository bookerRepository;

    public UnsubscribeController(BookerRepository bookerRepository) {
        this.bookerRepository = bookerRepository;
    }

    // only displays a confirmation: links in emails can be opened by mail scanners
    @GetMapping("/unsubscribe/{signature}")
    @Transactional(readOnly = true)
    public String confirm(@PathVariable String signature, Model model) {
        var state = bookerRepository
            .findByEmailSignature(signature)
            .map(booker -> {
                model.addAttribute("email", booker.getEmail());
                return booker.isUnsubscribed() ? UnsubscribeState.UNSUBSCRIBED : UnsubscribeState.CONFIRM;
            })
            .orElse(UnsubscribeState.NOT_FOUND);
        return page(model, state, signature);
    }

    // the button of the page, and the one-click unsubscribe of the email clients (`List-Unsubscribe-Post`)
    @PostMapping("/unsubscribe/{signature}")
    @Transactional
    public String unsubscribe(@PathVariable String signature, Model model) {
        var state = bookerRepository
            .findByEmailSignature(signature)
            .map(booker -> {
                model.addAttribute("email", booker.getEmail());
                if (!booker.isUnsubscribed()) {
                    booker.setUnsubscribeTime(Instant.now());
                    bookerRepository.save(booker);
                    LOGGER.info("A booker unsubscribed from the announcements");
                }
                return UnsubscribeState.UNSUBSCRIBED;
            })
            .orElse(UnsubscribeState.NOT_FOUND);
        return page(model, state, signature);
    }

    @PostMapping("/unsubscribe/{signature}/resubscribe")
    @Transactional
    public String resubscribe(@PathVariable String signature, Model model) {
        var state = bookerRepository
            .findByEmailSignature(signature)
            .map(booker -> {
                model.addAttribute("email", booker.getEmail());
                booker.setUnsubscribeTime(null);
                bookerRepository.save(booker);
                return UnsubscribeState.RESUBSCRIBED;
            })
            .orElse(UnsubscribeState.NOT_FOUND);
        return page(model, state, signature);
    }

    private static String page(Model model, UnsubscribeState state, String signature) {
        model.addAttribute("state", state.name());
        model.addAttribute("signature", signature);
        return "booker-unsubscribe";
    }
}
