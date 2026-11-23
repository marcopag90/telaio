package com.paganbit.telaio.security.exception;

/**
 * Default {@link DalAccessDeniedMessageResolver}: English messages naming the DAL and, where
 * applicable, the entity identifier.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DefaultDalAccessDeniedMessageResolver implements DalAccessDeniedMessageResolver {

    @Override
    public String forCreate(String dalName) {
        return "Not authorized to create entity in DAL [%s]".formatted(dalName);
    }

    @Override
    public String forRead(String dalName) {
        return "Not authorized to read entities in DAL [%s]".formatted(dalName);
    }

    @Override
    public String forReadOne(String dalName, Object id) {
        return "Not authorized to read entity with ID [%s] in DAL [%s]".formatted(id, dalName);
    }

    @Override
    public String forUpdate(String dalName, Object id) {
        return "Not authorized to update entity with ID [%s] in DAL [%s]".formatted(id, dalName);
    }

    @Override
    public String forDelete(String dalName, Object id) {
        return "Not authorized to delete entity with ID [%s] in DAL [%s]".formatted(id, dalName);
    }
}
