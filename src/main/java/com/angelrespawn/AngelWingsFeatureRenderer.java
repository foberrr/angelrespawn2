package com.angelrespawn;

import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

import java.util.UUID;

/** Draws glowing feathered wings and a spinning halo on players that are currently "angels". */
public class AngelWingsFeatureRenderer
        extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {

    private static final Identifier TEXTURE = Identifier.of(AngelRespawn.MOD_ID, "textures/entity/angel_wings.png");
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final float[] LENGTHS = {16f, 19f, 21f, 22f, 21f, 19f, 16f, 13f};
    private static final int FEATHERS = LENGTHS.length;

    private final ModelPart root;
    private final ModelPart leftWing, rightWing, halo;
    private final ModelPart[][] feathers = new ModelPart[2][FEATHERS * 2]; // [0]=right, [1]=left

    public AngelWingsFeatureRenderer(
            FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
        super(context);
        this.root = buildModel().createModel();
        this.leftWing = root.getChild("left_wing");
        this.rightWing = root.getChild("right_wing");
        this.halo = root.getChild("halo");
        for (int side = 0; side < 2; side++) {
            ModelPart wing = side == 0 ? rightWing : leftWing;
            for (int i = 0; i < FEATHERS; i++) {
                feathers[side][i] = wing.getChild("f" + i);
                feathers[side][FEATHERS + i] = wing.getChild("c" + i);
            }
        }
    }

    private static TexturedModelData buildModel() {
        ModelData data = new ModelData();
        ModelPartData rootData = data.getRoot();
        for (int s = -1; s <= 1; s += 2) {
            ModelPartData wing = rootData.addChild(s > 0 ? "left_wing" : "right_wing",
                    ModelPartBuilder.create(), ModelTransform.pivot(s * 1.5f, 2.0f, 2.3f));
            for (int i = 0; i < FEATHERS; i++) {
                float len = LENGTHS[i];
                float roll = s * (0.15f + i * 0.2f);
                // primary feather
                wing.addChild("f" + i,
                        ModelPartBuilder.create().uv(0, 0).cuboid(-1.2f, -len, 0f, 2.4f, len, 0.6f),
                        ModelTransform.rotation(0f, 0f, roll));
                // shorter covert feather layered in front
                float cl = len * 0.55f;
                wing.addChild("c" + i,
                        ModelPartBuilder.create().uv(0, 0).cuboid(-1.6f, -cl, -0.5f, 3.2f, cl, 0.6f),
                        ModelTransform.rotation(0f, 0f, roll));
            }
        }
        ModelPartData haloData = rootData.addChild("halo", ModelPartBuilder.create(),
                ModelTransform.pivot(0f, -10.5f, 0f));
        int segments = 12;
        for (int i = 0; i < segments; i++) {
            double a = i * Math.PI * 2 / segments;
            haloData.addChild("h" + i,
                    ModelPartBuilder.create().uv(0, 0).cuboid(-1.7f, -0.3f, -0.45f, 3.4f, 0.6f, 0.9f),
                    ModelTransform.of((float) Math.cos(a) * 4.6f, 0f, (float) Math.sin(a) * 4.6f,
                            0f, (float) (-a - Math.PI / 2), 0f));
        }
        return TexturedModelData.of(data, 64, 64);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                       AbstractClientPlayerEntity player, float limbAngle, float limbDistance,
                       float tickDelta, float animationProgress, float headYaw, float headPitch) {
        if (!AngelConfig.get().wings || player.isInvisible()) return;
        UUID id = player.getUuid();
        Long start = AngelRespawnClient.ANGELS.get(id);
        if (start == null) return;

        float age = player.age + tickDelta;
        float life = (player.getWorld().getTime() - start) + tickDelta;
        float open = Fx.ease(life / 20f); // wings unfurl as the descent begins

        // flapping: faster and wider while in the air
        float flap = (float) Math.sin(age * 0.28f) * 0.28f * open;
        float spread = 0.08f + (0.42f + flap) * open;
        leftWing.yaw = -spread;
        rightWing.yaw = spread;
        float fan = 0.3f + 0.7f * open;
        for (int side = 0; side < 2; side++) {
            float sign = side == 0 ? -1f : 1f;
            for (int i = 0; i < FEATHERS; i++) {
                float roll = sign * (0.15f + i * 0.2f) * fan;
                feathers[side][i].roll = roll;
                feathers[side][FEATHERS + i].roll = roll;
            }
        }
        halo.yaw = age * 0.05f;
        halo.pivotY = -10.5f + (float) Math.sin(age * 0.1f) * 0.45f;

        matrices.push();
        getContextModel().body.rotate(matrices); // follow the body (sneaking, swimming, ...)
        matrices.scale(1.25f, 1.25f, 1.25f);
        VertexConsumer vc = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(TEXTURE));
        root.render(matrices, vc, FULL_BRIGHT, OverlayTexture.DEFAULT_UV);
        matrices.pop();
    }
}
