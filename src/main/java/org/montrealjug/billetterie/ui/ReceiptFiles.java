// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import org.montrealjug.billetterie.service.ExpenseService;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

// the response with the file of a receipt: its checked type, shown in the browser, never cached
final class ReceiptFiles {

    private ReceiptFiles() {}

    static ResponseEntity<byte[]> response(ExpenseService.File file) {
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(file.type().contentType()))
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(file.name()).build().toString())
            .cacheControl(CacheControl.noStore().cachePrivate())
            .body(file.content());
    }
}
