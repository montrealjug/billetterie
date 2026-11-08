// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.montrealjug.billetterie.email.EmailModel.EmailToSend;

// a throttled sending spaces the emails out, to stay under the limits of the email provider
class EmailServiceThrottleTest {

    private final List<Long> sendingTimes = Collections.synchronizedList(new ArrayList<>());
    private final EmailWriter writer = mock(EmailWriter.class);
    // 600 per minute: one email every 100 ms
    private final EmailService service = new EmailService(email -> sendingTimes.add(System.nanoTime()), writer, 600);

    @Test
    void a_throttled_sending_waits_between_two_emails() {
        when(writer.write(any())).thenReturn(new EmailToSend(null, "s", "p", "h", Optional.empty()));

        service.sendEmails(List.of(mock(Email.class), mock(Email.class), mock(Email.class)), null, true);

        assertThat(sendingTimes).hasSize(3);
        assertThat(sendingTimes.get(2) - sendingTimes.get(0)).isGreaterThanOrEqualTo(190_000_000L);
        assertThat(service.throttlePerMinute()).isEqualTo(600);
    }

    @Test
    void a_normal_sending_does_not_wait() {
        when(writer.write(any())).thenReturn(new EmailToSend(null, "s", "p", "h", Optional.empty()));

        service.sendEmails(List.of(mock(Email.class), mock(Email.class), mock(Email.class)), null, false);

        assertThat(sendingTimes).hasSize(3);
        assertThat(sendingTimes.get(2) - sendingTimes.get(0)).isLessThan(90_000_000L);
    }
}
