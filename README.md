# Mochi V2 (Awakened Dough Fruit) - Fabric 1.21.11

## Build
```
./gradlew build        # Windows: gradlew.bat build
```
File jar: `build/libs/mochi-v2-mod-1.21.11-0.4.7.jar` (bỏ file `-sources`). Thả vào `mods/` cùng Fabric API 0.141.1+1.21.11.
Chạy thử trong IDE: `./gradlew runClient`. Cần JDK 21.

## Đã có
**Giai đoạn 1:** vật phẩm (chuột phải để ăn, lưu vĩnh viễn), `/mochi give|clear|reset [người chơi]`, 5 phím Z X C V F,
HUD bên phải, passive Elemental Reflex (né đòn cận chiến).

**Giai đoạn 2 (bản này):**
- **M1 Unstoppable Donuts** (chuột trái, tay không, không nhắm vào block): combo 3 nhịp, donut 3D + cánh tay Haki tới 15 block,
  vũng bột dưới đất, finisher 2 donut + sóng áp lực.
- **Z Missile Jab**: giữ để tụ lực (tối đa 1.2s, thả sớm được), khối cầu bột bám tay, thả để bắn đạn đấm; nổ cầu lửa 3D
  + khói + vũng bột văng, cháy ngắn, hất văng, không phá block.
- **X Pastry River** (đã sửa theo yêu cầu): MỘT cột gai bột cao 11.5 block đâm vọt lên ngay lập tức từ vũng mochi tại điểm ngắm
  (hoặc dưới chân mục tiêu), quanh thân mọc 32 gai nhỏ, bột văng tung tóe; sát thương 13 và hất tung ngay tick cast.

**Giai đoạn 3:**
- **F Scorching Donut**: giữ F để biến thành bánh xe donut trắng gắn gai đen-xám và lăn theo hướng nhìn (tối đa 3.5s, hồi 5s).
  Leo mượt bậc 1 block, chạy trên mặt nước không chìm, bụi đổi màu theo block bên dưới, hai dải bọt trắng hai bên khi trên nước,
  cán qua mob/người chơi gây sát thương nhẹ và hất sang hai bên. Người khác cũng nhìn thấy bánh xe.
- Mixin `EntityRenderManagerMixin`: thay model người chơi (kể cả giáp, đồ cầm tay) bằng bánh xe khi đang lăn.
- F giữ tối đa **5 giây** (đã tăng).

**Giai đoạn 4-5:**
- **C Piercing Clothesline**: lăn thành bánh xe gai lao tới (14 tick) -> trúng mục tiêu thì Hit 1, người dùng đứng yên + miễn sát thương,
  mục tiêu bị khóa và buộc vào đầu dây -> MỘT chùy gai quay vòng quanh người dùng 3.5 vòng (tăng tốc, nâng dần) -> kéo vút theo cung
  thẳng đứng rồi quật xuống đất -> Hit 2 (14 sát thương) + Impact Frame + sóng áp lực + 12-18 tia sét Haki + 22 khối đất giả + rung camera.
  Mở rộng FOV trong lúc xoay. Hết chiêu thả mục tiêu, choáng ~1 giây.
- **V Dough Fist Fusillade** (4 giây, giữ phím để tâm đòn bám tâm ngắm): mái vòm 8 donut khổng lồ trên không, 5 cánh tay Haki giáng
  cùng lúc, rồi cứ 5 tick một vòng donut mới mọc ở góc khác và giáng một nắm đấm (tổng 15 hit), hit 16 (finisher) đấm từ góc thấp
  hất văng mục tiêu và bật vòng miệng hố bằng khối đất giả. Mục tiêu bị ghìm (Slowness VII + kéo nhẹ về tâm) cho tới hết chuỗi.
- Mixin mới: `CameraMixin` (rung camera), `GameRendererMixin` (FOV), `ServerPlayNetworkHandlerAccessor` (chống bị kick vì lăn trên nước).

**Vật phẩm (0.4.1):** model 3D mới cho Trái Mochi (thân mochi kem phồng, đế xoáy xanh dương, cuống và lá, texture 32x32 tự vẽ);
tab riêng **Mochi V2** trong kho đồ Creative (vẫn có cả ở tab Food & Drink); cơ chế ăn: giữ chuột phải ~2.4 giây
(animation ăn, âm thanh, hạt vụn), ăn xong mới thức tỉnh; đã có năng lực thì không ăn được nữa.

**Bản 0.4.2:**
- Bàn tay Haki chi tiết hơn: cẳng tay thon, lòng bàn tay, 4 ngón mỗi ngón 3 đốt gập lại, ngón cái vắt ngang (`FxModels.hakiHand`).
- V: bàn tay và donut nhỏ lại (hệ số 1.2 thay vì 2.2). Tâm đòn đi đến đâu, các bàn tay kéo mọi đối thủ trong 12 block về đó
  (càng xa kéo càng mạnh, kẻ ở xa có bàn tay thò ra túm lấy); vào gần tâm thì bị ghìm.
- C: người dùng đứng yên làm tâm, chùy gai xoay quanh người mình rồi kéo vút lên cao và nện xuống đất; lúc nện cả người dùng
  lẫn người bị dính đều bị hất tung lên không (người dùng miễn sát thương cho tới khi chạm đất).

**Bản 0.4.3:**
- Trái Mochi dùng model 2D phẳng (icon 32x32 vẽ lại) thay cho model khối 3D bị lỗi.
- Mesh 3D: mặt sau lệch nhẹ để không bị nhấp nháy / sáng tối loạn.
- C: tâm xoay luôn bám đúng vị trí người dùng (trước đây bị lệch vì người chơi còn trượt sau khi lăn), người dùng xoay người theo chùy,
  dây ngắn hơn (4 block) nên xoay sát người hơn.
- V: tâm đòn nâng dần lên trời (tối đa 7 block): các bàn tay kéo đối thủ lên cao rồi tiếp tục nện ở trên đó.
- Người chơi bị kéo / hất lơ lửng không còn bị máy chủ đá vì "bay".

**Bản 0.4.4:**
- C: giữ tối đa **5 giây** (tính cả pha lao tới): còn giữ phím thì chùy tiếp tục xoay, thả phím thì kéo vút lên rồi nện. Không còn xoay màn hình
  theo (bỏ phần xoay người dùng). Lúc nện nổ **Haki đỏ**: quả cầu haki đỏ-đen, sóng áp lực đỏ, sét đỏ viền đen, bụi đỏ.
- X: cột gai to hơn (cao 12.5 block, thân dày hơn, gai nhỏ lớn hơn), khoảng 35% phía trên phủ Haki vũ trang đen bóng, gai ở phần trên cũng đen.
- Z: thấy rõ bàn tay (bàn tay nắm chặt nằm trong khối bột tụ lực, và chính bàn tay đó bay đi); thả ra không còn đỏ/cam mà là bàn tay bọc bột trắng
  kéo vệt bột; bắn trúng nổ ra thật nhiều bột trắng (khối bột 3D + hàng trăm hạt + nhiều vũng bột), bỏ lửa và hiệu ứng cháy.
- Né (Elemental Reflex): nâng lên **20 lần** né khi đầy thanh (mỗi lần 5%).

**Bản 0.4.5:** model 3D mới cho Trái Mochi: thân bo tròn dựng từ 16 lớp chữ thập (không chồng mặt nên không nhấp nháy), texture 64x64 liền mạch
từ kem sáng xuống xoáy xanh dương ở đáy có giọt chảy, cuống nâu và lá xanh. Muốn dùng lại bản phẳng 2D: đổi `model` trong
`assets/mochi/items/awakened_dough_fruit.json` thành `mochi:item/awakened_dough_fruit_flat`.

**Bản 0.4.6:**
- Sửa lỗi model trái bị "chồng nhiều lớp, dính texture của vật phẩm khác": Minecraft bỏ qua `texture_size` và luôn tính UV theo thang 0..16,
  nên UV của model đã được quy đổi lại (không còn khai báo texture_size).
- C: hết quãng lao mà không trúng ai nhưng vẫn GIỮ phím C thì chùy vẫn xoay một mình quanh người dùng rồi nện (thả phím lúc đó thì hủy như cũ).
  Chùy quét qua ai đứng trên đường xoay thì đánh văng ra xa người dùng (3 sát thương mỗi 3 tick).

**Bản 0.4.7:** C xoay NHIỀU vòng rồi mới nện: tăng tốc 1 giây rồi giữ ~2.4 vòng/giây; thả phím sớm vẫn xoay tối thiểu 3 giây (~6 vòng),
giữ lâu hơn thì xoay tới ~8 vòng (giới hạn 5 giây giữ phím) rồi kéo vút lên và nện xuống.

## Cấu trúc
```
src/main/java/com/mochiv2/
  entity/    MochiFxEntity (một entity hiệu ứng cho mọi loại), MochiEntities
  skill/     Skill, SkillRegistry, MochiState, MochiAbility, M1Combo, MissileJabSkill, PastryRiverSkill,
             MissileBlast, ActiveTask (chuỗi sự kiện theo tick), AimUtil, Combat, Fx
  network/   SkillInputPayload, M1Payload (C2S); StateSyncPayload, DodgePayload (S2C)
src/client/java/com/mochiv2/client/
  MochiHud, MochiKeys, MochiM1, ClientMochiState, ClientNetworking
  render/    WheelModel (bánh xe gai), Meshes (sinh mesh thủ tục, không phụ thuộc API), FxModels (mesh từng loại hiệu ứng),
             VertexSink (cầu nối duy nhất tới VertexConsumer), MochiFxRenderer, MochiFxRenderState
```

## Chưa làm / hạn chế hiện tại
- Khi lăn, tay nhân vật ở góc nhìn thứ nhất vẫn hiện (chỉ model ngoài người được thay).
- Chưa có tư thế gồng/cúi/xoay người của nhân vật (cần thêm animation model).
- Cánh tay Haki hiện không bám theo người chơi nếu họ di chuyển sau khi đánh (donut đứng yên tại chỗ xuất hiện).
- Bản này chưa được biên dịch thử. Toàn bộ tên class/method đã đối chiếu với mapping Yarn 1.21.11 và mã nguồn
  Fabric API 0.141.1, cú pháp đã kiểm tra, nhưng lỗi kiểu dữ liệu/generics vẫn có thể còn.

## Nếu build báo lỗi, xem trước các chỗ này
0. `mixin/client/*` (EntityRenderManager, Camera, GameRenderer) và `mixin/common/ServerPlayNetworkHandlerAccessor` (nếu game báo lỗi mixin lúc khởi động)
0b. `mixin/client/EntityRenderManagerMixin` (nếu game báo lỗi mixin lúc khởi động) và `MochiRollClient` (vận tốc lăn)
1. `MochiFxRenderer` / `FxModels` / `VertexSink`: hệ render mới của 1.21.9+ (render state, `submitCustom`)
2. `MochiFxEntity`: các hàm bắt buộc override (`initDataTracker`, `readCustomData`, `writeCustomData`, `damage`)
3. `MochiKeys`: constructor `KeyBinding` 5 tham số
4. `MochiAttachments`: `AttachmentRegistry.create`
5. `MochiUtil`: `world.playSound` và `getEntityWorld()`
