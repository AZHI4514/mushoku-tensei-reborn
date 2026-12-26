package com.azhi.mushoku.client.vfx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** One height per column of the storm footprint. Zero denotes an unobserved column. */
final class StormSurface implements AutoCloseable {
    private DynamicTexture map;
    private int left, back, size, nextRow;
    private long lastTick = Long.MIN_VALUE;
    private float baseHeight;

    int texture() { return map.getId(); }
    float baseHeight() { return baseHeight; }

    void refresh(ClientLevel level, ClientStorm.View view, Vec3 cam) {
        if (lastTick == level.getGameTime()) return;
        lastTick = level.getGameTime();
        if (map == null) {
            int radius = Mth.ceil(view.plan.params().radius());
            size = radius * 2 + 1;
            left = Mth.floor(view.cx) - radius;
            back = Mth.floor(view.cz) - radius;
            baseHeight = (float)(view.base - level.getMinBuildHeight());
            map = new DynamicTexture(size, size, true);
            map.upload();
        }
        // Sweep the full diameter in 33 ticks. Refresh nearby roofs immediately as well.
        map.bind();
        int end = Math.min(size, nextRow + 16);
        update(level, 0, nextRow, size, end);
        nextRow = end == size ? 0 : end;
        int x = Mth.floor(cam.x) - left, z = Mth.floor(cam.z) - back;
        update(level, Math.max(0, x - 16), Math.max(0, z - 16), Math.min(size, x + 17), Math.min(size, z + 17));
    }

    private void update(ClientLevel level, int x0, int z0, int x1, int z1) {
        if (x1 <= x0 || z1 <= z0) return;
        var image = map.getPixels();
        for (int z = z0; z < z1;) {
            int stopZ = Math.min(z1, z + 16 - ((back + z) & 15));
            for (int x = x0; x < x1;) {
                int stopX = Math.min(x1, x + 16 - ((left + x) & 15));
                var chunk = level.getChunk((left + x) >> 4, (back + z) >> 4, ChunkStatus.FULL, false);
                if (chunk != null) {
                    for (int j = z; j < stopZ; j++) {
                        for (int i = x; i < stopX; i++) {
                            int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, (left + i) & 15, (back + j) & 15) + 1;
                            image.setPixelRGBA(i, j, y - level.getMinBuildHeight() + 1);
                        }
                    }
                }
                x = stopX;
            }
            z = stopZ;
        }
        image.upload(0, x0, z0, x0, z0, x1 - x0, z1 - z0, false, false);
    }

    @Override public void close() {
        if (map != null) map.close();
        map = null;
        lastTick = Long.MIN_VALUE;
        nextRow = 0;
    }
}
