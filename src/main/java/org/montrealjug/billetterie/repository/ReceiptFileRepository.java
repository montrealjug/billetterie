// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.repository;

import org.montrealjug.billetterie.entity.ReceiptFile;
import org.springframework.data.repository.CrudRepository;

public interface ReceiptFileRepository extends CrudRepository<ReceiptFile, Long> {}
