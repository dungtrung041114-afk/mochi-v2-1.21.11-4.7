package com.mochiv2.skill;

import com.mochiv2.entity.MochiFxEntity;
import com.mochiv2.util.MochiUtil;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * [C] Piercing Clothesline (Đại Chùy Gai). 5 pha:
 *  1. Biến bánh xe gai và lăn lao tới; trúng mục tiêu đầu tiên -> Hit 1
 *     (không trúng ai nhưng vẫn GIỮ phím C thì vẫn xoay chùy một mình quanh người dùng, rồi nện đất)
 *  2. Tóm: người dùng đứng yên + miễn sát thương, mục tiêu bị khóa cứng và bị buộc vào đầu dây
 *  3. Xoay: MỘT chiếc chùy gai ở đầu dây quay vòng quanh người dùng (3.5 vòng, tăng tốc, nâng dần)
 *  4. Kéo vút lên cao theo cung thẳng đứng rồi quật xuống đất
 *  5. Nện đất: Hit 2 cực lớn, Impact Frame, sóng áp lực, sét Haki, đá vỡ 3D giả, rung camera;
 *     người dùng VÀ người bị dính đều bị hất tung lên không (người dùng được miễn sát thương tới khi chạm đất)
 */
public final class ClotheslineSkill extends Skill {
    private static final int DASH_TICKS = 14;
    private static final int GRAB_TICKS = 6;
    private static final int LANDING_TIMEOUT = 80;
    private static final double LAUNCH_CASTER = 1.1;
    private static final double LAUNCH_TARGET = 1.5;
    private static final float HIT1_DAMAGE = 5f;
    private static final float HIT2_DAMAGE = 14f;

    public ClotheslineSkill() {
        super(2, "C", 300, 100); // giữ tối đa 5 giây (gồm cả pha lao tới)
    }

    @Override
    public String holdLabelKey() {
        return "hud.mochi.spinning";
    }

    @Override
    public void onPress(ServerPlayerEntity player, MochiState state) {
        state.casting = true;
        ScorchingDonutSkill.begin(player, state); // biến thành bánh xe và lăn (client điều khiển theo hướng nhìn)
        state.tasks.add(new Task());
        MochiAbility.startCooldown(state, index);
    }

    private static final class Task implements ActiveTask {
        private int phase; // 0 lao, 1 tóm, 2 xoay, 3 quật, 4 chờ người dùng chạm đất
        private boolean released;
        private MochiFxEntity spinFx;
        private MochiFxEntity arcFx;
        private int t;
        private LivingEntity target;
        private double az0;
        private double azEnd;
        private Vec3d pivot = Vec3d.ZERO;
        private double baseY;

        @Override
        public boolean tick(ServerWorld world, ServerPlayerEntity owner) {
            MochiState state = MochiState.get(owner);
            if (!owner.isAlive() || !state.active) {
                cleanup(owner, state);
                return true;
            }
            if (target != null && !target.isAlive()) {
                target = null; // mục tiêu chết giữa chừng: chùy vẫn xoay và nện như bình thường
            }

            // Tâm xoay LUÔN là người dùng: người chơi có thể còn trượt thêm vài tick sau khi lăn nên phải bám theo vị trí thật
            if (phase >= 1 && phase <= 3) {
                pivot = new Vec3d(owner.getX(), owner.getY() + 1.3, owner.getZ());
                baseY = owner.getY();
                if (spinFx != null && !spinFx.isRemoved()) spinFx.setPosition(pivot);
                if (arcFx != null && !arcFx.isRemoved()) arcFx.setPosition(pivot);
            }

            switch (phase) {
                case 0 -> {
                    t++;
                    dashTrail(world, owner);
                    for (Entity e : world.getOtherEntities(owner, owner.getBoundingBox().expand(0.7, 0.1, 0.7))) {
                        if (Combat.canHit(owner, e)) {
                            target = (LivingEntity) e;
                            break;
                        }
                    }
                    if (target != null) {
                        startGrab(world, owner, state);
                    } else if (t >= DASH_TICKS) {
                        if (state.holdSkill == 2) {
                            startGrab(world, owner, state); // vẫn đang giữ C: xoay chùy một mình quanh người dùng
                        } else { // thả phím và không chạm ai: tự giải biến hình
                            ScorchingDonutSkill.stop(owner, state);
                            cleanup(owner, state);
                            return true;
                        }
                    }
                }
                case 1 -> {
                    if (target != null) place(target, pivot.add(ClotheslineMath.spinPos(az0, 0)));
                    if (++t >= GRAB_TICKS) {
                        phase = 2;
                        t = 0;
                    }
                }
                case 2 -> {
                    t++;
                    Vec3d head = pivot.add(ClotheslineMath.spinPos(az0, t));
                    if (target != null) place(target, head);
                    if (t % 3 == 0) {
                        // Chùy gai quét qua: ai đứng trên đường xoay đều bị đánh văng ra xa người dùng
                        for (Entity e : world.getOtherEntities(owner, new net.minecraft.util.math.Box(head, head).expand(1.5))) {
                            if (e == target || !Combat.canHit(owner, e)) continue;
                            Combat.hit(world, owner, (LivingEntity) e, 3f);
                            Combat.knockAway(pivot, (LivingEntity) e, 0.9);
                            Combat.lift(e, 0.25);
                        }
                    }
                    if (t % 2 == 0) {
                        world.spawnParticles(ParticleTypes.CLOUD, head.x, head.y, head.z, 3, 0.3, 0.3, 0.3, 0.02);
                        world.spawnParticles(ParticleTypes.CRIT, head.x, head.y, head.z, 2, 0.3, 0.3, 0.3, 0.1);
                    }
                    if (t % 6 == 0) {
                        MochiUtil.sound(world, pivot.x, pivot.y, pivot.z, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, Math.min(1.6f, 0.5f + 0.02f * t));
                    }
                    // Còn giữ phím C thì tiếp tục xoay (tối đa 5 giây); thả phím (sau tối thiểu 16 tick) thì chuyển sang kéo vút lên + quật
                    boolean held = state.holdSkill == 2;
                    if ((!held && t >= ClotheslineMath.MIN_SPIN_TICKS) || t >= ClotheslineMath.MAX_SPIN_TICKS) {
                        if (spinFx != null) spinFx.discard();
                        azEnd = ClotheslineMath.endAzimuth(az0, t);
                        arcFx = Fx.spawn(world, MochiFxEntity.CLOTHESLINE, pivot, (float) azEnd, 0f, 1f, 1f, ClotheslineMath.ARC_TICKS + 10);
                        MochiUtil.sound(world, pivot.x, pivot.y, pivot.z, SoundEvents.ENTITY_BLAZE_SHOOT, 1.2f, 0.6f);
                        phase = 3;
                        t = 0;
                    }
                }
                case 3 -> {
                    t++;
                    if (target != null) place(target, pivot.add(ClotheslineMath.arcPos(azEnd, t)));
                    if (t >= ClotheslineMath.ARC_TICKS) {
                        impact(world, owner, state);
                        phase = 4;
                        t = 0;
                    }
                }
                default -> {
                    // Cả hai đang bay trên không; người dùng vẫn miễn sát thương cho tới khi chạm đất (kể cả sát thương rơi)
                    t++;
                    if ((t >= 6 && owner.isOnGround()) || t >= LANDING_TIMEOUT) {
                        cleanup(owner, state);
                        return true;
                    }
                }
            }
            return false;
        }

        private void dashTrail(ServerWorld world, ServerPlayerEntity owner) {
            double x = owner.getX(), y = owner.getY(), z = owner.getZ();
            world.spawnParticles(ParticleTypes.CLOUD, x, y + 0.2, z, 4, 0.3, 0.1, 0.3, 0.03);
            BlockState ground = world.getBlockState(BlockPos.ofFloored(x, y - 0.2, z));
            if (!ground.isAir()) {
                world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, ground), x, y + 0.1, z, 8, 0.4, 0.1, 0.4, 0.15);
            }
        }

        private void startGrab(ServerWorld world, ServerPlayerEntity owner, MochiState state) {
            ScorchingDonutSkill.stop(owner, state);
            state.invulnerable = true;         // miễn sát thương suốt cả pha tóm và quật
            Lock.apply(owner, state, 1.0, true); // khóa cứng di chuyển / nhảy

            pivot = new Vec3d(owner.getX(), owner.getY() + 1.3, owner.getZ());
            baseY = owner.getY();
            Combat.setVelocity(owner, Vec3d.ZERO); // dừng hẳn đà trượt của người dùng ngay lúc tóm
            if (target != null) {
                double dx = target.getX() - owner.getX();
                double dz = target.getZ() - owner.getZ();
                az0 = MathHelper.atan2(-dx, dz);

                Combat.hit(world, owner, target, HIT1_DAMAGE);
                Vec3d tp = new Vec3d(target.getX(), target.getBodyY(0.5), target.getZ());
                world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, tp.x, tp.y, tp.z, 18, 0.4, 0.5, 0.4, 0.3);
                world.spawnParticles(ParticleTypes.CRIT, tp.x, tp.y, tp.z, 14, 0.4, 0.5, 0.4, 0.4);
                MochiUtil.sound(world, tp.x, tp.y, tp.z, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 1.2f, 0.7f);
            } else {
                az0 = Math.toRadians(owner.getYaw()); // không có ai: chùy bắt đầu xoay từ hướng đang nhìn
                MochiUtil.sound(world, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.2f, 0.6f);
            }

            // Dây bột + chùy gai: bắt đầu xoay sau GRAB_TICKS (tham số pitch = độ trễ)
            spinFx = Fx.spawn(world, MochiFxEntity.CLOTHESLINE, pivot, (float) az0, (float) GRAB_TICKS, 1f, 0f,
                    GRAB_TICKS + ClotheslineMath.MAX_SPIN_TICKS + 4);
            FxSignals.fov(owner, 1.3f, GRAB_TICKS + ClotheslineMath.MAX_SPIN_TICKS + ClotheslineMath.ARC_TICKS + 6); // nới FOV để thấy trọn vòng xoay
            phase = 1;
            t = 0;
        }

        /** Ép mục tiêu bám đầu chùy: chân cách đầu chùy ~0.9 block nhưng không chìm dưới đất. */
        private void place(LivingEntity e, Vec3d head) {
            double feet = Math.max(baseY, head.y - 0.9);
            e.requestTeleport(head.x, feet, head.z);
            e.setVelocity(Vec3d.ZERO);
            e.fallDistance = 0;
            Combat.noKick(e);
            Lock.freeze(e, 6);
        }

        private void impact(ServerWorld world, ServerPlayerEntity owner, MochiState state) {
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            Vec3d slam = pivot.add(ClotheslineMath.arcPos(azEnd, ClotheslineMath.ARC_TICKS));
            Vec3d ground = new Vec3d(slam.x, baseY, slam.z);

            if (target != null) Combat.hit(world, owner, target, HIT2_DAMAGE);
            for (Entity e : world.getOtherEntities(owner, new net.minecraft.util.math.Box(ground, ground).expand(3.5))) {
                if (e == target || !Combat.canHit(owner, e)) continue;
                Combat.hit(world, owner, (LivingEntity) e, 6f);
                Combat.knockAway(ground, (LivingEntity) e, 1.2);
                Combat.lift(e, 0.4);
            }

            // Nổ Haki ĐỎ: sóng áp lực đỏ-đen, sét đỏ viền đen, quả cầu haki đỏ nở ra
            Fx.spawn(world, MochiFxEntity.SHOCK_RING, ground.add(0, 0.05, 0), 0, 0, 8f, 2f, 16);
            Fx.spawn(world, MochiFxEntity.BOLTS, ground.add(0, 0.06, 0), 1f, 0, 8f, rnd.nextFloat() * 100f, 16);
            Fx.spawn(world, MochiFxEntity.FIREBALL, ground.add(0, 0.7, 0), 0, 0, 7f, 1f, 18);
            FakeDebris.burst(world, owner, ground, 22, 1.3);

            world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, ground.x, ground.y + 0.5, ground.z, 1, 0, 0, 0, 0);
            world.spawnParticles(new DustParticleEffect(0xE01010, 2.8f), ground.x, ground.y + 0.8, ground.z, 180, 2.6, 1.3, 2.6, 0.25);
            world.spawnParticles(new DustParticleEffect(0x1A0505, 2.3f), ground.x, ground.y + 0.8, ground.z, 90, 2.2, 1.0, 2.2, 0.2);
            BlockState gs = world.getBlockState(BlockPos.ofFloored(ground.x, ground.y - 0.3, ground.z));
            if (!gs.isAir()) {
                world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, gs), ground.x, ground.y + 0.3, ground.z, 60, 1.8, 0.4, 1.8, 0.3);
            }
            // Hất tung CẢ người dùng lẫn người bị dính; gỡ khóa để người dùng bay lên, vẫn miễn sát thương tới khi chạm đất
            state.casting = false;
            Lock.release(owner, state);
            Combat.setVelocity(owner, new Vec3d(0, LAUNCH_CASTER, 0));
            if (target != null) Combat.setVelocity(target, new Vec3d(0, LAUNCH_TARGET, 0));
            released = true;

            FxSignals.fov(owner, 1f, 1); // trả FOV về bình thường
            FxSignals.impactFrame(world, ground, 48, 3);
            FxSignals.shake(world, ground, 48, 2.2f, 14);
            MochiUtil.sound(world, ground.x, ground.y, ground.z, SoundEvents.ENTITY_GENERIC_EXPLODE, 2.5f, 0.6f);
            MochiUtil.sound(world, ground.x, ground.y, ground.z, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 2.0f, 0.9f);
        }

        /** Gỡ khóa, tắt miễn sát thương cho người dùng, thả mục tiêu (kèm choáng ngắn ~1 giây). */
        private void cleanup(ServerPlayerEntity owner, MochiState state) {
            state.casting = false;
            state.invulnerable = false;
            Lock.release(owner, state);
            ScorchingDonutSkill.stop(owner, state);
            if (!released && target != null && target.isAlive()) {
                Lock.freeze(target, 20); // bị ngắt giữa chừng: thả mục tiêu kèm choáng ngắn
            }
        }
    }
}
