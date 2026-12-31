package local.killeffect;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Optional Mod Menu hook: adds the settings button to the mod list. Only loaded when Mod Menu is installed. */
public final class KarasModMenu
implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return KarasScreen::new;
    }
}
