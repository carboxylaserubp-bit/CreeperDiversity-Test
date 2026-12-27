package dev.creeperdiversity;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

public final class IceSounds {
    private static final List<SoundEvent> WARNINGS = new ArrayList<>(5);

    static void register() {
        for (int i = 0; i < 5; i++) {
            var id = CreeperDiversity.id("entity.packed_ice_creeper.prime_" + i);
            WARNINGS.add(Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id)));
        }
    }

    public static SoundEvent pick() {
        // One server-side draw per ignition. Do not perturb the mob's AI random stream.
        return WARNINGS.get(ThreadLocalRandom.current().nextInt(WARNINGS.size()));
    }
}
