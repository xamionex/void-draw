package com.paintedvoid.client.compat;

//? if >=1.21.9 <26.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.client.MobRender;
import com.paintedvoid.client.ModelPaint;
import com.paintedvoid.client.mixin.BlockEntityRenderStateAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.state.BlockDisplayEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.MinecartRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
*///?} else if <1.21.9 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.client.MobRender;
import com.paintedvoid.client.ModelPaint;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;

*///?}

/**
 * Mobs and blocks like chests are normally drawn after all solid blocks. The ones that look like the sky have to come before those (see MobRender).
 * From 26.2 on, the game has already collected them by then, see PreparedFrameMixin.
 */
public final class SkyMobs {
    private SkyMobs() {}

    //? if >=1.21.9 <26.2 {
    /*private static final SubmitNodeStorage COLLECTED = new SubmitNodeStorage();
    private static final ModelFeatureRenderer RENDERER = new ModelFeatureRenderer();

    /^* At this time they only block the view. They're drawn once more at their normal time, which gives them their look where nothing is in front of them. ^/
    public static void draw(LevelRenderState level) {
        var client = Minecraft.getInstance();
        var camera = level.cameraRenderState;
        PoseStack pose = new PoseStack();
        for (EntityRenderState state : level.entityRenderStates) {
            // these can have a chest in them
            if (!MobRender.hasLook(state) && !(state instanceof MinecartRenderState) && !(state instanceof BlockDisplayEntityRenderState)) continue;
            client.getEntityRenderDispatcher().submit(state, camera, state.x - camera.pos.x, state.y - camera.pos.y, state.z - camera.pos.z, pose, COLLECTED);
        }
        for (BlockEntityRenderState state : level.blockEntityRenderStates) {
            if (!ModelPaint.hasLook(((BlockEntityRenderStateAccessor) state).paintedvoid$getBlockState().getBlock())) continue;
            pose.pushPose();
            pose.translate(state.blockPos.getX() - camera.pos.x, state.blockPos.getY() - camera.pos.y, state.blockPos.getZ() - camera.pos.z);
            client.getBlockEntityRenderDispatcher().submit(state, pose, COLLECTED, camera);
            pose.popPose();
        }
        var mobs = COLLECTED.getSubmitsPerOrder().get(Drawing.SKY_ORDER);
        if (mobs != null) {
            var buffers = client.renderBuffers();
            LookUniforms.withOnlySky(() -> {
                //? if >=26.1 {
                RENDERER.renderSolid(mobs, buffers.bufferSource(), buffers.outlineBufferSource(), buffers.crumblingBufferSource());
                //?} else
                /^RENDERER.render(mobs, buffers.bufferSource(), buffers.outlineBufferSource(), buffers.crumblingBufferSource());^/
                buffers.bufferSource().endBatch();
            });
        }
        COLLECTED.clear();
        COLLECTED.endFrame();
    }
    *///?} else if <1.21.9 {
    /*/^* At this time they only block the view. They're drawn once more at their normal time, which gives them their look where nothing is in front of them. ^/
    public static void draw(Camera camera, Frustum frustum, float partialTick) {
        // Iris only uses the same program of a shader pack both times if everything goes through these
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        MultiBufferSource onlySky = type -> LookTypes.isOverSky(type) ? buffers.getBuffer(type) : new ModelBuffers.Nothing();
        LookUniforms.withOnlySky(() -> {
            drawEntities(camera, frustum, partialTick, onlySky);
            drawBlocks(camera, frustum, partialTick, onlySky);
            buffers.endBatch();
        });
    }

    /^* The game and Sodium have their own lists of these, so this finds them in a way that works with both. None of them show further away than 64 blocks. ^/
    private static void drawBlocks(Camera camera, Frustum frustum, float partialTick, MultiBufferSource into) {
        var client = Minecraft.getInstance();
        var from = camera.getPosition();
        PoseStack pose = new PoseStack();
        ChunkPos middle = new ChunkPos(camera.getBlockPosition());
        for (int x = middle.x - 4; x <= middle.x + 4; x++) for (int z = middle.z - 4; z <= middle.z + 4; z++) {
            if (!(client.level.getChunk(x, z, ChunkStatus.FULL, false) instanceof LevelChunk chunk)) continue;
            for (BlockEntity be : chunk.getBlockEntities().values()) {
                BlockPos pos = be.getBlockPos();
                if (!ModelPaint.hasLook(be.getBlockState().getBlock()) || !frustum.isVisible(new AABB(pos).inflate(1))) continue;
                pose.pushPose();
                pose.translate(pos.getX() - from.x, pos.getY() - from.y, pos.getZ() - from.z);
                client.getBlockEntityRenderDispatcher().render(be, partialTick, pose, into);
                pose.popPose();
            }
        }
    }

    private static void drawEntities(Camera camera, Frustum frustum, float partialTick, MultiBufferSource into) {
        var client = Minecraft.getInstance();
        var renderers = client.getEntityRenderDispatcher();
        var from = camera.getPosition();
        PoseStack pose = new PoseStack();
        for (Entity e : client.level.entitiesForRendering()) {
            // these can have a chest in them
            if (!MobRender.hasLook(e) && !(e instanceof AbstractMinecart) && !(e instanceof Display.BlockDisplay)) continue;
            if (e == camera.getEntity() && !camera.isDetached() || !renderers.shouldRender(e, frustum, from.x, from.y, from.z)) continue;
            // the game does the same for new ones
            if (e.tickCount == 0) {
                e.xOld = e.getX();
                e.yOld = e.getY();
                e.zOld = e.getZ();
            }
            float at = client.level.tickRateManager().isEntityFrozen(e) ? 1 : partialTick;
            double x = Mth.lerp(at, e.xOld, e.getX()) - from.x, y = Mth.lerp(at, e.yOld, e.getY()) - from.y, z = Mth.lerp(at, e.zOld, e.getZ()) - from.z;
            //? if >=1.21.2 {
            renderers.render(e, x, y, z, at, pose, into, LightTexture.FULL_BRIGHT);
            //?} else
            /^renderers.render(e, x, y, z, Mth.lerp(at, e.yRotO, e.getYRot()), at, pose, into, LightTexture.FULL_BRIGHT);^/
        }
    }
    *///?}
}
