// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class BaseUrlFilterTest {

    @Test
    void the_links_use_the_configured_address_whatever_the_host_of_the_request() throws Exception {
        var request = forgedRequest();

        new BaseUrlFilter("https://billetterie.example.org/").doFilter(
            request,
            new MockHttpServletResponse(),
            new MockFilterChain()
        );

        assertThat(RegistrationController.retrieveBaseUrl(request)).isEqualTo("https://billetterie.example.org");
    }

    @Test
    void without_configuration_the_links_use_the_address_of_the_request() throws Exception {
        var request = forgedRequest();

        new BaseUrlFilter("").doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(RegistrationController.retrieveBaseUrl(request)).isEqualTo("https://attacker.example.com");
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "billetterie.example.org",
            "ftp://billetterie.example.org",
            "https://",
            "https://x.org/?a=b",
            "https://x.org/#top",
        }
    )
    void a_wrong_address_stops_the_app_at_startup(String baseUrl) {
        assertThatThrownBy(() -> new BaseUrlFilter(baseUrl)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void the_address_may_have_a_path() {
        assertThat(BaseUrlFilter.normalize(" https://example.org/billetterie// ")).isEqualTo(
            "https://example.org/billetterie"
        );
        assertThat(BaseUrlFilter.normalize(null)).isNull();
    }

    // a request whose Host header was chosen by an attacker
    private static MockHttpServletRequest forgedRequest() {
        var request = new MockHttpServletRequest("POST", "/check-returning-booker");
        request.setScheme("https");
        request.setServerName("attacker.example.com");
        request.setServerPort(443);
        return request;
    }
}
