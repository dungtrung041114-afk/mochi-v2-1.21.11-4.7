package com.mochiv2.client.render;

import com.mochiv2.entity.MochiFxEntity;
import com.mochiv2.skill.ClotheslineMath;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * Dựng mesh 3D cho từng loại hiệu ứng (OrganicTorusMesh, HakiFistMesh, cầu lửa, vòm bột, gai...).
 * Mọi mesh nằm trong hệ tọa độ cục bộ với trục chính là +Z; hàm submit() xoay vào đúng hướng rồi nộp lên hàng đợi vẽ.
 */
public final class FxModels {
    private FxModels() {}

    // Bảng màu
    private static final int MOCHI = 0xFFF8F0E0;       // trắng bột mochi
    private static final int HAKI_DARK = 0xFF0F2547;
    private static final int HAKI_LIGHT = 0xFF1E4B8F;
    private static final int HAKI_GLOSS = 0xFFBFDDFF;
    private static final int FIRE_RED = 0xFFFF3A00;
    private static final int FIRE_ORANGE = 0xFFFF8A00;
    private static final int FIRE_YELLOW = 0xFFFFE066;

    public static void submit(MochiFxRenderState s, MatrixStack matrices, OrderedRenderCommandQueue queue, Identifier texture) {
        if (s.kind == MochiFxEntity.DEBRIS) {
            debris(s, matrices, queue);
            return;
        }
        matrices.push();
        switch (s.kind) {
            // Mesh dẹt nằm trên mặt đất: xoay để trục +Z của mesh hướng lên trời
            case MochiFxEntity.PUDDLE, MochiFxEntity.DOME, MochiFxEntity.SHOCK_RING, MochiFxEntity.SPIRE,
                 MochiFxEntity.TOWER, MochiFxEntity.BOLTS ->
                    matrices.multiply(new Quaternionf().rotationX((float) Math.toRadians(-90.0)));
            // Mesh có hướng: yaw quanh Y rồi pitch quanh X (đúng quy ước hướng nhìn của Minecraft)
            case MochiFxEntity.DONUT_PUNCH, MochiFxEntity.MISSILE, MochiFxEntity.SPIKE, MochiFxEntity.CHARGE_SPHERE -> {
                matrices.multiply(new Quaternionf().rotationY((float) Math.toRadians(-s.yaw)));
                matrices.multiply(new Quaternionf().rotationX((float) Math.toRadians(s.pitch)));
            }
            default -> { }
        }
        queue.submitCustom(matrices, RenderLayers.entityTranslucent(texture),
                (entry, consumer) -> build(s, new VertexSink(entry, consumer)));
        matrices.pop();
    }

    private static void build(MochiFxRenderState s, Meshes.Sink sink) {
        switch (s.kind) {
            case MochiFxEntity.DONUT_PUNCH -> donutPunch(s, sink);
            case MochiFxEntity.CHARGE_SPHERE -> chargeSphere(s, sink);
            case MochiFxEntity.MISSILE -> missile(s, sink);
            case MochiFxEntity.FIREBALL -> fireball(s, sink);
            case MochiFxEntity.PUDDLE -> puddle(s, sink);
            case MochiFxEntity.DOME -> dome(s, sink);
            case MochiFxEntity.SPIKE -> spike(s, sink);
            case MochiFxEntity.SHOCK_RING -> shockRing(s, sink);
            case MochiFxEntity.SPIRE -> spire(s, sink);
            case MochiFxEntity.TOWER -> tower(s, sink);
            case MochiFxEntity.CLOTHESLINE -> clothesline(s, sink);
            case MochiFxEntity.BOLTS -> bolts(s, sink);
            default -> { }
        }
    }

    // ---------------------------------------------------------------- M1: donut + cánh tay Haki

    private static void donutPunch(MochiFxRenderState s, Meshes.Sink sink) {
        float t = s.ageF;
        float life = s.maxAge;

        // Donut bật ra (0-3 tick) rồi co lại cuối đời
        float scale = easeOutBack(clamp01(t / 3f)) * (1f - smooth(clamp01((t - (life - 4f)) / 4f)));
        if (scale > 0.01f) {
            // OrganicTorusMesh: hình xuyến mượt, đổ bóng 3 tông, bề mặt gợn nhẹ như bột nhào
            float sc = s.extra >= 2f ? 1.2f : 1f; // extra >= 2: donut + bàn tay của chiêu V (nhỏ gọn hơn M1 finisher)
            float bigR = 0.75f * scale * sc;
            float tube = 0.27f * scale * sc;
            Meshes.torus(sink, bigR, tube, tube, 28, 12,
                    (nx, ny, nz, u, v) -> Meshes.scale(MOCHI, Meshes.toon(nx, ny, nz)),
                    (ang, v) -> 1f + 0.05f * (float) Math.sin(3f * ang + t * 0.5f));
        }

        // Cánh tay: bật ra nhanh (tick 2-6), giữ, rồi rút lại (tick 9-13)
        float ext;
        if (t < 2f) ext = 0f;
        else if (t < 6f) ext = easeOutCubic((t - 2f) / 4f);
        else if (t < 9f) ext = 1f;
        else ext = 1f - easeInCubic(clamp01((t - 9f) / 4f));

        float length = s.size * ext;
        if (length > 0.7f) {
            hakiArm(sink, length, s.extra >= 1f, s.extra >= 2f ? 1.2f : 1f, t);
        }
    }

    private static final Meshes.ColorFn HAND_COLOR = (nx, ny, nz, u, v) -> {
        int haki = Meshes.lerp(HAKI_DARK, HAKI_LIGHT, 0.5f + 0.5f * ny);
        float spec = Math.max(0f, nx * -0.4f + ny * 0.8f + nz * 0.45f); // dải phản sáng bóng loáng
        spec = spec * spec * spec * spec * spec * spec;
        haki = Meshes.lerp(haki, HAKI_GLOSS, Math.min(1f, spec * 0.9f));
        float crease = 0.78f + 0.22f * (float) Math.sin(Math.PI * v);  // tối nhẹ ở các khớp
        return Meshes.scale(haki, crease);
    };

    /** Nhân tỉ lệ không đều theo từng trục (để biến cầu thành lòng bàn tay dẹt). */
    private record Scale(Meshes.Sink inner, float sx, float sy, float sz) implements Meshes.Sink {
        @Override
        public void vertex(float x, float y, float z, float nx, float ny, float nz, int argb) {
            float ax = nx / sx;
            float ay = ny / sy;
            float az = nz / sz;
            float l = (float) Math.sqrt(ax * ax + ay * ay + az * az);
            if (l < 1.0e-6f) l = 1f;
            inner.vertex(x * sx, y * sy, z * sz, ax / l, ay / l, az / l, argb);
        }
    }

    /**
     * HakiFistMesh: cẳng tay thon dần (gốc trắng mochi chuyển sang Haki xanh đậm bóng loáng) nối vào MỘT BÀN TAY NẮM CHẶT thật:
     * lòng bàn tay, 4 ngón mỗi ngón 3 đốt gập lại, ngón cái vắt ngang phía trước; kèm 3 vòng nón sóng áp lực trắng quanh cẳng tay.
     * sc = hệ số kích cỡ bàn tay (1 = M1, nhỏ hơn / lớn hơn tùy chiêu).
     */
    private static void hakiArm(Meshes.Sink sink, float length, boolean big, float sc, float t) {
        float r = (big ? 0.62f : 0.5f) * sc;               // cỡ bàn tay
        float zWrist = Math.max(0.4f, length - 2.1f * r);  // cổ tay; bàn tay dài ~2.1r tính tới đầu ngón

        // Cẳng tay
        int pts = 7;
        float[] pr = new float[pts];
        float[] pz = new float[pts];
        for (int k = 0; k < pts; k++) {
            float f = k / (float) (pts - 1);
            pz[k] = zWrist * f;
            pr[k] = (0.34f - 0.08f * f) * sc;
        }
        Meshes.lathe(sink, pr, pz, 16, (nx, ny, nz, u, v) -> {
            float mix = smooth(clamp01((v - 0.04f) / 0.25f)); // 0 = trắng mochi ở gốc, 1 = Haki
            int mochi = Meshes.scale(MOCHI, Meshes.toon(nx, ny, nz));
            return Meshes.lerp(mochi, HAND_COLOR.at(nx, ny, nz, u, 0.5f), mix);
        }, Meshes.NO_MOD);

        hakiHand(new Offset(sink, 0f, 0f, zWrist), r);

        // Vòng nón sóng áp lực trắng trượt dọc cẳng tay
        for (int k = 0; k < 3; k++) {
            float ph = (t * 0.12f + k / 3f) % 1f;
            float zk = 0.3f + ph * zWrist;
            float alpha = 0.55f * (1f - ph);
            // đi từ đáy rộng về đỉnh hẹp để pháp tuyến hướng ra ngoài
            float[] cr = {0.95f * sc, 0.36f * sc};
            float[] cz = {zk - 0.7f * sc, zk};
            Meshes.lathe(sink, cr, cz, 16,
                    (nx, ny, nz, u, v) -> Meshes.withAlpha(0xFFFFFFFF, alpha), Meshes.NO_MOD);
        }
    }

    private static void hakiHand(Meshes.Sink sink, float r) {
        hand(sink, r, HAND_COLOR);
    }

    /** Bàn tay nắm đấm, gốc tọa độ ở cổ tay, mu bàn tay hướng +Y, đốt ngón hướng về +Z (hướng đấm). r = cỡ bàn tay. */
    private static void hand(Meshes.Sink sink, float r, Meshes.ColorFn color) {
        // Lòng bàn tay / mu bàn tay: ellipsoid dẹt, rộng theo X
        Meshes.sphere(new Scale(new Offset(sink, 0f, 0f, 0.85f * r), 0.95f * r, 0.62f * r, 0.85f * r),
                1f, 1f, 12, color, Meshes.NO_MOD);

        // 4 ngón gập: đốt 1 chĩa tới trước, đốt 2 gập xuống, đốt 3 gập ngược về sau (ngón giữa dài nhất)
        float[] fx = {-0.68f, -0.23f, 0.23f, 0.68f};
        float[] flen = {0.8f, 0.95f, 1.0f, 0.88f};
        for (int i = 0; i < 4; i++) {
            float x = fx[i] * r;
            float len = flen[i];
            float rf = 0.205f * r * (i == 0 ? 0.9f : 1f);
            float y0 = 0.14f * r;
            float z0 = 1.30f * r;
            float l1 = 0.46f * r * len;
            float l2 = 0.44f * r * len;
            float l3 = 0.34f * r * len;
            capsule(sink, x, y0, z0, 0f, 0f, 1f, l1, rf, color);
            float z1 = z0 + l1 - rf * 0.6f;
            capsule(sink, x, y0, z1, 0f, -1f, 0f, l2, rf * 0.94f, color);
            float y1 = y0 - l2 + rf * 0.6f;
            capsule(sink, x, y1, z1, 0f, 0f, -1f, l3, rf * 0.88f, color);
        }

        // Ngón cái vắt ngang phía trước các ngón
        capsule(sink, 0.82f * r, -0.22f * r, 0.95f * r, -0.30f, -0.15f, 0.94f, 0.5f * r, 0.23f * r, color);
        capsule(sink, 0.67f * r, -0.30f * r, 1.42f * r, -1f, -0.05f, 0.2f, 0.62f * r, 0.20f * r, color);
    }

    /** Hình viên thuốc (ống hai đầu bán cầu) đáy tại (ox,oy,oz), chĩa theo (dx,dy,dz), dài len, bán kính radius. */
    private static void capsule(Meshes.Sink sink, float ox, float oy, float oz, float dx, float dy, float dz,
                                float len, float radius, Meshes.ColorFn color) {
        int cap = 4;
        int n = cap * 2 + 1;
        float[] pr = new float[n];
        float[] pz = new float[n];
        for (int i = 0; i < cap; i++) { // nửa cầu đầu: từ cực tới xích đạo
            double phi = Math.toRadians(-90.0 + 90.0 * i / cap);
            pr[i] = radius * (float) Math.cos(phi);
            pz[i] = radius + radius * (float) Math.sin(phi);
        }
        pr[cap] = radius;
        pz[cap] = Math.max(radius, len - radius);
        for (int i = 1; i <= cap; i++) { // nửa cầu cuối: từ xích đạo tới cực
            double phi = Math.toRadians(90.0 * i / cap);
            pr[cap + i] = radius * (float) Math.cos(phi);
            pz[cap + i] = pz[cap] + radius * (float) Math.sin(phi);
        }
        Meshes.lathe(Meshes.aligned(sink, ox, oy, oz, dx, dy, dz), pr, pz, 8, color, Meshes.NO_MOD);
    }

    // ---------------------------------------------------------------- Z: khối cầu tụ lực + đạn + cầu lửa

    private static final Meshes.ColorFn POWDER_HAND = (nx, ny, nz, u, v) ->
            Meshes.scale(Meshes.scale(MOCHI, Meshes.toon(nx, ny, nz)), 0.88f + 0.12f * (float) Math.sin(Math.PI * v));

    /** Khối bột nửa trong suốt bám tay, bên trong thấy RÕ một bàn tay nắm chặt đang gồng, to dần theo lực tụ. */
    private static void chargeSphere(MochiFxRenderState s, Meshes.Sink sink) {
        float frac = s.extra;
        float t = s.ageF;
        float radius = 0.3f + 0.6f * frac;

        Meshes.sphere(sink, radius, radius, 20,
                (nx, ny, nz, u, v) -> Meshes.withAlpha(Meshes.scale(MOCHI, 0.92f + 0.08f * ny), 0.3f),
                (ang, v) -> 1f + 0.06f * (float) Math.sin(5f * ang + t * 0.7f) * (float) Math.sin(v * 9.42f + t * 0.5f));

        float hr = 0.17f + 0.2f * frac;
        Meshes.Sink inner = new Offset(sink, 0f, 0f, -1.05f * hr); // tâm bàn tay trùng tâm khối bột
        hand(inner, hr, HAND_COLOR);
        // cẳng tay thò ra phía sau
        Meshes.lathe(inner, new float[] {0.5f * hr, 0.36f * hr}, new float[] {-2.6f * hr, 0f}, 12, HAND_COLOR, Meshes.NO_MOD);
    }

    /** Cú đấm tên lửa: một bàn tay nắm chặt bọc bột trắng (KHÔNG còn lửa đỏ/cam), kéo theo vệt bột trắng. */
    private static void missile(MochiFxRenderState s, Meshes.Sink sink) {
        float t = s.ageF;
        float k = s.size;
        float hr = 0.42f * k;

        Meshes.Sink inner = new Offset(sink, 0f, 0f, -hr);
        hand(inner, hr, POWDER_HAND);
        Meshes.lathe(inner, new float[] {0.5f * hr, 0.36f * hr}, new float[] {-2.6f * hr, 0f}, 12, POWDER_HAND, Meshes.NO_MOD);

        // Vệt bột trắng phía sau (hai lớp nón)
        Meshes.lathe(sink, new float[] {0f, 0.7f * k}, new float[] {-3.4f * k, -0.9f * k}, 14,
                (nx, ny, nz, u, v) -> Meshes.withAlpha(Meshes.lerp(0xFFFFFFFF, 0xFFDCE8FF, v), 0.18f + 0.45f * v),
                (ang, v) -> 1f + 0.12f * (float) Math.sin(7f * ang + t * 2.5f));
        Meshes.lathe(sink, new float[] {0f, 0.42f * k}, new float[] {-2.2f * k, -0.9f * k}, 12,
                (nx, ny, nz, u, v) -> Meshes.withAlpha(0xFFFFFFFF, 0.25f + 0.6f * v),
                (ang, v) -> 1f + 0.10f * (float) Math.sin(5f * ang - t * 3f));
    }

    /**
     * Quả cầu nổ. extra = 0: lửa (cũ), 1: Haki đỏ (chiêu C), 2: BỘT trắng (chiêu Z). yaw = seed ngẫu nhiên.
     */
    private static void fireball(MochiFxRenderState s, Meshes.Sink sink) {
        float p = clamp01(s.ageF / Math.max(1, s.maxAge));
        float radius = s.size * (0.35f + 0.65f * easeOutCubic(p));
        float fade = 1f - p;
        float t = s.ageF;

        Meshes.Mod wobble = (ang, v) -> 1f + 0.08f * (float) Math.sin(6f * ang + t) * (float) Math.sin(v * 6.28f + t * 0.7f);
        int mode = (int) s.extra;
        if (mode == 2) {
            layer(sink, radius, 0xFFE8DEC8, 0.5f * fade, wobble);
            layer(sink, radius * 0.8f, 0xFFF8F2E6, 0.7f * (1f - 0.7f * p), wobble);
            layer(sink, radius * 0.55f, 0xFFFFFFFF, 0.85f * (1f - 0.6f * p), wobble);
            powderBurst(sink, s.yaw, s.size * 0.45f, s.ageF, 36, fade);
        } else if (mode == 1) {
            layer(sink, radius, 0xFF7A0010, 0.6f * fade, wobble);
            layer(sink, radius * 0.8f, 0xFFE01818, 0.75f * (1f - 0.7f * p), wobble);
            layer(sink, radius * 0.5f, 0xFF120404, 0.9f * (1f - 0.5f * p), wobble);
        } else {
            layer(sink, radius, FIRE_RED, 0.55f * fade, wobble);
            layer(sink, radius * 0.8f, FIRE_ORANGE, 0.75f * (1f - 0.8f * p), wobble);
            layer(sink, radius * 0.55f, FIRE_YELLOW, 0.9f * (1f - 0.6f * p), wobble);
        }
    }

    private static void layer(Meshes.Sink sink, float radius, int color, float alpha, Meshes.Mod mod) {
        if (alpha <= 0.01f) return;
        Meshes.sphere(sink, radius, radius, 18,
                (nx, ny, nz, u, v) -> Meshes.withAlpha(Meshes.lerp(color, 0xFFFFFFFF, 0.2f * Math.max(0f, ny)), alpha), mod);
    }

    /** Các cục bột bắn tung theo parabol (trục Y hướng lên) quanh điểm nổ. */
    private static void powderBurst(Meshes.Sink sink, float seed, float k, float t, int count, float fade) {
        for (int i = 0; i < count; i++) {
            float a = rnd(seed, 50 + i) * 6.2832f;
            float horiz = (0.05f + 0.07f * rnd(seed, 70 + i)) * k;
            float vy = (0.08f + 0.08f * rnd(seed, 90 + i)) * k;
            float g = 0.012f * k;
            float y = vy * t - 0.5f * g * t * t;
            if (y < -0.2f) continue;
            float r = (0.08f + 0.12f * rnd(seed, 110 + i)) * k;
            Meshes.sphere(new Offset(sink, (float) Math.cos(a) * horiz * t, y, (float) Math.sin(a) * horiz * t), r, r, 8,
                    (nx, ny, nz, u, v) -> Meshes.withAlpha(Meshes.scale(MOCHI, Meshes.toon(nx, ny, nz)), 0.35f + 0.6f * fade), Meshes.NO_MOD);
        }
    }
    // ---------------------------------------------------------------- Vũng / vòm / gai / sóng áp lực

    private static void puddle(MochiFxRenderState s, Meshes.Sink sink) {
        float t = s.ageF;
        float life = s.maxAge;
        float grow = Math.max(1f, s.extra);
        float radius = Math.max(0.02f, s.size * easeOutCubic(clamp01(t / grow)));
        float fade = 1f - smooth(clamp01((t - life * 0.7f) / (life * 0.3f)));
        if (fade <= 0.01f) return;
        float seed = s.size * 7.3f;

        // Từ mép vào tâm, hơi phồng ở giữa như vũng bột dẻo
        float[] pr = {radius, radius * 0.7f, radius * 0.35f, 0f};
        float[] pz = {0f, 0.03f, 0.05f, 0.06f};
        Meshes.lathe(sink, pr, pz, 24,
                (nx, ny, nz, u, v) -> Meshes.withAlpha(Meshes.scale(MOCHI, Meshes.toon(nx, ny, nz)), 0.92f * fade),
                (ang, v) -> 1f + 0.10f * (float) Math.sin(5f * ang + seed) + 0.06f * (float) Math.sin(9f * ang + 2f * seed));
    }

    private static void dome(MochiFxRenderState s, Meshes.Sink sink) {
        float t = s.ageF;
        float life = s.maxAge;
        float rise = easeOutBack(clamp01(t / 8f)) * (1f - smooth(clamp01((t - (life - 6f)) / 6f)));
        if (rise <= 0.01f) return;

        shell(sink, s.size, s.size * 0.8f * rise, 0.42f, t);
        shell(sink, s.size * 0.88f, s.size * 0.7f * rise, 0.3f, t + 3f);
    }

    /** Vỏ bán cầu bột trắng nửa trong suốt, mép gợn sóng. */
    private static void shell(Meshes.Sink sink, float radius, float height, float alpha, float t) {
        int n = 10;
        float[] pr = new float[n];
        float[] pz = new float[n];
        for (int k = 0; k < n; k++) {
            double phi = Math.toRadians(90.0 * k / (n - 1));
            pr[k] = radius * (float) Math.cos(phi);
            pz[k] = height * (float) Math.sin(phi);
        }
        Meshes.lathe(sink, pr, pz, 28,
                (nx, ny, nz, u, v) -> Meshes.withAlpha(Meshes.scale(MOCHI, Meshes.toon(nx, ny, nz)), alpha),
                (ang, v) -> 1f + 0.05f * (float) Math.sin(8f * ang + t * 0.6f) * (1f - v));
    }

    private static void spike(MochiFxRenderState s, Meshes.Sink sink) {
        float t = s.ageF;
        float life = s.maxAge;
        float grow = easeOutBack(clamp01(t / 5f));
        float retract = smooth(clamp01((t - (life - 6f)) / 6f));
        float f = grow * (1f - retract);
        if (f <= 0.02f) return;

        float height = s.size * f;
        float base = s.extra * (1f - 0.3f * retract);
        float[] pr = {base, base * 0.55f, 0f};
        float[] pz = {0f, height * 0.5f, height};
        Meshes.lathe(sink, pr, pz, 12,
                (nx, ny, nz, u, v) -> Meshes.lerp(Meshes.scale(MOCHI, Meshes.toon(nx, ny, nz)), 0xFFFFFFFF, v * 0.5f),
                Meshes.NO_MOD);
    }

    // ---------------------------------------------------------------- X: cụm gai bột đâm từ vũng mochi

    private static final int DARK_TIP = 0xFF23232B;

    /** Trắng bột đổ bóng 3 tông, mũi gai chuyển dần sang xám đen. */
    private static final Meshes.ColorFn PRONG_COLOR = (nx, ny, nz, u, v) -> {
        int base = Meshes.scale(MOCHI, Meshes.toon(nx, ny, nz));
        return Meshes.lerp(base, DARK_TIP, smooth(clamp01((v - 0.74f) / 0.14f)));
    };

    private record Offset(Meshes.Sink inner, float dx, float dy, float dz) implements Meshes.Sink {
        @Override
        public void vertex(float x, float y, float z, float nx, float ny, float nz, int argb) {
            inner.vertex(x + dx, y + dy, z + dz, nx, ny, nz, argb);
        }
    }

    /** Số giả ngẫu nhiên ổn định theo seed (mọi frame cho cùng kết quả, không cần lưu trạng thái). */
    private static float rnd(float seed, int i) {
        double x = Math.sin(seed * 12.9898 + i * 78.233) * 43758.5453;
        return (float) (x - Math.floor(x));
    }

    /** size = chiều cao gai giữa, extra = seed ngẫu nhiên. Mesh nằm trên mặt phẳng XY, gai chĩa theo +Z (lên trời). */
    private static void spire(MochiFxRenderState s, Meshes.Sink sink) {
        float t = s.ageF;
        float life = s.maxAge;
        float retract = smooth(clamp01((t - (life - 8f)) / 8f));
        float f = easeOutBack(clamp01(t / 6f)) * (1f - retract);
        float seed = s.extra;
        float height = s.size;
        float k = height / 4.5f; // hệ số tỉ lệ so với cụm gai chuẩn cao 4.5 block

        if (f > 0.02f) {
            // Vũng bột dẻo ở chân cụm gai, nở nhanh
            float blob = height * 0.32f * easeOutCubic(clamp01(t / 4f)) * (1f - 0.6f * retract);
            Meshes.lathe(sink, new float[] {blob, blob * 0.7f, blob * 0.35f, 0f}, new float[] {0f, 0.06f, 0.11f, 0.13f}, 20,
                    (nx, ny, nz, u, v) -> Meshes.scale(MOCHI, Meshes.toon(nx, ny, nz)),
                    (ang, v) -> 1f + 0.12f * (float) Math.sin(5f * ang + seed) + 0.07f * (float) Math.sin(9f * ang + 2f * seed));

            // Gai giữa: to, cao, hơi nghiêng
            Meshes.bentCone(sink, 0f, 0f, 0.55f * k, height * f,
                    (rnd(seed, 0) - 0.5f) * 0.8f * k, (rnd(seed, 1) - 0.5f) * 0.8f * k, 12, 9, PRONG_COLOR);

            // 6 gai vừa cong tỏa ra xung quanh
            for (int i = 0; i < 6; i++) {
                float a = (float) (i * Math.PI / 3.0) + rnd(seed, 10 + i) * 0.6f;
                float len = height * (0.5f + 0.35f * rnd(seed, 20 + i)) * f;
                float lean = len * 0.4f;
                Meshes.bentCone(sink, (float) Math.cos(a) * 0.5f * k, (float) Math.sin(a) * 0.5f * k,
                        (0.3f + 0.08f * rnd(seed, 30 + i)) * k, len,
                        (float) Math.cos(a) * lean, (float) Math.sin(a) * lean, 10, 8, PRONG_COLOR);
            }
            // 3 gai thấp ở rìa cho đầy cụm
            for (int i = 0; i < 3; i++) {
                float a = (float) (i * Math.PI * 2.0 / 3.0) + 0.5f + rnd(seed, 40 + i);
                float len = height * 0.28f * f;
                Meshes.bentCone(sink, (float) Math.cos(a) * 0.95f * k, (float) Math.sin(a) * 0.95f * k,
                        0.2f * k, len, (float) Math.cos(a) * len * 0.5f, (float) Math.sin(a) * len * 0.5f, 8, 6, PRONG_COLOR);
            }
        }

        // Mảnh bột văng tung tóe theo đường parabol rồi rơi xuống
        for (int i = 0; i < 14; i++) {
            float a = rnd(seed, 50 + i) * 6.2832f;
            float vh = (0.1f + 0.2f * rnd(seed, 70 + i)) * k;
            float vy = (0.35f + 0.3f * rnd(seed, 90 + i)) * k;
            float d = 0.5f * k + vh * t;
            float z = vy * t - 0.04f * k * t * t;
            if (z < 0f) continue;
            float r = (0.07f + 0.09f * rnd(seed, 110 + i)) * k;
            Meshes.sphere(new Offset(sink, (float) Math.cos(a) * d, (float) Math.sin(a) * d, z), r, r, 8,
                    (nx, ny, nz, u, v) -> Meshes.scale(MOCHI, Meshes.toon(nx, ny, nz)), Meshes.NO_MOD);
        }
    }

    private static void shockRing(MochiFxRenderState s, Meshes.Sink sink) {
        float p = clamp01(s.ageF / Math.max(1, s.maxAge));
        float radius = s.size * (0.25f + 0.75f * easeOutCubic(p));
        float width = 0.28f * (1f - 0.5f * p);
        float alpha = 1f - smooth(clamp01((p - 0.4f) / 0.6f));
        if (alpha <= 0.01f) return;
        if (s.extra >= 2f) {
            // Sóng Haki ĐỎ: viền đen ngoài, lõi đỏ rực, đường đỏ thẫm mảnh
            Meshes.torus(sink, radius, width * 1.7f, 0.10f, 44, 8,
                    (nx, ny, nz, u, v) -> Meshes.withAlpha(0xFF0A0306, 0.85f * alpha), Meshes.NO_MOD);
            Meshes.torus(sink, radius, width, 0.14f, 44, 8,
                    (nx, ny, nz, u, v) -> Meshes.withAlpha(0xFFFF2A2A, 0.95f * alpha), Meshes.NO_MOD);
            Meshes.torus(sink, radius + width * 1.2f, 0.07f, 0.08f, 44, 6,
                    (nx, ny, nz, u, v) -> Meshes.withAlpha(0xFFB00010, alpha), Meshes.NO_MOD);
        } else if (s.extra >= 1f) {
            // Sóng áp lực Haki: viền đen ngoài, lõi trắng, đường vàng mảnh
            Meshes.torus(sink, radius, width * 1.7f, 0.10f, 44, 8,
                    (nx, ny, nz, u, v) -> Meshes.withAlpha(0xFF111116, 0.8f * alpha), Meshes.NO_MOD);
            Meshes.torus(sink, radius, width, 0.14f, 44, 8,
                    (nx, ny, nz, u, v) -> Meshes.withAlpha(0xFFFFFFFF, 0.9f * alpha), Meshes.NO_MOD);
            Meshes.torus(sink, radius + width * 1.2f, 0.07f, 0.08f, 44, 6,
                    (nx, ny, nz, u, v) -> Meshes.withAlpha(0xFFFFC857, alpha), Meshes.NO_MOD);
        } else {
            Meshes.torus(sink, radius, width, 0.07f, 40, 8,
                    (nx, ny, nz, u, v) -> Meshes.withAlpha(0xFFFFFFFF, 0.85f * alpha), Meshes.NO_MOD);
        }
    }

    // ---------------------------------------------------------------- X: MỘT cột gai cao hơn 10 block

    private static final Meshes.ColorFn TOWER_COLOR = (nx, ny, nz, u, v) -> {
        int white = Meshes.scale(MOCHI, Meshes.toon(nx, ny, nz));
        // Haki vũ trang: khoảng 35% phía trên cột phủ lớp đen bóng loáng, có vệt phản sáng
        int black = Meshes.lerp(0xFF08080D, 0xFF2C2C3A, 0.5f + 0.5f * ny);
        float spec = Math.max(0f, nx * -0.4f + ny * 0.8f + nz * 0.45f);
        spec = spec * spec * spec * spec * spec * spec;
        black = Meshes.lerp(black, 0xFFB8C4E8, Math.min(1f, spec * 0.8f));
        return Meshes.lerp(white, black, smooth(clamp01((v - 0.62f) / 0.18f)));
    };

    /** Gai nhỏ nằm ở phần trên cột: cũng phủ Haki đen. */
    private static final Meshes.ColorFn BLACK_THORN = (nx, ny, nz, u, v) ->
            Meshes.lerp(Meshes.scale(0xFF2A2A34, Meshes.toon(nx, ny, nz)), 0xFF0A0A10, v);

    /** size = chiều cao, extra = seed. Đâm lên gần như tức thì (3 tick), quanh thân mọc gai nhỏ. */
    private static void tower(MochiFxRenderState s, Meshes.Sink sink) {
        float t = s.ageF;
        float life = s.maxAge;
        float grow = easeOutCubic(clamp01(t / 3f));
        float retract = smooth(clamp01((t - (life - 10f)) / 10f));
        float f = grow * (1f - retract);
        float seed = s.extra;
        float baseR = 1.6f * (1f - 0.25f * retract);

        // Vũng bột + mảnh bột văng ở chân cột
        float blob = 3.2f * easeOutCubic(clamp01(t / 3f)) * (1f - 0.5f * retract);
        Meshes.lathe(sink, new float[] {blob, blob * 0.7f, blob * 0.35f, 0f}, new float[] {0f, 0.08f, 0.14f, 0.17f}, 24,
                (nx, ny, nz, u, v) -> Meshes.scale(MOCHI, Meshes.toon(nx, ny, nz)),
                (ang, v) -> 1f + 0.10f * (float) Math.sin(5f * ang + seed) + 0.06f * (float) Math.sin(9f * ang + 2f * seed));
        droplets(sink, seed, 3.2f, t, 24);

        if (f <= 0.02f) return;
        float h = s.size * f;
        float bendX = (rnd(seed, 0) - 0.5f) * 1.4f * f;
        float bendY = (rnd(seed, 1) - 0.5f) * 1.4f * f;
        Meshes.bentCone(sink, 0f, 0f, baseR, h, bendX, bendY, 22, 20, TOWER_COLOR);

        // Gai nhỏ mọc quanh thân, chĩa ra ngoài và lên trên
        int n = 32;
        for (int i = 0; i < n; i++) {
            float pos = 0.05f + 0.85f * (i / (float) (n - 1));      // vị trí dọc thân 0..1
            float a = i * 2.39996f + rnd(seed, 100 + i) * 0.5f;
            float r = baseR * (float) Math.pow(1f - pos, 0.85) * 0.92f;
            float ca = (float) Math.cos(a);
            float sa = (float) Math.sin(a);
            float bx = bendX * pos * pos + ca * r;
            float by = bendY * pos * pos + sa * r;
            float bz = h * pos;
            float len = (0.75f + 0.7f * rnd(seed, 200 + i)) * (1f - 0.5f * pos);
            Meshes.bentCone(Meshes.aligned(sink, bx, by, bz, ca * 0.85f, sa * 0.85f, 0.55f), 0f, 0f,
                    0.24f * (1f - 0.5f * pos), len, 0f, 0f, 8, 3, pos > 0.62f ? BLACK_THORN : PRONG_COLOR);
        }
    }

    // ---------------------------------------------------------------- C: dây bột + MỘT chùy gai quay quanh

    private static final Meshes.ColorFn SPIKE_COLOR = (nx, ny, nz, u, v) ->
            Meshes.lerp(Meshes.scale(0xFF4A4A54, Meshes.toon(nx, ny, nz)), 0xFF16161C, v);

    /**
     * Entity đặt ở điểm trụ (vai người dùng). yaw = phương vị bắt đầu (rad), pitch = độ trễ (tick),
     * extra = 0 pha xoay ngang, 1 pha cung quật. Vị trí đầu chùy tính bằng cùng công thức với server (ClotheslineMath).
     */
    private static void clothesline(MochiFxRenderState s, Meshes.Sink sink) {
        boolean arc = s.extra >= 0.5f;
        float t = Math.max(0f, s.ageF - (arc ? 0f : s.pitch));
        Vec3d head = arc ? ClotheslineMath.arcPos(s.yaw, t) : ClotheslineMath.spinPos(s.yaw, t);
        float hx = (float) head.x;
        float hy = (float) head.y;
        float hz = (float) head.z;
        float len = (float) Math.sqrt(hx * hx + hy * hy + hz * hz);
        if (len < 0.2f) return;

        // Sợi dây bột mochi dẻo từ vai tới đầu chùy
        Meshes.Sink rope = Meshes.aligned(sink, 0f, 0f, 0f, hx / len, hy / len, hz / len);
        Meshes.lathe(rope, new float[] {0.16f, 0.12f, 0.10f}, new float[] {0f, len * 0.5f, len}, 10,
                (nx, ny, nz, u, v) -> Meshes.scale(MOCHI, Meshes.toon(nx, ny, nz)),
                (ang, v) -> 1f + 0.07f * (float) Math.sin(6f * ang + v * 12f + t * 0.8f));

        // Chùy gai duy nhất: cầu bột trắng gắn gai đen-xám, tự xoay quanh mình
        Meshes.Sink mace = new Offset(sink, hx, hy, hz);
        Meshes.sphere(mace, 0.62f, 0.62f, 14,
                (nx, ny, nz, u, v) -> Meshes.scale(MOCHI, Meshes.toon(nx, ny, nz)), Meshes.NO_MOD);
        int n = 18;
        for (int i = 0; i < n; i++) {
            float y = 1f - 2f * (i + 0.5f) / n;
            float rr = (float) Math.sqrt(Math.max(0f, 1f - y * y));
            float phi = i * 2.39996f + t * 0.35f;
            float dx = rr * (float) Math.cos(phi);
            float dy = rr * (float) Math.sin(phi);
            Meshes.bentCone(Meshes.aligned(mace, dx * 0.55f, dy * 0.55f, y * 0.55f, dx, dy, y), 0f, 0f,
                    0.14f, 0.5f, 0f, 0f, 8, 3, SPIKE_COLOR);
        }
    }

    // ---------------------------------------------------------------- C: sét Haki trên mặt đất

    private static void bolts(MochiFxRenderState s, Meshes.Sink sink) {
        float p = clamp01(s.ageF / Math.max(1, s.maxAge));
        float alpha = 1f - smooth(clamp01((p - 0.35f) / 0.65f));
        if (alpha <= 0.01f) return;
        float reach = s.size * easeOutCubic(clamp01(s.ageF / 3f)); // bung ra cực nhanh
        float seed = s.extra;
        int outline = s.yaw > 0.5f ? 0xFFFF2A2A : 0xFFFFFFFF; // yaw > 0.5: sét Haki đỏ
        int bolts = 12 + (int) (rnd(seed, 99) * 7f); // 12-18 tia tỏa hướng tâm

        for (int i = 0; i < bolts; i++) {
            int pts = 9;
            float[] xs = new float[pts];
            float[] ys = new float[pts];
            float[] wOuter = new float[pts];
            float[] wInner = new float[pts];
            float ang = i * 6.2832f / bolts + (rnd(seed, i) - 0.5f) * 0.35f;
            float r = 0.5f;
            for (int k = 0; k < pts; k++) {
                xs[k] = r * (float) Math.cos(ang);
                ys[k] = r * (float) Math.sin(ang);
                float taper = 1f - k / (float) pts;
                wInner[k] = 0.05f + 0.13f * taper;
                wOuter[k] = wInner[k] * 1.9f;
                r += reach / pts * (0.8f + 0.4f * rnd(seed, 300 + i * 10 + k));
                ang += (rnd(seed, 500 + i * 10 + k) - 0.5f) * 0.5f; // gấp khúc ngẫu nhiên
            }
            Meshes.strip(sink, xs, ys, wOuter, 0.06f, Meshes.withAlpha(outline, 0.9f * alpha));
            Meshes.strip(sink, xs, ys, wInner, 0.075f, Meshes.withAlpha(0xFF0B0B10, alpha));
        }
    }

    // ---------------------------------------------------------------- Khối đất/đá 3D giả (BlockState thật)

    private static void debris(MochiFxRenderState s, MatrixStack matrices, OrderedRenderCommandQueue queue) {
        float t = s.ageF;
        float life = s.maxAge;
        boolean crater = s.extra >= 1f; // vòng miệng hố: nhô lên rồi chìm; ngược lại: mảnh văng xoay lộn nhào
        float sunk = smooth(clamp01((t - (life - 14f)) / 14f));
        float scale = s.size;
        float yOff;
        if (crater) {
            yOff = -0.8f + 1.4f * easeOutCubic(clamp01(t / 5f)) - 1.3f * sunk + scale * 0.5f;
        } else {
            yOff = -0.9f * sunk;
            scale = scale * (1f - 0.5f * sunk);
        }
        float spin = crater ? 0f : Math.min(t, 22f);

        matrices.push();
        matrices.translate(0f, yOff, 0f);
        matrices.multiply(new Quaternionf().rotationXYZ(
                spin * (0.12f + 0.2f * rnd(s.yaw, 1)),
                spin * (0.15f + 0.2f * rnd(s.yaw, 2)),
                spin * (0.10f + 0.2f * rnd(s.pitch, 3))));
        matrices.scale(scale, scale, scale);
        matrices.translate(-0.5f, -0.5f, -0.5f);
        // Dùng chính model/texture của block mặt đất (light hơi dịu hơn full-bright)
        queue.submitBlock(matrices, s.block, 0xC000C0, 655360, 0);
        matrices.pop();
    }

    /** Mảnh bột văng theo đường parabol rồi rơi xuống (hiệu ứng trang trí quanh cột gai). */
    private static void droplets(Meshes.Sink sink, float seed, float k, float t, int count) {
        for (int i = 0; i < count; i++) {
            float a = rnd(seed, 50 + i) * 6.2832f;
            float vh = (0.1f + 0.2f * rnd(seed, 70 + i)) * k;
            float vy = (0.35f + 0.3f * rnd(seed, 90 + i)) * k;
            float d = 0.5f * k + vh * t;
            float z = vy * t - 0.04f * k * t * t;
            if (z < 0f) continue;
            float r = (0.07f + 0.09f * rnd(seed, 110 + i)) * k;
            Meshes.sphere(new Offset(sink, (float) Math.cos(a) * d, (float) Math.sin(a) * d, z), r, r, 8,
                    (nx, ny, nz, u, v) -> Meshes.scale(MOCHI, Meshes.toon(nx, ny, nz)), Meshes.NO_MOD);
        }
    }

    // ---------------------------------------------------------------- Hàm làm mượt

    private static float clamp01(float x) {
        return x < 0f ? 0f : Math.min(x, 1f);
    }

    private static float smooth(float x) {
        return x * x * (3f - 2f * x);
    }

    private static float easeOutCubic(float x) {
        float a = 1f - x;
        return 1f - a * a * a;
    }

    private static float easeInCubic(float x) {
        return x * x * x;
    }

    private static float easeOutBack(float x) {
        float c1 = 1.70158f;
        float c3 = c1 + 1f;
        float a = x - 1f;
        return 1f + c3 * a * a * a + c1 * a * a;
    }
}
