package com.paganbit.telaio.showcase.dal.bulletin;

import com.paganbit.telaio.security.adapter.DalAuthAdapter;
import com.paganbit.telaio.showcase.role.UserRole;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * {@link DalAuthAdapter} of {@link BulletinDalService} that allows the reads to every principal and the writes
 * to {@code ADMIN} only.
 */
@Component
public class AdminWritesDalAuthAdapter implements DalAuthAdapter<Long> {

    @Override
    public boolean authorizeRead(Authentication authentication) {
        return true;
    }

    @Override
    public boolean authorizeReadOne(Authentication authentication, Long id) {
        return true;
    }

    @Override
    public boolean authorizeCreate(Authentication authentication) {
        return isAdmin(authentication);
    }

    @Override
    public boolean authorizeUpdate(Authentication authentication, Long id) {
        return isAdmin(authentication);
    }

    @Override
    public boolean authorizeDelete(Authentication authentication, Long id) {
        return isAdmin(authentication);
    }

    private static boolean isAdmin(@Nullable Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
            .anyMatch(UserRole.ADMIN::equals);
    }
}
