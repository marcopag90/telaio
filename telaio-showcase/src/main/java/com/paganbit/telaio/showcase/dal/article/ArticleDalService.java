package com.paganbit.telaio.showcase.dal.article;

import com.paganbit.telaio.audit.annotation.DalAudit;
import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.core.annotation.DalService;
import com.paganbit.telaio.jpa.JpaDal;
import com.paganbit.telaio.security.DalSecurityContextHelper;
import com.paganbit.telaio.showcase.role.UserRole;
import com.paganbit.telaio.web.annotation.DalWeb;
import com.turkraft.springfilter.parser.node.FilterNode;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;

/**
 * DAL of {@link Article}, read-only on REST, with a default filter.
 *
 * <p>{@code @DalWeb} exposes only the read operations on REST, so a write answers {@code 405}. The default
 * filter limits the principals who are neither {@code DEVELOPER} nor {@code ADMIN} to the {@code PUBLISHED}
 * articles; it is built with {@code ArticleFilter}.</p>
 *
 * <p>Without {@code @DalSecurity}, every operation is allowed. Only the read operations are audited.</p>
 */
@DalService(name = "articles")
@DalWeb(operations = {DalOperationType.READ, DalOperationType.READ_ONE})
@DalAudit(operations = {DalOperationType.READ, DalOperationType.READ_ONE})
public class ArticleDalService extends JpaDal<Article, Long> {

    @Override
    protected @Nullable FilterNode defaultFilter() {
        Authentication auth = DalSecurityContextHelper.getCurrentAuthentication();
        boolean isPowerUser = auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> UserRole.DEVELOPER.equals(a) || UserRole.ADMIN.equals(a));
        if (isPowerUser) {
            return null;
        }
        return ArticleFilter.where(filterBuilder)
                .status().equal(ArticleStatus.PUBLISHED)
                .build();
    }
}
