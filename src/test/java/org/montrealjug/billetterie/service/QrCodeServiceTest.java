// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;

class QrCodeServiceTest {

    private final QrCodeService qrCodeService = new QrCodeService();

    @Test
    void generateQrCode() throws IOException {
        var url = "https://qrcode.test.org";
        var imageBytes = qrCodeService.generateQrCode(url);
        var expectedBytes = Files.readAllBytes(Paths.get("src/test/resources/qrcode/expected-qr-code.jpg"));
        assertThat(imageBytes).isEqualTo(expectedBytes);
    }

    // a QR code is never a white square: each one, even made at the same time in other threads (the server)
    @Test
    void every_qr_code_has_its_black_modules() throws Exception {
        var url = "http://localhost:8080/admin/bookings/a-long-signature-of-a-parent-0123456789abcdef";
        var pool = java.util.concurrent.Executors.newFixedThreadPool(8);
        try {
            var images = new java.util.ArrayList<java.util.concurrent.Future<byte[]>>();
            for (var i = 0; i < 40; i++) {
                images.add(pool.submit(() -> qrCodeService.generateQrCode(url)));
            }
            for (var image : images) {
                assertThat(darkShare(image.get())).isGreaterThan(0.2);
            }
        } finally {
            pool.shutdown();
        }
    }

    // the share of dark pixels of a jpeg
    private static double darkShare(byte[] jpeg) throws IOException {
        var image = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(jpeg));
        var dark = 0;
        for (var x = 0; x < image.getWidth(); x++) {
            for (var y = 0; y < image.getHeight(); y++) {
                if ((image.getRGB(x, y) & 0xff) < 128) {
                    dark++;
                }
            }
        }
        return (double) dark / (image.getWidth() * image.getHeight());
    }
}
