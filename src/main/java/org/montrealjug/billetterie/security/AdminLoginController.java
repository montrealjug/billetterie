// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.security;

import java.util.Map;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
public class AdminLoginController {

    // admins and volunteers sign in there; `?error` after a failure, `?locked` after too many
    @GetMapping(SecurityConfiguration.LOGIN_PAGE)
    public String login(
        @RequestParam(required = false) String error,
        @RequestParam(required = false) String locked,
        @RequestParam(required = false) String created,
        Model model
    ) {
        model.addAttribute("error", error != null);
        model.addAttribute("locked", locked != null);
        model.addAttribute("created", created != null);
        return "login";
    }

    // the CSRF token of the session, for the scripts of our pages: another site can't read it (no CORS)
    @GetMapping(SecurityConfiguration.CSRF_TOKEN_URL)
    @ResponseBody
    public Map<String, String> csrfToken(CsrfToken csrfToken) {
        return Map.of(
            "headerName",
            csrfToken.getHeaderName(),
            "parameterName",
            csrfToken.getParameterName(),
            "token",
            csrfToken.getToken()
        );
    }
}
