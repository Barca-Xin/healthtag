package com.lenovo.healthtag.client;

import com.lenovo.healthtag.config.HealthTagConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Renders a health bar (plus a "18/20"-style number above it) above every living entity
 * that passes the display conditions. Drawn in WorldRenderEvents.AFTER_ENTITIES.
 */
public class HealthTagRenderer {
    private static final int COLOR_GREEN = 0xFF55FF55;
    private static final int COLOR_YELLOW = 0xFFFFFF55;
    private static final int COLOR_RED = 0xFFFF5555;

    /** Bar size in the scaled local space (1 local px = 0.025 blocks in the world). */
    private static final float BAR_WIDTH = 40.0F;
    private static final float BAR_HEIGHT = 5.0F;
    private static final float BAR_Y = 0.0F;
    /** How far above the bar the number is drawn (local space; y grows downward). */
    private static final float NUMBER_OFFSET_Y = -14.0F;
    /** Keep showing for this long after the conditions stop matching (smooths flicker). */
    private static final long HOLD_MS = 250L;
    /** Last time each entity was shown (client render thread only). */
    private static final Map<UUID, Long> lastShown = new HashMap<>();

    public static void render(WorldRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        double maxDist = HealthTagConfig.get().maxDistance;
        double maxDistSq = maxDist * maxDist;
        cleanupLastShown();
        Vec3 cam = context.camera().getPosition();
        PoseStack ms = context.matrixStack();

        for (var e : mc.level.entitiesForRendering()) {
            if (e == mc.player) continue;
            if (!(e instanceof LivingEntity living)) continue;
            float health = living.getHealth();
            if (health <= 0.0F) continue;
            if (e.distanceToSqr(mc.player) > maxDistSq) continue;

            float maxHealth = living.getMaxHealth();
            if (!shouldShow(mc, e) && !recentlyShown(e.getUUID())) continue;
            lastShown.put(e.getUUID(), System.currentTimeMillis());

            ms.pushPose();
            ms.translate(e.getX() - cam.x, e.getY() - cam.y + e.getBbHeight() + 0.5, e.getZ() - cam.z);
            ms.mulPose(context.camera().rotation());
            ms.scale(0.025F, -0.025F, 0.025F);
            Matrix4f mat = ms.last().pose();

            drawBar(context, mat, health, maxHealth);
            drawNumber(mc, context, mat, health, maxHealth);

            ms.popPose();
        }
    }

    private static void drawBar(WorldRenderContext context, Matrix4f mat,
                                float health, float maxHealth) {
        float ratio = Math.max(0.0F, Math.min(1.0F, health / maxHealth));
        float x0 = -BAR_WIDTH / 2.0F;
        float y0 = BAR_Y;
        float x1 = x0 + BAR_WIDTH;
        float y1 = y0 + BAR_HEIGHT;

        // Opaque quads (no translucent sorting artifacts): outline, background, fill.
        fillRect(context, mat, x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xFF000000);
        fillRect(context, mat, x0, y0, x1, y1, 0xFF202020);
        float filled = x0 + BAR_WIDTH * ratio;
        fillRect(context, mat, x0, y0, filled, y1, colorForRatio(ratio));
    }

    private static void fillRect(WorldRenderContext context, Matrix4f mat,
                                 float x0, float y0, float x1, float y1, int argb) {
        VertexConsumer vc = context.consumers().getBuffer(RenderType.guiOverlay());
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        int a = (argb >> 24) & 0xFF;
        vc.addVertex(mat, x0, y0, 0.0F).setColor(r, g, b, a);
        vc.addVertex(mat, x0, y1, 0.0F).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y1, 0.0F).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y0, 0.0F).setColor(r, g, b, a);
    }

    private static void drawNumber(Minecraft mc, WorldRenderContext context, Matrix4f mat,
                                   float health, float maxHealth) {
        String text = (int) Math.ceil(health) + "/" + (int) Math.ceil(maxHealth);
        int color = colorForRatio(health / maxHealth);
        // Above the bar (drawInBatch y is the text's top edge).
        float y = NUMBER_OFFSET_Y;
        mc.font.drawInBatch(text, -mc.font.width(text) / 2.0F, y, color, true, mat,
                context.consumers(), Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BLOCK);
    }

    /**
     * Show the tag when the crosshair targets the entity, or the mob's aggro target is
     * the player. Being at low health alone no longer triggers it.
     */
    private static boolean shouldShow(Minecraft mc, Entity e) {
        if (mc.hitResult instanceof EntityHitResult ehr && ehr.getEntity() == e) return true;
        return e instanceof Mob mob && mob.getTarget() == mc.player;
    }

    private static boolean recentlyShown(UUID uuid) {
        Long last = lastShown.get(uuid);
        return last != null && System.currentTimeMillis() - last < HOLD_MS;
    }

    private static void cleanupLastShown() {
        long now = System.currentTimeMillis();
        lastShown.entrySet().removeIf(e -> now - e.getValue() > HOLD_MS);
    }

    private static int colorForRatio(float ratio) {
        if (ratio >= 0.6F) return COLOR_GREEN;
        if (ratio >= 0.3F) return COLOR_YELLOW;
        return COLOR_RED;
    }
}
