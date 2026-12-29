package dev.creeperdiversity.mixin;

import dev.creeperdiversity.ObsidianGeneration;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.structures.RuinedPortalPiece;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RuinedPortalPiece.class)
abstract class RuinedPortalMixin {
    @Inject(method = "postProcess", at = @At("TAIL"))
    private void rubble(WorldGenLevel world, StructureManager manager, ChunkGenerator generator,
                        RandomSource random, BoundingBox clip, ChunkPos chunk, BlockPos origin, CallbackInfo ci) {
        if (world instanceof WorldGenRegion region)
            ObsidianGeneration.portal(region, (RuinedPortalPiece) (Object) this, chunk);
    }
}
