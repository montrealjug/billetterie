// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.repository;

import org.montrealjug.billetterie.entity.EmailTemplate;
import org.springframework.data.repository.CrudRepository;

public interface EmailTemplateRepository extends CrudRepository<EmailTemplate, String> {}
