package com.paganbit.telaio.showcase.dal.notification;

import com.paganbit.telaio.audit.annotation.DalAudit;
import com.paganbit.telaio.core.annotation.DalService;
import com.paganbit.telaio.mongo.MongoDal;

/**
 * MongoDB DAL of {@link Notification}, on the same REST API as the JPA DALs.
 *
 * <p>Its operations run in transactions of the MongoDB transaction manager, and its metrics go to the same
 * JDBC store as those of the JPA DALs.</p>
 *
 * <p>Without {@code @DalSecurity}, every operation is allowed. Every operation is audited.</p>
 */
@DalService(name = "notifications")
@DalAudit
public class NotificationDalService extends MongoDal<Notification, String> {
}
