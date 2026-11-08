// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.montrealjug.billetterie.entity.ExpenseReceipt.FileType;

class ExpenseReceiptFileTypeTest {

    @Test
    void the_type_comes_from_the_first_bytes() {
        assertThat(FileType.detect(new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0 })).contains(FileType.JPEG);
        assertThat(FileType.detect(new byte[] { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0 })).contains(
            FileType.PNG
        );
        assertThat(FileType.detect("RIFF0000WEBPVP8 ".getBytes(StandardCharsets.US_ASCII))).contains(FileType.WEBP);
        assertThat(FileType.detect("%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII))).contains(FileType.PDF);
    }

    @Test
    void anything_else_is_refused() {
        assertThat(FileType.detect(null)).isEmpty();
        assertThat(FileType.detect(new byte[0])).isEmpty();
        assertThat(FileType.detect(new byte[] { (byte) 0xFF, (byte) 0xD8 })).isEmpty();
        assertThat(FileType.detect("<svg onload=alert(1)>".getBytes(StandardCharsets.US_ASCII))).isEmpty();
        assertThat(FileType.detect("<html><script>".getBytes(StandardCharsets.US_ASCII))).isEmpty();
        assertThat(FileType.detect("GIF89a".getBytes(StandardCharsets.US_ASCII))).isEmpty();
        assertThat(FileType.detect("RIFF0000WAVE".getBytes(StandardCharsets.US_ASCII))).isEmpty();
    }

    @Test
    void only_the_pdf_is_not_an_image() {
        assertThat(FileType.PDF.isImage()).isFalse();
        assertThat(FileType.JPEG.isImage()).isTrue();
        assertThat(FileType.JPEG.contentType()).isEqualTo("image/jpeg");
    }
}
