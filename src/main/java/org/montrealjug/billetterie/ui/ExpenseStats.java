// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import org.montrealjug.billetterie.entity.ExpenseReceipt;
import org.montrealjug.billetterie.service.ExpenseService;

/**
 * The volunteers' expenses of the Data page, for the filtered receipts: what is left to review, to reimburse,
 * what was reimbursed (and by whom), per event. The rejected receipts count for nothing but their number.
 */
public record ExpenseStats(
    Total toReview,
    Total toReimburse,
    Total reimbursed,
    int rejected,
    List<Line> byEvent,
    List<Line> byOrganizer
) {
    public record Total(int count, BigDecimal amount) {
        static final Total ZERO = new Total(0, BigDecimal.ZERO);

        Total plus(ExpenseReceipt receipt) {
            return new Total(count + 1, amount.add(receipt.getAmount()));
        }

        public String money() {
            return ExpenseService.money(amount);
        }
    }

    // `approved` includes the reimbursed amount
    public record Line(String label, BigDecimal approved, BigDecimal reimbursed, int receipts) {
        public String approvedMoney() {
            return ExpenseService.money(approved);
        }

        public String reimbursedMoney() {
            return ExpenseService.money(reimbursed);
        }

        public int reimbursedPercent() {
            return approved.signum() == 0
                ? 0
                : reimbursed.multiply(BigDecimal.valueOf(100)).divide(approved, 0, RoundingMode.HALF_UP).intValue();
        }

        // the width of the line, against the biggest one
        public int percentOf(BigDecimal max) {
            return max.signum() == 0
                ? 0
                : approved.multiply(BigDecimal.valueOf(100)).divide(max, 0, RoundingMode.HALF_UP).intValue();
        }
    }

    public boolean isEmpty() {
        return toReview.count() + toReimburse.count() + reimbursed.count() + rejected == 0;
    }

    public BigDecimal maxByEvent() {
        return byEvent.stream().map(Line::approved).reduce(BigDecimal.ZERO, BigDecimal::max);
    }

    public BigDecimal maxByOrganizer() {
        return byOrganizer.stream().map(Line::approved).reduce(BigDecimal.ZERO, BigDecimal::max);
    }

    static ExpenseStats of(List<ExpenseReceipt> receipts, Predicate<ExpenseReceipt> inRange) {
        var toReview = Total.ZERO;
        var toReimburse = Total.ZERO;
        var reimbursed = Total.ZERO;
        var rejected = 0;
        var approved = new ArrayList<ExpenseReceipt>();
        for (var receipt : receipts) {
            if (!inRange.test(receipt)) {
                continue;
            }
            switch (receipt.getStatus()) {
                case PENDING -> toReview = toReview.plus(receipt);
                case REJECTED -> rejected++;
                case APPROVED -> {
                    approved.add(receipt);
                    if (receipt.isReimbursed()) {
                        reimbursed = reimbursed.plus(receipt);
                    } else {
                        toReimburse = toReimburse.plus(receipt);
                    }
                }
            }
        }
        return new ExpenseStats(
            toReview,
            toReimburse,
            reimbursed,
            rejected,
            lines(approved, receipt ->
                receipt.getEvent() == null ? "Sans événement / No event" : receipt.getEvent().getTitle()
            ),
            lines(approved.stream().filter(ExpenseReceipt::isReimbursed).toList(), ExpenseReceipt::getReimbursedBy)
        );
    }

    // the approved receipts grouped by `label`, in the order they come (the receipts are sorted by date)
    private static List<Line> lines(List<ExpenseReceipt> approved, Function<ExpenseReceipt, String> label) {
        var lines = new LinkedHashMap<String, Line>();
        for (var receipt : approved) {
            var key = label.apply(receipt);
            var line = lines.getOrDefault(key, new Line(key, BigDecimal.ZERO, BigDecimal.ZERO, 0));
            lines.put(
                key,
                new Line(
                    key,
                    line.approved().add(receipt.getAmount()),
                    receipt.isReimbursed() ? line.reimbursed().add(receipt.getAmount()) : line.reimbursed(),
                    line.receipts() + 1
                )
            );
        }
        return List.copyOf(lines.values());
    }
}
