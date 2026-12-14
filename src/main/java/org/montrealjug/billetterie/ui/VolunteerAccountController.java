// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import jakarta.servlet.http.HttpServletResponse;
import org.montrealjug.billetterie.service.VolunteerAccountService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

// a volunteer invited by an admin chooses their password (the link of the invitation email)
@Controller
@RequestMapping(VolunteerAccountService.ACCOUNT_PAGE + "{token}")
public class VolunteerAccountController {

    private final VolunteerAccountService accountService;

    public VolunteerAccountController(VolunteerAccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    public String form(@PathVariable String token, Model model, HttpServletResponse response) {
        var volunteer = accountService.invited(token);
        if (volunteer.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        }
        model.addAttribute("volunteer", volunteer.orElse(null));
        return "volunteer-account";
    }

    @PostMapping
    public String create(
        @PathVariable String token,
        @RequestParam(required = false) String password,
        @RequestParam(required = false) String confirmation,
        Model model,
        HttpServletResponse response
    ) {
        try {
            accountService.createAccount(token, password, confirmation);
            return "redirect:/admin/login?created";
        } catch (IllegalArgumentException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            model.addAttribute("volunteer", accountService.invited(token).orElse(null));
            model.addAttribute("error", e.getMessage());
            return "volunteer-account";
        } catch (IllegalStateException e) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            model.addAttribute("volunteer", null);
            return "volunteer-account";
        }
    }
}
