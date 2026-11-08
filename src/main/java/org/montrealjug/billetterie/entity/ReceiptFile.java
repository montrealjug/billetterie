// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

// the file of a receipt, apart from it: the lists of receipts never load the files; deleted with its receipt
@Entity
public class ReceiptFile {

    @Id
    private Long id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "receipt_id")
    private ExpenseReceipt receipt;

    @Column(nullable = false)
    private byte[] content;

    protected ReceiptFile() {}

    public ReceiptFile(ExpenseReceipt receipt, byte[] content) {
        this.receipt = receipt;
        this.content = content;
    }

    public Long getId() {
        return id;
    }

    public ExpenseReceipt getReceipt() {
        return receipt;
    }

    public byte[] getContent() {
        return content;
    }
}
