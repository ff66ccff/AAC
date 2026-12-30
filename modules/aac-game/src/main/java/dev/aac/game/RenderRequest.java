package dev.aac.game;

import dev.aac.core.modules.EspTracersModule;
import dev.aac.core.modules.NametagsModule;
import dev.aac.core.modules.PlayerEspModule;

/** Only request ray tests and equipment reads within the relevant module ranges. */
final class RenderRequest {
    static final RenderRequest BASIC = new RenderRequest(null, null, null);
    final double sightRange, gearRange;
    final boolean armor, item, self;

    RenderRequest(EspTracersModule traces, PlayerEspModule players, NametagsModule tags) {
        sightRange = Math.max(traces != null && !traces.throughWalls() ? traces.distance() : 0,
                players != null && !players.throughWalls() ? players.distance() : 0);
        gearRange = tags == null ? 0 : tags.range();
        armor = tags != null && tags.showArmor();
        item = tags != null && tags.showItems();
        self = (traces != null && traces.renderSelf()) || (players != null && players.renderSelf());
    }

    boolean checkSight(double distance) {
        return distance > 0 && distance <= sightRange;
    }
}
