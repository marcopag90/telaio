package com.paganbit.telaio.showcase.dal.setting;

import com.paganbit.telaio.core.annotation.DalService;
import com.paganbit.telaio.jpa.JpaDal;

/**
 * Internal DAL of {@link AppSetting}.
 *
 * <p>It has no REST endpoint and no OpenAPI operations; in-process callers use it as any other DAL.</p>
 *
 * <p>Without {@code @DalSecurity}, every operation is allowed.</p>
 */
@DalService(name = "app-settings", internal = true)
public class AppSettingDalService extends JpaDal<AppSetting, String> {
}
